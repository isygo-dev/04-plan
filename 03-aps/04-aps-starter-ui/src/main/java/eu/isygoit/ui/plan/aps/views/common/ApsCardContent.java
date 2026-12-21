package eu.isygoit.ui.plan.aps.views.common;

import com.vaadin.flow.component.html.Span;

public final class ApsCardContent {

    private ApsCardContent() {
    }

    public static Span detail(String value) {
        Span detail = new Span(value == null || value.isBlank() ? "-" : value);
        detail.addClassName("wams-card__body-row");
        return detail;
    }
}
