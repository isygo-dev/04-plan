package eu.isygoit.ui.plan.aps;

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
import eu.isygoit.ui.plan.aps.layout.ApsMainLayout;
import eu.isygoit.ui.plan.aps.views.dashboard.DailyBriefPanel;
import eu.isygoit.ui.plan.aps.views.dashboard.ApsStatisticsPanel;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

@RouteAlias(value = "aps/home", layout = ApsMainLayout.class)
@RouteAlias(value = "aps/dashboard", layout = ApsMainLayout.class)
@SpringComponent
@RouteScope
@Route(value = "aps", layout = ApsMainLayout.class)
public class ApsMainView extends ManagementVerticalView implements HasDynamicTitle {

    private final UI ui;
    private final ApsStatisticsPanel statsPanel;

    @Autowired
    public ApsMainView(DashboardStatsServiceApi dashboardStatsService,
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
        statsPanel = new ApsStatisticsPanel(
                ui, dashboardStatsService, staffService, recipientGroupService);
        // Single floating refresh button per page (owned by the statistics panel): reloads the brief too.
        statsPanel.addRefreshAction(dailyBriefPanel::refresh);
        add(statsPanel);
    }

    private PageHeader buildHeader() {
        return new PageHeader("plan.aps.dashboard.title", "plan.aps.dashboard.subtitle");
    }

    private DashboardShortcutsBar buildShortcutsBar() {
        return new DashboardShortcutsBar(
                I18n.t("plan.aps.dashboard.quick.actions"),
                List.of(
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.CHART_LINE,
                                I18n.t("plan.aps.dashboard.quick.actions.performance"),
                                () -> UI.getCurrent().navigate("aps/performance")
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.MONEY,
                                I18n.t("plan.aps.dashboard.quick.actions.budget"),
                                () -> UI.getCurrent().navigate("aps/budget")
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.USERS,
                                I18n.t("plan.aps.dashboard.quick.actions.staff"),
                                () -> UI.getCurrent().navigate("aps/staff")
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.BOOK,
                                I18n.t("plan.aps.dashboard.quick.actions.classes"),
                                () -> UI.getCurrent().navigate("aps/school-classes")   // was aps/classes
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.MEGAPHONE,
                                I18n.t("plan.aps.dashboard.quick.actions.messages"),
                                () -> UI.getCurrent().navigate("aps/messages")
                        )
                )
        );
    }

    @Override
    public String getPageTitle() {
        return I18n.t("plan.aps.dashboard.title");
    }
}