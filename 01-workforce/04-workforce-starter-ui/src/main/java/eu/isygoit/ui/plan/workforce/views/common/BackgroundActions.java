package eu.isygoit.ui.plan.workforce.views.common;

import com.vaadin.flow.component.ComponentEvent;
import com.vaadin.flow.component.ComponentEventListener;
import com.vaadin.flow.component.ComponentUtil;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.UIDetachedException;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.progressbar.ProgressBar;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.shared.Registration;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Runs slow service calls outside the Vaadin request thread, so the session is not locked and the user keeps
 * navigating while they run. The result is applied back on the UI and reaches the browser through polling.
 * All public methods must be called from a UI thread.
 */
@Slf4j
@Component
public class BackgroundActions {

    private static final String RUNNING = "workforce.background.running";
    private static final String VIEW_POLL = "workforce.background.viewPoll";

    private final ThreadPoolExecutor executor;
    private final int pollIntervalMillis;

    public BackgroundActions(@Value("${workforce.ui.background.threads:8}") int threads,
                             @Value("${workforce.ui.background.queue-capacity:100}") int queueCapacity,
                             @Value("${workforce.ui.background.poll-interval-ms:1000}") int pollIntervalMillis) {
        this.executor = new ThreadPoolExecutor(threads, threads, 60, TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(queueCapacity));
        this.executor.allowCoreThreadTimeOut(true);
        this.pollIntervalMillis = pollIntervalMillis;
    }

    /**
     * Starts an action unless one with the same key already runs in this browser tab.
     *
     * @param title    title of the non blocking progress notification, or {@code null} to run silently
     * @param messages messages rotating under the title, may be empty
     * @return {@code false} when the action was not started (already running, or too many actions waiting)
     */
    public <T> boolean submit(String key, String title, String[] messages, Supplier<T> action,
                              Consumer<T> onSuccess, Consumer<RuntimeException> onFailure) {
        UI ui = UI.getCurrent();
        VaadinSession session = ui.getSession();
        Set<String> running = running(ui);
        if (!running.add(key)) {
            return false;
        }
        Notification progress = title == null ? null : progress(title, messages);
        try {
            executor.execute(() -> run(ui, session, key, progress, action, onSuccess, onFailure));
        } catch (RejectedExecutionException exception) {
            log.warn("Background action {} rejected: the queue is full", key);
            running.remove(key);
            if (progress != null) {
                progress.close();
            }
            return false;
        }
        applyPollInterval(ui);
        return true;
    }

    public boolean isRunning(String key) {
        return running(UI.getCurrent()).contains(key);
    }

    /** Sets the polling a view needs for itself, without stopping the polling running actions depend on. */
    public void viewPollInterval(UI ui, int millis) {
        ComponentUtil.setData(ui, VIEW_POLL, millis);
        applyPollInterval(ui);
    }

    /** Lets a view reload its data when any action ends, even one started before the user navigated away. */
    public Registration addCompletionListener(UI ui, ComponentEventListener<Completed> listener) {
        return ComponentUtil.addListener(ui, Completed.class, listener);
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }

    private <T> void run(UI ui, VaadinSession session, String key, Notification progress, Supplier<T> action,
                         Consumer<T> onSuccess, Consumer<RuntimeException> onFailure) {
        // The Feign interceptor reads the token and the locale from the current Vaadin session and UI.
        VaadinSession.setCurrent(session);
        UI.setCurrent(ui);
        try {
            T result = null;
            RuntimeException failure = null;
            try {
                result = action.get();
            } catch (RuntimeException exception) {
                log.warn("Background action {} failed", key, exception);
                failure = exception;
            } catch (Error error) {
                running(ui).remove(key);
                throw error;
            }
            T value = result;
            RuntimeException error = failure;
            ui.access(() -> {
                running(ui).remove(key);
                if (progress != null) {
                    progress.close();
                }
                applyPollInterval(ui);
                if (error == null) {
                    onSuccess.accept(value);
                } else {
                    onFailure.accept(error);
                }
                ComponentUtil.fireEvent(ui, new Completed(ui, key));
            });
        } catch (UIDetachedException exception) {
            log.debug("Background action {} ended after its page was closed", key);
        } finally {
            UI.setCurrent(null);
            VaadinSession.setCurrent(null);
        }
    }

    private void applyPollInterval(UI ui) {
        Object data = ComponentUtil.getData(ui, VIEW_POLL);
        int view = data instanceof Integer millis ? millis : -1;
        if (running(ui).isEmpty()) {
            ui.setPollInterval(view);
        } else {
            ui.setPollInterval(view > 0 ? Math.min(view, pollIntervalMillis) : pollIntervalMillis);
        }
    }

    @SuppressWarnings("unchecked")
    private static Set<String> running(UI ui) {
        Set<String> running = (Set<String>) ComponentUtil.getData(ui, RUNNING);
        if (running == null) {
            running = ConcurrentHashMap.newKeySet();
            ComponentUtil.setData(ui, RUNNING, running);
        }
        return running;
    }

    private static Notification progress(String title, String[] messages) {
        Span heading = new Span(title);
        heading.addClassName("schedule-busy__title");
        Span message = new Span(messages.length == 0 ? "" : messages[0]);
        message.addClassName("schedule-busy__message");
        message.getElement().setAttribute("role", "status");
        message.getElement().setAttribute("aria-live", "polite");
        ProgressBar bar = new ProgressBar();
        bar.setIndeterminate(true);
        Notification notification = new Notification(new Div(heading, bar, message));
        notification.setPosition(Notification.Position.BOTTOM_START);
        notification.setDuration(0);
        notification.open();
        if (messages.length > 1) {
            // The timer stops by itself once the notification has left the page.
            message.getElement().executeJs("const el = this; const m = $0.split('\u0001'); let i = 0;"
                            + " const t = setInterval(() => { if (!el.isConnected) { clearInterval(t); return; }"
                            + " i = (i + 1) % m.length; el.textContent = m[i]; }, 2500);",
                    String.join("\u0001", messages));
        }
        return notification;
    }

    public static final class Completed extends ComponentEvent<UI> {
        private final String key;

        private Completed(UI source, String key) {
            super(source, false);
            this.key = key;
        }

        /** The key the action was submitted with. */
        public String key() {
            return key;
        }
    }
}
