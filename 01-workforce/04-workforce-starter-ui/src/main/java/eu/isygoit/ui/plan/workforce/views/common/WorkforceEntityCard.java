package eu.isygoit.ui.plan.workforce.views.common;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import eu.isygoit.ui.common.card.BaseCodeAssignableCard;

import java.util.List;
import java.util.function.Function;

/**
 * Workforce adapter for the shared code-assignable card shell.
 */
public final class WorkforceEntityCard<V extends Component, T> extends BaseCodeAssignableCard<V, Void, T> {

    private final Function<T, String> code;
    private final Function<T, String> title;
    private final Function<T, List<Component>> body;
    private final Function<T, List<Button>> actions;

    public WorkforceEntityCard(V parentView, T item, Function<T, String> code, Function<T, String> title,
                               Function<T, List<Component>> body, Function<T, List<Button>> actions) {
        super(parentView, null, item);
        this.code = code;
        this.title = title;
        this.body = body;
        this.actions = actions;
        initCard();
    }

    public static Span detail(String value) {
        Span detail = new Span(value == null || value.isBlank() ? "-" : value);
        detail.addClassName("wams-card__body-row");
        return detail;
    }

    @Override
    protected String cardCssClassName() {
        return "workforce-entity-card";
    }

    @Override
    protected Component buildTitle() {
        String value = title.apply(item);
        return buildTitleSpan(value == null || value.isBlank() ? "-" : value, value);
    }

    @Override
    protected List<Button> buildActionButtons() {
        return actions.apply(item);
    }

    @Override
    protected void buildBodyRows() {
        List<Component> rows = body.apply(item);
        if (rows != null) {
            rows.stream().filter(java.util.Objects::nonNull).forEach(this::add);
        }
    }

    @Override
    protected String codeOf(T object) {
        return object == null ? null : code.apply(object);
    }
}
