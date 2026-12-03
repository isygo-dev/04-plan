package eu.isygoit.ui.edyra.sispatchfield;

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
import eu.isygoit.ui.edyra.sispatchfield.layout.EdyraDispatchFieldMainLayout;
import eu.isygoit.ui.edyra.sispatchfield.views.dashboard.DailyBriefPanel;
import eu.isygoit.ui.edyra.sispatchfield.views.dashboard.EdyraDispatchFieldStatisticsPanel;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

@RouteAlias(value = "edyra-sispatchfield/home", layout = EdyraDispatchFieldMainLayout.class)
@RouteAlias(value = "edyra-sispatchfield/dashboard", layout = EdyraDispatchFieldMainLayout.class)
@SpringComponent
@RouteScope
@Route(value = "edyra-sispatchfield", layout = EdyraDispatchFieldMainLayout.class)
public class EdyraDispatchFieldMainView extends ManagementVerticalView implements HasDynamicTitle {

    private final UI ui;
    private final EdyraDispatchFieldStatisticsPanel statsPanel;

    @Autowired
    public EdyraDispatchFieldMainView(DashboardStatsServiceApi dashboardStatsService,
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
        statsPanel = new EdyraDispatchFieldStatisticsPanel(
                ui, dashboardStatsService, staffService, recipientGroupService);
        // Single floating refresh button per page (owned by the statistics panel): reloads the brief too.
        statsPanel.addRefreshAction(dailyBriefPanel::refresh);
        add(statsPanel);
    }

    private PageHeader buildHeader() {
        return new PageHeader("edyra.sispatchfield.dashboard.title", "edyra.sispatchfield.dashboard.subtitle");
    }

    private DashboardShortcutsBar buildShortcutsBar() {
        return new DashboardShortcutsBar(
                I18n.t("edyra.sispatchfield.dashboard.quick.actions"),
                List.of(
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.CHART_LINE,
                                I18n.t("edyra.sispatchfield.dashboard.quick.actions.performance"),
                                () -> UI.getCurrent().navigate("edyra-sispatchfield/performance")
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.MONEY,
                                I18n.t("edyra.sispatchfield.dashboard.quick.actions.budget"),
                                () -> UI.getCurrent().navigate("edyra-sispatchfield/budget")
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.USERS,
                                I18n.t("edyra.sispatchfield.dashboard.quick.actions.staff"),
                                () -> UI.getCurrent().navigate("edyra-sispatchfield/staff")
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.BOOK,
                                I18n.t("edyra.sispatchfield.dashboard.quick.actions.classes"),
                                () -> UI.getCurrent().navigate("edyra-sispatchfield/school-classes")   // was edyra-sispatchfield/classes
                        ),
                        new DashboardShortcutsBar.Shortcut(
                                VaadinIcon.MEGAPHONE,
                                I18n.t("edyra.sispatchfield.dashboard.quick.actions.messages"),
                                () -> UI.getCurrent().navigate("edyra-sispatchfield/messages")
                        )
                )
        );
    }

    @Override
    public String getPageTitle() {
        return I18n.t("edyra.sispatchfield.dashboard.title");
    }
}