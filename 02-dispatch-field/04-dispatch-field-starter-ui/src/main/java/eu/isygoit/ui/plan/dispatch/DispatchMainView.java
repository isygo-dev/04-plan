package eu.isygoit.ui.plan.dispatch;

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
import eu.isygoit.ui.plan.dispatch.layout.DispatchMainLayout;
import eu.isygoit.ui.plan.dispatch.views.dashboard.DailyBriefPanel;
import eu.isygoit.ui.plan.dispatch.views.dashboard.DispatchStatisticsPanel;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

@RouteAlias(value = "dispatch/home", layout = DispatchMainLayout.class)
@RouteAlias(value = "dispatch/dashboard", layout = DispatchMainLayout.class)
@SpringComponent
@RouteScope
@Route(value = "dispatch", layout = DispatchMainLayout.class)
public class DispatchMainView extends ManagementVerticalView implements HasDynamicTitle {

    private final UI ui;
    private final DispatchStatisticsPanel statsPanel;

    @Autowired
    public DispatchMainView(DashboardStatsServiceApi dashboardStatsService,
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
        statsPanel = new DispatchStatisticsPanel(
                ui, dashboardStatsService, staffService, recipientGroupService);
        // Single floating refresh button per page (owned by the statistics panel): reloads the brief too.
        statsPanel.addRefreshAction(dailyBriefPanel::refresh);
        add(statsPanel);
    }

    private PageHeader buildHeader() {
        return new PageHeader("plan.dispatch.dashboard.title", "plan.dispatch.dashboard.subtitle");
    }

    private DashboardShortcutsBar buildShortcutsBar() {
        return new DashboardShortcutsBar(
                I18n.t("plan.dispatch.dashboard.quick.actions"),
                List.of(
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.CHART_LINE,
                                I18n.t("plan.dispatch.dashboard.quick.actions.performance"),
                                () -> UI.getCurrent().navigate("dispatch/performance")
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.MONEY,
                                I18n.t("plan.dispatch.dashboard.quick.actions.budget"),
                                () -> UI.getCurrent().navigate("dispatch/budget")
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.USERS,
                                I18n.t("plan.dispatch.dashboard.quick.actions.staff"),
                                () -> UI.getCurrent().navigate("dispatch/staff")
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.BOOK,
                                I18n.t("plan.dispatch.dashboard.quick.actions.classes"),
                                () -> UI.getCurrent().navigate("dispatch/school-classes")   // was dispatch/classes
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.MEGAPHONE,
                                I18n.t("plan.dispatch.dashboard.quick.actions.messages"),
                                () -> UI.getCurrent().navigate("dispatch/messages")
                        )
                )
        );
    }

    @Override
    public String getPageTitle() {
        return I18n.t("plan.dispatch.dashboard.title");
    }
}