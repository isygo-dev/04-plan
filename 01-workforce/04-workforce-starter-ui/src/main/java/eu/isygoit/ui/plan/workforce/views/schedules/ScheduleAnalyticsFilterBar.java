package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import eu.isygoit.dto.data.ScheduleProductionGlobalDto;
import eu.isygoit.dto.data.ScheduleProductionMachineSlotDto;
import eu.isygoit.dto.data.ScheduleDependencyGraphDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.notification.AppNotifications;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

final class ScheduleAnalyticsFilterBar extends HorizontalLayout {

    private record Choice(Long id, String label) {
    }

    private final ComboBox<Choice> project = new ComboBox<>(I18n.t("schedule.analytics.filter.project"));
    private final ComboBox<Choice> line = new ComboBox<>(I18n.t("schedule.analytics.filter.line"));
    private final ComboBox<Choice> machine = new ComboBox<>(I18n.t("schedule.analytics.filter.machine"));
    private final DatePicker from = new DatePicker(I18n.t("schedule.analytics.filter.from"));
    private final DatePicker to = new DatePicker(I18n.t("schedule.analytics.filter.to"));
    private final ScheduleProductionFilterState state;
    private final Consumer<String> saver;
    private final Supplier<String> loader;

    ScheduleAnalyticsFilterBar(ScheduleProductionGlobalDto global,
                               List<ScheduleProductionMachineSlotDto> machineSlots,
                               ScheduleDependencyGraphDto graph,
                               GanttPreferences preferences, ScheduleProductionFilterState state,
                               Supplier<String> loader, Consumer<String> saver) {
        this.state = state;
        this.loader = loader;
        this.saver = saver;
        addClassName("schedule-analytics-filters");
        setAlignItems(Alignment.END);
        setWidthFull();
        configure(project, projects(global));
        configure(line, lines(graph));
        configure(machine, machines(machineSlots));
        if (preferences != null) {
            select(project, preferences.projectId());
            select(line, preferences.lineId());
            select(machine, preferences.machineId());
            from.setValue(preferences.fromDate());
            to.setValue(preferences.toDate());
        }
        Button apply = new Button(I18n.t("schedule.analytics.filter.apply"), VaadinIcon.FILTER.create(),
                event -> apply(preferences));
        Button clear = new Button(I18n.t("schedule.analytics.filter.clear"), VaadinIcon.CLOSE.create(),
                event -> {
                    project.clear();
                    line.clear();
                    machine.clear();
                    from.clear();
                    to.clear();
                    apply(preferences);
                });
        from.setWidthFull();
        to.setWidthFull();
        apply.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        clear.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        Div actions = new Div(apply, clear);
        actions.addClassName("schedule-analytics-filters__actions");
        add(project, line, machine, from, to, actions);
        // A filter can be set from outside the bar (click on a line of the dependency diagram): show it.
        state.addListener(this::show);
    }

    private void show(ScheduleProductionFilterState.Filters filters) {
        select(project, filters.projectId());
        select(line, filters.lineId());
        select(machine, filters.machineId());
        from.setValue(filters.fromDate());
        to.setValue(filters.toDate());
    }

    private void configure(ComboBox<Choice> box, List<Choice> choices) {
        box.setItems(choices);
        box.setItemLabelGenerator(Choice::label);
        box.setAllowCustomValue(false);
        box.setClearButtonVisible(true);
        box.setWidthFull();
    }

    private List<Choice> projects(ScheduleProductionGlobalDto global) {
        return global.projects().stream()
                .filter(value -> value.projectId() != null)
                .map(value -> new Choice(value.projectId(),
                        Objects.toString(value.projectName(), String.valueOf(value.projectId()))))
                .sorted(Comparator.comparing(Choice::label, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
    }

    private List<Choice> lines(ScheduleDependencyGraphDto graph) {
        Map<Long, String> values = new TreeMap<>();
        graph.nodes().forEach(node -> {
            if (node.lineId() != null) {
                values.putIfAbsent(node.lineId(), Objects.toString(node.lineName(),
                        Objects.toString(node.lineCode(), String.valueOf(node.lineId()))));
            }
        });
        return values.entrySet().stream().map(entry -> new Choice(entry.getKey(), entry.getValue())).toList();
    }

    private List<Choice> machines(List<ScheduleProductionMachineSlotDto> slots) {
        Map<Long, String> values = new TreeMap<>();
        slots.forEach(slot -> {
            if (slot.machineId() != null) {
                values.putIfAbsent(slot.machineId(), Objects.toString(slot.machineName(),
                        Objects.toString(slot.machineCode(), String.valueOf(slot.machineId()))));
            }
        });
        return values.entrySet().stream().map(entry -> new Choice(entry.getKey(), entry.getValue())).toList();
    }

    private static void select(ComboBox<Choice> box, Long id) {
        if (id == null) {
            box.clear();
        } else {
            box.getListDataView().getItems().filter(value -> id.equals(value.id()))
                    .findFirst().ifPresent(box::setValue);
        }
    }

    private void apply(GanttPreferences previous) {
        LocalDate start = from.getValue();
        LocalDate end = to.getValue();
        if (start != null && end != null && end.isBefore(start)) {
            AppNotifications.error(I18n.t("schedule.analytics.filter.invalidRange"));
            return;
        }
        Long projectId = project.getValue() == null ? null : project.getValue().id();
        Long lineId = line.getValue() == null ? null : line.getValue().id();
        Long machineId = machine.getValue() == null ? null : machine.getValue().id();
        state.set(new ScheduleProductionFilterState.Filters(projectId, lineId, machineId, start, end));
        String persistedValue;
        try {
            persistedValue = loader.get();
        } catch (RuntimeException exception) {
            persistedValue = null;
            AppNotifications.error(I18n.t("schedule.analytics.filter.saveError"));
        }
        GanttPreferences persisted = GanttPreferences.decode(persistedValue);
        GanttPreferences base = persistedValue == null || persistedValue.isBlank()
                ? (previous == null ? GanttPreferences.empty() : previous) : persisted;
        String encoded = base.withAnalyticsFilters(projectId, lineId, machineId, start, end).encode();
        getUI().ifPresent(ui -> ui.getPage().executeJs(
                "window.localStorage.setItem($0, $1)", ScheduleGanttChart.PREFERENCES_KEY, encoded));
        try {
            saver.accept(encoded);
        } catch (RuntimeException exception) {
            AppNotifications.error(I18n.t("schedule.analytics.filter.saveError"));
        }
    }
}
