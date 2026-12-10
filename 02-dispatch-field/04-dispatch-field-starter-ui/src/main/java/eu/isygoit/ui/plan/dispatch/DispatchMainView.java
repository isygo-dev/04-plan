package eu.isygoit.ui.plan.dispatch;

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
import eu.isygoit.ui.plan.dispatch.layout.DispatchMainLayout;

import java.util.List;

/**
 * Landing dashboard of the module: a header and shortcuts to the implemented views.
 * Add statistics panels here once the domain exposes the matching APIs.
 */
@RouteAlias(value = "dispatch/home", layout = DispatchMainLayout.class)
@RouteAlias(value = "dispatch/dashboard", layout = DispatchMainLayout.class)
@SpringComponent
@RouteScope
@Route(value = "dispatch", layout = DispatchMainLayout.class)
public class DispatchMainView extends ManagementVerticalView implements HasDynamicTitle {

    public DispatchMainView() {
        setSizeFull();
        setPadding(true);
        setSpacing(true);
        addClassName("management-view");

        add(new PageHeader("plan.dispatch.dashboard.title", "plan.dispatch.dashboard.subtitle"));
        add(buildShortcutsBar());
    }

    private DashboardShortcutsBar buildShortcutsBar() {
        return new DashboardShortcutsBar(
                I18n.t("plan.dispatch.dashboard.quick.actions"),
                List.of(new DashboardShortcutsBar.Shortcut(
                        VaadinIcon.USER,
                        I18n.t("plan.dispatch.nav.students"),
                        () -> UI.getCurrent().navigate("dispatch/students"))));
    }

    @Override
    public String getPageTitle() {
        return I18n.t("plan.dispatch.dashboard.title");
    }
}
