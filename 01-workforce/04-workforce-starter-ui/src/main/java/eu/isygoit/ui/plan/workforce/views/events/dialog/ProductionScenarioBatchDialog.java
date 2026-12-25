package eu.isygoit.ui.plan.workforce.views.events.dialog;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.ScheduleScenarioDto;
import eu.isygoit.dto.data.ScheduleScenarioRequest;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.views.common.BackgroundActions;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
public final class ProductionScenarioBatchDialog extends Dialog {

    private record Profile(String key, Integer preference, Integer loadBalance,
                           Integer stability, Integer overtime) {
    }

    private static final List<Profile> PROFILES = List.of(
            new Profile("balanced", 3, 5, 5, 3),
            new Profile("stable", 3, 5, 10, 5),
            new Profile("overtime", 3, 5, 5, 100));

    public ProductionScenarioBatchDialog(ScheduleDto schedule, ScheduleFeignService service,
                                         BackgroundActions background, Runnable onSuccess) {
        this(schedule, service, background, onSuccess, 60);
    }

    public ProductionScenarioBatchDialog(ScheduleDto schedule, ScheduleFeignService service,
                                         BackgroundActions background, Runnable onSuccess,
                                         int initialTimeLimitSeconds) {
        Objects.requireNonNull(schedule);
        Objects.requireNonNull(service);
        Objects.requireNonNull(background);
        Objects.requireNonNull(onSuccess);
        setHeaderTitle(I18n.t("production.event.scenarios.title"));
        setWidth("min(34rem, 95vw)");

        IntegerField timeLimit = new IntegerField(I18n.t("production.event.scenarios.timeLimit"));
        timeLimit.setMin(1);
        timeLimit.setMax(3600);
        timeLimit.setValue(Math.max(1, Math.min(3600, initialTimeLimitSeconds)));
        List<Checkbox> selections = new ArrayList<>();
        FormLayout form = new FormLayout(timeLimit);
        for (Profile profile : PROFILES) {
            Checkbox selection = new Checkbox(I18n.t("production.event.scenarios.profile." + profile.key()));
            selection.setValue(true);
            selections.add(selection);
            form.add(selection);
        }

        Button cancel = new Button(I18n.t("common.action.cancel"), event -> close());
        Button create = new Button(I18n.t("production.event.action.scenarios"), event -> {
            if (timeLimit.getValue() == null || timeLimit.getValue() < 1 || timeLimit.getValue() > 3600) {
                AppNotifications.warning(I18n.t("production.event.scenarios.timeLimit"));
                return;
            }
            List<Profile> selected = new ArrayList<>();
            for (int index = 0; index < PROFILES.size(); index++) {
                if (selections.get(index).getValue()) {
                    selected.add(PROFILES.get(index));
                }
            }
            if (selected.isEmpty()) {
                AppNotifications.warning(I18n.t("production.event.scenarios.selectProfile"));
                return;
            }
            Integer limit = timeLimit.getValue();
            List<ScheduleScenarioRequest> requests = selected.stream()
                    .map(profile -> new ScheduleScenarioRequest(
                            I18n.t("production.event.scenarios.profile." + profile.key()), limit, null,
                            profile.preference(), profile.loadBalance(), profile.stability(),
                            List.of(), null, profile.overtime()))
                    .toList();
            AtomicInteger created = new AtomicInteger();
            boolean started = background.submit("schedule:" + schedule.id(), I18n.t("schedule.busy.title"),
                    new String[0], () -> {
                        for (ScheduleScenarioRequest request : requests) {
                            ResponseEntity<ScheduleScenarioDto> response =
                                    service.createScenario(schedule.id(), request);
                            ScheduleScenarioDto result = response == null ? null : response.getBody();
                            if (result == null || result.jobId() == null) {
                                throw new IllegalStateException("Plan Core returned no scenario job.");
                            }
                            created.incrementAndGet();
                        }
                        return created.get();
                    }, count -> {
                        onSuccess.run();
                        AppNotifications.success(I18n.t("production.event.scenarios.created", String.valueOf(count)));
                    }, exception -> AppNotifications.error(I18n.t("production.event.scenarios.error",
                            String.valueOf(created.get()),
                            eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception))));
            if (started) {
                close();
            }
        });
        getFooter().add(cancel, create);
        add(form);
    }
}
