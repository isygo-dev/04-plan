package eu.isygoit.ui.plan.workforce.views.common;

import com.vaadin.flow.component.html.Span;

public final class WorkforceCardContent {

    private WorkforceCardContent() {
    }

    public static Span detail(String value) {
        Span detail = new Span(value == null || value.isBlank() ? "-" : value);
        detail.addClassName("wams-card__body-row");
        return detail;
    }
}
