package eu.isygoit.ui.plan.workforce;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.component.DashboardShortcutsBar;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.common.view.ManagementVerticalView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;

import java.util.List;

/**
 * Landing dashboard of the module: a header and shortcuts to the implemented views.
 * Add statistics panels here once the domain exposes the matching APIs.
 */
@RouteAlias(value = "workforce/home", layout = WorkforceMainLayout.class)
@RouteAlias(value = "workforce/dashboard", layout = WorkforceMainLayout.class)
@SpringComponent
@RouteScope
@Route(value = "workforce", layout = WorkforceMainLayout.class)
public class WorkforceMainView extends ManagementVerticalView implements HasDynamicTitle {

    public WorkforceMainView() {
        setSizeFull();
        setPadding(true);
        setSpacing(true);
        addClassName("management-view");

        add(new PageHeader("plan.workforce.dashboard.title", "plan.workforce.dashboard.subtitle"));
        add(buildShortcutsBar());
    }

    private DashboardShortcutsBar buildShortcutsBar() {
        return new DashboardShortcutsBar(
                I18n.t("plan.workforce.dashboard.quick.actions"),
                List.of(new DashboardShortcutsBar.Shortcut(
                        VaadinIcon.USER,
                        I18n.t("plan.workforce.nav.employees"),
                        () -> UI.getCurrent().navigate("workforce/employees"))));
    }

    @Override
    public String getPageTitle() {
        return I18n.t("plan.workforce.dashboard.title");
    }
}
