package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import eu.isygoit.ui.common.component.GridPager;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.progressbar.ProgressBar;
import eu.isygoit.dto.data.ScheduleProductionMachineSlotDto;
import eu.isygoit.i18n.I18n;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

final class ScheduleProductionMachineGrid extends Div {

    private final List<ScheduleProductionMachineSlotDto> slots;
    private final Grid<ScheduleProductionMachineSlotDto> grid = new Grid<>(ScheduleProductionMachineSlotDto.class,
            false);
    private final GridPager<ScheduleProductionMachineSlotDto> pager = SchedulePaging.pager(grid);
    private ScheduleProductionFilterState.Filters filters =
            new ScheduleProductionFilterState.Filters(null, null, null, null, null);

    ScheduleProductionMachineGrid(List<ScheduleProductionMachineSlotDto> slots,
                                  ScheduleProductionFilterState filterState) {
        this.slots = slots == null ? List.of() : List.copyOf(slots);
        addClassName("schedule-production-machines");
        grid.addColumn(value -> Objects.toString(value.machineCode(), value.machineName()))
                .setHeader(I18n.t("schedule.analytics.machine"));
        grid.addColumn(ScheduleProductionMachineSlotDto::workDate)
                .setHeader(I18n.t("schedule.analytics.date"));
        grid.addColumn(ScheduleProductionMachineSlotDto::shiftName)
                .setHeader(I18n.t("schedule.analytics.shift"));
        grid.addComponentColumn(this::status)
                .setHeader(I18n.t("schedule.analytics.status"));
        grid.addColumn(value -> String.join(", ", value.projectNames()))
                .setHeader(I18n.t("schedule.analytics.projects"));
        grid.addColumn(value -> String.join(", ", value.lineNames()))
                .setHeader(I18n.t("schedule.analytics.lines"));
        grid.addColumn(value -> value.usedCapacity() + " / " + value.capacity())
                .setHeader(I18n.t("schedule.analytics.machine.capacity"));
        grid.addComponentColumn(this::utilization)
                .setHeader(I18n.t("schedule.analytics.machine.utilization"));
        add(grid);
        filters = filterState.get();
        filterState.addListener(value -> {
            filters = value;
            refresh();
        });
        refresh();
    }

    private Span status(ScheduleProductionMachineSlotDto slot) {
        String value = Objects.toString(slot.status(), "UNKNOWN");
        Span status = new Span(I18n.t("schedule.analytics.machine.status."
                + value.toLowerCase(Locale.ROOT)));
        status.addClassName("schedule-production-machine-status");
        status.addClassName("schedule-production-machine-status--" + value.toLowerCase(Locale.ROOT));
        return status;
    }

    private HorizontalLayout utilization(ScheduleProductionMachineSlotDto slot) {
        ProgressBar bar = new ProgressBar();
        bar.setMin(0);
        bar.setMax(1);
        bar.setValue(Math.max(0, Math.min(1, slot.utilizationPercent() / 100)));
        bar.setWidth("7rem");
        Span label = new Span(String.format(Locale.ROOT, "%.1f%%", slot.utilizationPercent()));
        HorizontalLayout result = new HorizontalLayout(bar, label);
        result.setAlignItems(HorizontalLayout.Alignment.CENTER);
        result.setSpacing(true);
        result.setPadding(false);
        return result;
    }

    private void refresh() {
        List<ScheduleProductionMachineSlotDto> filtered = slots.stream()
                .filter(slot -> filters.machineId() == null || filters.machineId().equals(slot.machineId()))
                .filter(slot -> filters.projectId() == null || slot.projectIds().contains(filters.projectId()))
                .filter(slot -> filters.lineId() == null || slot.lineIds().contains(filters.lineId()))
                .filter(slot -> filters.includes(slot.workDate()))
                .toList();
        if (filtered.isEmpty()) {
            removeAll();
            add(new Span(I18n.t("schedule.analytics.noMachineSlots")));
        } else if (grid.getParent().isEmpty()) {
            add(grid);
        }
        if (!filtered.isEmpty()) {
            pager.setItems(filtered);
        }
    }
}
