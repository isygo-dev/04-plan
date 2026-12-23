package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import eu.isygoit.dto.data.ScheduleSkillCapacityWeekDto;
import eu.isygoit.i18n.I18n;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Staff load against capacity by skill and week, with the most loaded skill of each week flagged (G2-S1). */
final class ScheduleSkillCapacityWeekSection extends Div {

    ScheduleSkillCapacityWeekSection(List<ScheduleSkillCapacityWeekDto> rows) {
        addClassName("schedule-skill-capacity-weeks");
        Span description = new Span(I18n.t("schedule.analytics.skillCapacity.description"));
        add(description);
        if (rows == null || rows.isEmpty()) {
            add(new Span(I18n.t("schedule.analytics.skillCapacity.empty")));
            return;
        }
        Grid<ScheduleSkillCapacityWeekDto> grid = new Grid<>(ScheduleSkillCapacityWeekDto.class, false);
        grid.addColumn(value -> Objects.toString(value.skillName(), value.skillCode()))
                .setHeader(I18n.t("schedule.analytics.skillCapacity.skill"));
        grid.addColumn(ScheduleSkillCapacityWeekDto::weekStart)
                .setHeader(I18n.t("schedule.analytics.date"));
        grid.addColumn(value -> format(value.loadHours()) + " / " + format(value.capacityHours()))
                .setHeader(I18n.t("schedule.analytics.skillCapacity.hours"));
        grid.addColumn(value -> format(value.utilizationPercent()) + "%")
                .setHeader(I18n.t("schedule.analytics.machine.utilization"));
        grid.addComponentColumn(value -> value.highestUtilization()
                        ? new Span(I18n.t("schedule.analytics.highestUtilization")) : new Span("—"))
                .setHeader(I18n.t("schedule.analytics.highestUtilization"));
        grid.setItems(rows);
        grid.setAllRowsVisible(rows.size() <= 20);
        add(grid);
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
