package eu.isygoit.ui.plan.aps;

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
import eu.isygoit.ui.plan.aps.layout.ApsMainLayout;

import java.util.List;

/**
 * Landing dashboard of the module: a header and shortcuts to the implemented views.
 * Add statistics panels here once the domain exposes the matching APIs.
 */
@RouteAlias(value = "aps/home", layout = ApsMainLayout.class)
@RouteAlias(value = "aps/dashboard", layout = ApsMainLayout.class)
@SpringComponent
@RouteScope
@Route(value = "aps", layout = ApsMainLayout.class)
public class ApsMainView extends ManagementVerticalView implements HasDynamicTitle {

    public ApsMainView() {
        setSizeFull();
        setPadding(true);
        setSpacing(true);
        addClassName("management-view");

        add(new PageHeader("plan.aps.dashboard.title", "plan.aps.dashboard.subtitle"));
        add(buildShortcutsBar());
    }

    private DashboardShortcutsBar buildShortcutsBar() {
        return new DashboardShortcutsBar(
                I18n.t("plan.aps.dashboard.quick.actions"),
                List.of(new DashboardShortcutsBar.Shortcut(
                        VaadinIcon.USER,
                        I18n.t("plan.aps.nav.students"),
                        () -> UI.getCurrent().navigate("aps/students"))));
    }

    @Override
    public String getPageTitle() {
        return I18n.t("plan.aps.dashboard.title");
    }
}
