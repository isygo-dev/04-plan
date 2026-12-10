package eu.isygoit.ui.plan.maintenance;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.api.*;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.component.DashboardShortcutsBar;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.common.view.ManagementVerticalView;
import eu.isygoit.ui.plan.maintenance.layout.MaintenanceMainLayout;
import eu.isygoit.ui.plan.maintenance.views.dashboard.DailyBriefPanel;
import eu.isygoit.ui.plan.maintenance.views.dashboard.MaintenanceStatisticsPanel;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

@RouteAlias(value = "maintenance/home", layout = MaintenanceMainLayout.class)
@RouteAlias(value = "maintenance/dashboard", layout = MaintenanceMainLayout.class)
@SpringComponent
@RouteScope
@Route(value = "maintenance", layout = MaintenanceMainLayout.class)
public class MaintenanceMainView extends ManagementVerticalView implements HasDynamicTitle {

    private final UI ui;
    private final MaintenanceStatisticsPanel statsPanel;

    @Autowired
    public MaintenanceMainView(DashboardStatsServiceApi dashboardStatsService,
                             StudentFacadeServiceApi studentService,
                             DailyBriefServiceApi dailyBriefService,
                             StaffFacadeServiceApi staffService,
                             RecipientGroupServiceApi recipientGroupService) {
        this.ui = UI.getCurrent();

        ui.getPushConfiguration().setPushMode(com.vaadin.flow.shared.communication.PushMode.AUTOMATIC);

        setSizeFull();
        setPadding(true);
        setSpacing(true);
        addClassName("management-view");

        add(buildHeader());
        add(buildShortcutsBar());

        DailyBriefPanel dailyBriefPanel = new DailyBriefPanel(ui, dailyBriefService);
        add(dailyBriefPanel);
        statsPanel = new MaintenanceStatisticsPanel(
                ui, dashboardStatsService, staffService, recipientGroupService);
        // Single floating refresh button per page (owned by the statistics panel): reloads the brief too.
        statsPanel.addRefreshAction(dailyBriefPanel::refresh);
        add(statsPanel);
    }

    private PageHeader buildHeader() {
        return new PageHeader("plan.maintenance.dashboard.title", "plan.maintenance.dashboard.subtitle");
    }

    private DashboardShortcutsBar buildShortcutsBar() {
        return new DashboardShortcutsBar(
                I18n.t("plan.maintenance.dashboard.quick.actions"),
                List.of(
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.CHART_LINE,
                                I18n.t("plan.maintenance.dashboard.quick.actions.performance"),
                                () -> UI.getCurrent().navigate("maintenance/performance")
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.MONEY,
                                I18n.t("plan.maintenance.dashboard.quick.actions.budget"),
                                () -> UI.getCurrent().navigate("maintenance/budget")
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.USERS,
                                I18n.t("plan.maintenance.dashboard.quick.actions.staff"),
                                () -> UI.getCurrent().navigate("maintenance/staff")
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.BOOK,
                                I18n.t("plan.maintenance.dashboard.quick.actions.classes"),
                                () -> UI.getCurrent().navigate("maintenance/school-classes")   // was maintenance/classes
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.MEGAPHONE,
                                I18n.t("plan.maintenance.dashboard.quick.actions.messages"),
                                () -> UI.getCurrent().navigate("maintenance/messages")
                        )
                )
        );
    }

    @Override
    public String getPageTitle() {
        return I18n.t("plan.maintenance.dashboard.title");
    }
}