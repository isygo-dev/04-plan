package eu.isygoit.ui.plan.workforce.views.common;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.common.view.ManagementVerticalView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import jakarta.annotation.security.PermitAll;

import java.util.Map;

/**
 * Temporary screen shown for the menu entries whose real view is not built yet (production plan,
 * {@code docs/plans/multi-project-production-planning.md}). One class serves every planned route: the route aliases
 * below and the {@link #PLANNED} table are the only things to change. When a real view is delivered, remove its alias
 * and its table entry.
 */
@SpringComponent
@RouteScope
@Route(value = "workforce/events", layout = WorkforceMainLayout.class)
@RouteAlias(value = "workforce/production-dashboard", layout = WorkforceMainLayout.class)
@RouteAlias(value = "workforce/optimization-profiles", layout = WorkforceMainLayout.class)
@RouteAlias(value = "workforce/machine-unavailability", layout = WorkforceMainLayout.class)
@PermitAll
public class WorkforcePlaceholderView extends ManagementVerticalView implements BeforeEnterObserver, HasDynamicTitle {

    /**
     * A planned screen: the suffix of its i18n keys ({@code plan.workforce.nav.<slug>} for the title and
     * {@code plan.workforce.placeholder.<slug>} for the description), the plan step that delivers it, and its icon.
     */
    private record Planned(String slug, String step, VaadinIcon icon) {
    }

    private static final Planned DEFAULT = new Planned("events", "L10", VaadinIcon.WARNING);

    private static final Map<String, Planned> PLANNED = Map.of(
            "workforce/events", DEFAULT,
            "workforce/production-dashboard", new Planned("production-dashboard", "L11", VaadinIcon.DASHBOARD),
            "workforce/optimization-profiles", new Planned("optimization-profiles", "L9", VaadinIcon.SLIDERS),
            "workforce/machine-unavailability", new Planned("machine-unavailability", "L6", VaadinIcon.TOOLS));

    private Planned current = DEFAULT;

    public WorkforcePlaceholderView() {
        setSizeFull();
        setPadding(true);
        setSpacing(true);
        addClassName("management-view");
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        current = PLANNED.getOrDefault(event.getLocation().getPath(), DEFAULT);
        removeAll();
        add(new PageHeader("plan.workforce.nav." + current.slug(), "plan.workforce.placeholder." + current.slug()));
        add(notice());
    }

    private Div notice() {
        Icon icon = current.icon().create();
        Span badge = new Span(I18n.t("plan.workforce.placeholder.badge"));
        badge.getElement().getThemeList().add("badge contrast");
        Span message = new Span(I18n.t("plan.workforce.placeholder.message", current.step()));
        Div notice = new Div(icon, badge, message);
        notice.addClassName("placeholder-notice");
        notice.getStyle().set("display", "flex").set("align-items", "center").set("gap", "var(--lumo-space-m)")
                .set("padding", "var(--lumo-space-l)").set("border", "1px dashed var(--lumo-contrast-30pct)")
                .set("border-radius", "var(--lumo-border-radius-l)");
        return notice;
    }

    @Override
    public String getPageTitle() {
        return I18n.t("plan.workforce.nav." + current.slug());
    }
}
