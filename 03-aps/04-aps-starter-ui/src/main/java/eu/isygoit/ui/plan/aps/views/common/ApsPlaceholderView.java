package eu.isygoit.ui.plan.aps.views.common;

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
import eu.isygoit.ui.plan.aps.layout.ApsMainLayout;
import jakarta.annotation.security.PermitAll;

import java.util.Map;

/**
 * Temporary screen shown for the menu entries whose real view is not built yet (production plan,
 * {@code 04-plan/01-workforce/docs/plans/multi-project-production-planning.md}). One class serves every planned
 * route: the route aliases below and the {@link #PLANNED} table are the only things to change. When a real view is
 * delivered, remove its alias and its table entry.
 */
@SpringComponent
@RouteScope
@Route(value = "aps/projects", layout = ApsMainLayout.class)
@RouteAlias(value = "aps/production-lines", layout = ApsMainLayout.class)
@RouteAlias(value = "aps/production-orders", layout = ApsMainLayout.class)
@RouteAlias(value = "aps/materials", layout = ApsMainLayout.class)
@RouteAlias(value = "aps/setup-matrix", layout = ApsMainLayout.class)
@RouteAlias(value = "aps/production-import", layout = ApsMainLayout.class)
@PermitAll
public class ApsPlaceholderView extends ManagementVerticalView implements BeforeEnterObserver, HasDynamicTitle {

    /**
     * A planned screen: the suffix of its i18n keys ({@code plan.aps.nav.<slug>} for the title and
     * {@code plan.aps.placeholder.<slug>} for the description), the plan step that delivers it, and its icon.
     */
    private record Planned(String slug, String step, VaadinIcon icon) {
    }

    private static final Planned DEFAULT = new Planned("projects", "L2A", VaadinIcon.ROCKET);

    private static final Map<String, Planned> PLANNED = Map.of(
            "aps/projects", DEFAULT,
            "aps/production-lines", new Planned("production-lines", "L2A", VaadinIcon.CLUSTER),
            "aps/production-orders", new Planned("production-orders", "L4", VaadinIcon.CLIPBOARD_TEXT),
            "aps/materials", new Planned("materials", "L5", VaadinIcon.CUBES),
            "aps/setup-matrix", new Planned("setup-matrix", "L6", VaadinIcon.TABLE),
            "aps/production-import", new Planned("production-import", "L13", VaadinIcon.UPLOAD));

    private Planned current = DEFAULT;

    public ApsPlaceholderView() {
        setSizeFull();
        setPadding(true);
        setSpacing(true);
        addClassName("management-view");
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        current = PLANNED.getOrDefault(event.getLocation().getPath(), DEFAULT);
        removeAll();
        add(new PageHeader("plan.aps.nav." + current.slug(), "plan.aps.placeholder." + current.slug()));
        add(notice());
    }

    private Div notice() {
        Icon icon = current.icon().create();
        Span badge = new Span(I18n.t("plan.aps.placeholder.badge"));
        badge.getElement().getThemeList().add("badge contrast");
        Span message = new Span(I18n.t("plan.aps.placeholder.message", current.step()));
        Div notice = new Div(icon, badge, message);
        notice.addClassName("placeholder-notice");
        notice.getStyle().set("display", "flex").set("align-items", "center").set("gap", "var(--lumo-space-m)")
                .set("padding", "var(--lumo-space-l)").set("border", "1px dashed var(--lumo-contrast-30pct)")
                .set("border-radius", "var(--lumo-border-radius-l)");
        return notice;
    }

    @Override
    public String getPageTitle() {
        return I18n.t("plan.aps.nav." + current.slug());
    }
}
