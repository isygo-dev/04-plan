package eu.isygoit.ui.plan.workforce.views.common;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;

/**
 * Responsive, readable card primitives for Workforce collections.
 */
public final class WorkforceListCard extends Div {

    public enum Tone {
        INFO,
        SUCCESS,
        WARNING,
        DANGER,
        NEUTRAL
    }

    private final Div tags = new Div();
    private final Div details = new Div();

    public WorkforceListCard(String title) {
        addClassName("workforce-list-card");
        Div header = new Div();
        header.addClassName("workforce-list-card__header");

        H3 heading = new H3(title == null || title.isBlank() ? "-" : title);
        heading.addClassName("workforce-list-card__title");
        tags.addClassName("workforce-list-card__tags");
        header.add(heading, tags);

        details.addClassName("workforce-list-card__details");
        add(header, details);
    }

    public WorkforceListCard addTag(Component tag) {
        tags.add(tag);
        return this;
    }

    public WorkforceListCard addDetail(VaadinIcon icon, String label, String value) {
        Span text = new Span(value == null || value.isBlank() ? "-" : value);
        return addDetail(icon, label, text);
    }

    public WorkforceListCard addDetail(VaadinIcon icon, String label, Component value) {
        Div row = new Div();
        row.addClassName("workforce-list-card__detail");
        if (icon != null) {
            var glyph = icon.create();
            glyph.addClassName("workforce-list-card__detail-icon");
            glyph.getElement().setAttribute("aria-hidden", "true");
            row.add(glyph);
        }

        Div text = new Div();
        text.addClassName("workforce-list-card__detail-text");
        Span name = new Span(label);
        name.addClassName("workforce-list-card__detail-label");
        value.addClassName("workforce-list-card__detail-value");
        text.add(name, value);
        row.add(text);
        details.add(row);
        return this;
    }

    public WorkforceListCard addActions(Component... actions) {
        Div actionBar = new Div();
        actionBar.addClassName("workforce-list-card__actions");
        actionBar.addClassName("wams-card__button-bar");
        actionBar.add(actions);
        add(actionBar);
        return this;
    }

    public static Div selectButton(WorkforceListCard card, Runnable onSelect) {
        return selectButton(card, onSelect, false);
    }

    public static Div selectButton(WorkforceListCard card, Runnable onSelect, boolean selected) {
        Div selectTarget = new Div(card);
        selectTarget.addClassName("workforce-list-card__select");
        selectTarget.getElement().setAttribute("role", "button");
        selectTarget.getElement().setAttribute("tabindex", "0");
        selectTarget.getElement().setAttribute("aria-pressed", Boolean.toString(selected));
        selectTarget.addClickListener(event -> onSelect.run());
        selectTarget.getElement().addEventListener("keydown", event -> {
            String key = event.getEventData().getString("event.key");
            if ("Enter".equals(key) || " ".equals(key)) {
                onSelect.run();
            }
        }).addEventData("event.key");
        return selectTarget;
    }

    public static Span badge(String label, Tone tone) {
        Span badge = new Span(label);
        badge.addClassName("workforce-list-card__badge");
        badge.addClassName("workforce-list-card__badge--" + tone.name().toLowerCase(java.util.Locale.ROOT));
        return badge;
    }

    public static Div collection() {
        Div collection = new Div();
        collection.addClassName("workforce-card-list");
        return collection;
    }

    public static Div state(VaadinIcon icon, String title, String description, boolean error) {
        Div state = new Div();
        state.addClassName("workforce-list-state");
        state.getElement().setAttribute("role", error ? "alert" : "status");
        state.getElement().setAttribute("aria-live", error ? "assertive" : "polite");
        if (error) {
            state.addClassName("workforce-list-state--error");
        }
        var glyph = icon.create();
        glyph.addClassName("workforce-list-state__icon");
        glyph.getElement().setAttribute("aria-hidden", "true");
        H3 heading = new H3(title);
        heading.addClassName("workforce-list-state__title");
        Span body = new Span(description);
        body.addClassName("workforce-list-state__description");
        state.add(glyph, heading, body);
        return state;
    }
}
