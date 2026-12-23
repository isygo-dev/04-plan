package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import eu.isygoit.dto.data.ScheduleStabilityReportDto;
import eu.isygoit.i18n.I18n;

/** Before/after report of the last reoptimization: kept and moved tasks with the reason of each move (G9-S3). */
final class ScheduleStabilityPanel extends Div {

    ScheduleStabilityPanel(ScheduleStabilityReportDto report) {
        addClassName("schedule-stability");
        add(new Span(I18n.t("schedule.stability.summary", String.valueOf(report.keptTasks()),
                String.valueOf(report.movedTasks()))));
        if (report.outsideScopeChanged() > 0) {
            Span warning = new Span(I18n.t("schedule.stability.outsideScope",
                    String.valueOf(report.outsideScopeChanged())));
            warning.addClassName("schedule-stability__warning");
            add(warning);
        }
        if (report.moves().isEmpty()) {
            add(new Span(I18n.t("schedule.stability.none")));
            return;
        }
        Grid<ScheduleStabilityReportDto.Move> grid = new Grid<>(ScheduleStabilityReportDto.Move.class, false);
        grid.addColumn(ScheduleStabilityReportDto.Move::taskId).setHeader(I18n.t("schedule.stability.task"))
                .setAutoWidth(true);
        grid.addColumn(ScheduleStabilityReportDto.Move::before).setHeader(I18n.t("schedule.stability.before"));
        grid.addColumn(ScheduleStabilityReportDto.Move::after).setHeader(I18n.t("schedule.stability.after"));
        grid.addColumn(move -> I18n.t("schedule.stability.reason." + move.reason()))
                .setHeader(I18n.t("schedule.stability.reason"));
        grid.setItems(report.moves());
        grid.setAllRowsVisible(report.moves().size() <= 20);
        add(grid);
    }
}
