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
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.plan.feign.aps.ProductionOrderFeignService;
import eu.isygoit.plan.feign.aps.ProjectFeignService;
import eu.isygoit.ui.plan.aps.layout.ApsMainLayout;
import eu.isygoit.ui.plan.aps.views.start.StartChecklist;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

/**
 * Start page of the module: a header, the getting-started checklist of the production data (projects, lines,
 * dependencies, orders, materials) and shortcuts to the screens, in the order in which they are filled in.
 */
@RouteAlias(value = "aps/home", layout = ApsMainLayout.class)
@RouteAlias(value = "aps/dashboard", layout = ApsMainLayout.class)
@SpringComponent
@RouteScope
@Route(value = "aps", layout = ApsMainLayout.class)
public class ApsMainView extends ManagementVerticalView implements HasDynamicTitle {

    @Autowired
    public ApsMainView(ProjectFeignService projects, ProductionLineFeignService lines,
                       ProductionOrderFeignService orders) {
        setSizeFull();
        setPadding(true);
        setSpacing(true);
        addClassName("management-view");

        add(new PageHeader("plan.aps.start.title", "plan.aps.start.subtitle"));
        add(new StartChecklist(projects, lines, orders));
        add(buildShortcutsBar());
    }

    private DashboardShortcutsBar buildShortcutsBar() {
        return new DashboardShortcutsBar(
                I18n.t("plan.aps.start.shortcuts"),
                List.of(shortcut(VaadinIcon.ROCKET, "plan.aps.nav.projects", "aps/projects"),
                        shortcut(VaadinIcon.CLUSTER, "plan.aps.nav.production-lines", "aps/production-lines"),
                        shortcut(VaadinIcon.CLIPBOARD_TEXT, "plan.aps.nav.production-orders",
                                "aps/production-orders"),
                        shortcut(VaadinIcon.CUBES, "plan.aps.nav.materials", "aps/materials")));
    }

    private static DashboardShortcutsBar.Shortcut shortcut(VaadinIcon icon, String labelKey, String route) {
        return new DashboardShortcutsBar.Shortcut(icon, I18n.t(labelKey), () -> UI.getCurrent().navigate(route));
    }

    @Override
    public String getPageTitle() {
        return I18n.t("plan.aps.start.title");
    }
}
