package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.progressbar.ProgressBar;
import eu.isygoit.dto.data.ScheduleBottleneckDto;
import eu.isygoit.dto.data.ScheduleMachineCapacityWeekDto;
import eu.isygoit.dto.data.ScheduleSkillCapacityWeekDto;
import eu.isygoit.i18n.I18n;

import java.util.List;
import java.util.Locale;

final class ScheduleMachineCapacityWeekGrid extends Div {

    ScheduleMachineCapacityWeekGrid(List<ScheduleMachineCapacityWeekDto> rows, List<ScheduleBottleneckDto> bottlenecks,
                                    List<ScheduleSkillCapacityWeekDto> skillWeeks) {
        addClassName("schedule-machine-capacity-weeks");
        add(bottleneckSection(bottlenecks));
        add(new ScheduleSkillCapacityWeekSection(skillWeeks));
        if (rows == null || rows.isEmpty()) {
            add(new Span(I18n.t("schedule.analytics.noMachineSlots")));
            return;
        }
        Grid<ScheduleMachineCapacityWeekDto> grid = new Grid<>(ScheduleMachineCapacityWeekDto.class, false);
        grid.addColumn(ScheduleMachineCapacityWeekDto::machineName)
                .setHeader(I18n.t("schedule.analytics.machine"));
        grid.addColumn(ScheduleMachineCapacityWeekDto::weekStart)
                .setHeader(I18n.t("schedule.analytics.date"));
        grid.addColumn(value -> value.load() + " / " + value.capacity())
                .setHeader(I18n.t("schedule.analytics.machine.capacity"));
        grid.addComponentColumn(this::utilization)
                .setHeader(I18n.t("schedule.analytics.machine.utilization"));
        grid.addComponentColumn(value -> value.highestUtilization()
                        ? new Span(I18n.t("schedule.analytics.highestUtilization")) : new Span("—"))
                .setHeader(I18n.t("schedule.analytics.highestUtilization"));
        grid.setItems(rows);
        grid.setAllRowsVisible(rows.size() <= 20);
        add(grid);
    }

    private Div bottleneckSection(List<ScheduleBottleneckDto> bottlenecks) {
        Div section = new Div();
        section.addClassName("schedule-bottlenecks");
        if (bottlenecks == null || bottlenecks.isEmpty()) {
            section.add(new Span(I18n.t("schedule.analytics.bottleneck.none")));
            return section;
        }
        ScheduleBottleneckDto top = bottlenecks.get(0);
        Span headline = new Span(I18n.t("schedule.analytics.bottleneck.headline",
                java.util.Objects.toString(top.machineName(), top.machineCode()),
                String.valueOf(top.blockedSlots()), String.valueOf(top.blockedQuantity())));
        headline.addClassName("schedule-bottlenecks__headline");
        headline.getElement().setAttribute("title", I18n.t("schedule.analytics.bottleneck.tooltip"));
        Grid<ScheduleBottleneckDto> grid = new Grid<>(ScheduleBottleneckDto.class, false);
        grid.addColumn(value -> java.util.Objects.toString(value.machineName(), value.machineCode()))
                .setHeader(I18n.t("schedule.analytics.machine"));
        grid.addColumn(ScheduleBottleneckDto::blockedSlots)
                .setHeader(I18n.t("schedule.analytics.bottleneck.slots"));
        grid.addColumn(ScheduleBottleneckDto::blockedQuantity)
                .setHeader(I18n.t("schedule.analytics.bottleneck.quantity"));
        grid.addColumn(value -> String.format(Locale.ROOT, "%.1f%%", value.peakUtilizationPercent()))
                .setHeader(I18n.t("schedule.analytics.bottleneck.peak"));
        grid.setItems(bottlenecks);
        grid.setAllRowsVisible(bottlenecks.size() <= 10);
        section.add(headline, grid);
        return section;
    }

    private Div utilization(ScheduleMachineCapacityWeekDto row) {
        ProgressBar bar = new ProgressBar();
        bar.setMin(0);
        bar.setMax(1);
        bar.setValue(Math.max(0, Math.min(1, row.utilizationPercent() / 100)));
        bar.setWidth("7rem");
        Span label = new Span(String.format(Locale.ROOT, "%.1f%%", row.utilizationPercent()));
        Div result = new Div();
        result.add(bar, label);
        result.addClassName("schedule-capacity-utilization");
        return result;
    }
}
