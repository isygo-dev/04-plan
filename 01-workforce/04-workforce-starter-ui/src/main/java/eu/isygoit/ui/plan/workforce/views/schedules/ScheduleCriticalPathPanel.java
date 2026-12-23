package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import eu.isygoit.dto.data.ScheduleCriticalPathDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.navigation.DeepLink;

import java.util.List;
import java.util.Objects;

/**
 * Critical path of each production order (G2-S2): the lines whose slip of one shift delays the delivery are flagged,
 * with their margin in shifts (0 or less = critical). Read-only.
 */
final class ScheduleCriticalPathPanel extends Div {

    ScheduleCriticalPathPanel(List<ScheduleCriticalPathDto> paths) {
        addClassName("schedule-critical-path");
        Span help = new Span(I18n.t("schedule.analytics.criticalPath.description"));
        help.addClassName("schedule-critical-path__description");
        add(help);
        if (paths == null || paths.stream().allMatch(path -> path.steps().isEmpty())) {
            add(new Span(I18n.t("schedule.analytics.criticalPath.empty")));
            return;
        }
        for (ScheduleCriticalPathDto path : paths) {
            if (path.steps().isEmpty()) {
                continue;
            }
            Span title = new Span(I18n.t("schedule.analytics.criticalPath.order",
                    Objects.toString(path.orderCode(), String.valueOf(path.orderId())),
                    Objects.toString(path.lineName(), ""), String.valueOf(path.dueDate())));
            title.addClassName("schedule-critical-path__title");
            Div block = new Div(title, DeepLink.link(I18n.t("workforce.link.aps.order.open"), "aps/production-orders",
                    path.orderCode(), I18n.t("workforce.link.aps.order")));
            if (path.late()) {
                Span late = new Span(I18n.t("schedule.analytics.criticalPath.late"));
                late.addClassName("schedule-critical-path__late");
                block.add(late);
            }
            Grid<ScheduleCriticalPathDto.Step> grid = new Grid<>(ScheduleCriticalPathDto.Step.class, false);
            grid.addComponentColumn(step -> DeepLink.link(Objects.toString(step.lineName(), step.lineCode()),
                            "aps/production-lines", step.lineName(), I18n.t("workforce.link.aps.line")))
                    .setHeader(I18n.t("schedule.analytics.criticalPath.line"));
            grid.addColumn(ScheduleCriticalPathDto.Step::start)
                    .setHeader(I18n.t("schedule.analytics.criticalPath.start"));
            grid.addColumn(ScheduleCriticalPathDto.Step::end)
                    .setHeader(I18n.t("schedule.analytics.criticalPath.end"));
            grid.addColumn(ScheduleCriticalPathDto.Step::slackShifts)
                    .setHeader(I18n.t("schedule.analytics.criticalPath.slack"));
            grid.addComponentColumn(step -> {
                Span badge = new Span(step.critical() ? I18n.t("schedule.analytics.criticalPath.critical") : "—");
                if (step.critical()) {
                    badge.addClassName("schedule-critical-path__critical");
                    badge.getElement().setAttribute("title", I18n.t("schedule.analytics.criticalPath.critical.tooltip"));
                }
                return badge;
            }).setHeader(I18n.t("schedule.analytics.criticalPath.status"));
            grid.setItems(path.steps());
            grid.setAllRowsVisible(true);
            block.add(grid);
            add(block);
        }
    }
}
