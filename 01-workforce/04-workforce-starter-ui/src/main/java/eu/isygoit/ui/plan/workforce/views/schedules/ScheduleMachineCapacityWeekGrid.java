package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.progressbar.ProgressBar;
import eu.isygoit.dto.data.ScheduleMachineCapacityWeekDto;
import eu.isygoit.i18n.I18n;

import java.util.List;
import java.util.Locale;

final class ScheduleMachineCapacityWeekGrid extends Div {

    ScheduleMachineCapacityWeekGrid(List<ScheduleMachineCapacityWeekDto> rows) {
        addClassName("schedule-machine-capacity-weeks");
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
