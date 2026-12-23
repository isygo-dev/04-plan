package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.combobox.MultiSelectComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import eu.isygoit.dto.data.ScheduleWhatIfDto;
import eu.isygoit.enums.MaterialShortagePolicy;
import eu.isygoit.i18n.I18n;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Typed "What happens if...?" modifications of a scenario (G8-S1, G4-S2, G2-S1): demand, machine added or removed,
 * absences, infinite machine capacity and material shortage policy. Builds a {@link ScheduleWhatIfDto}; the scenario
 * is computed on a copy of the request, so neither APS nor the published schedule change.
 */
final class ScheduleWhatIfFields extends VerticalLayout {

    private final IntegerField demandPercent = new IntegerField(I18n.t("schedule.whatif.demandPercent"));
    private final ComboBox<Long> machine = new ComboBox<>(I18n.t("schedule.whatif.machine"));
    private final IntegerField machineDelta = new IntegerField(I18n.t("schedule.whatif.machineDelta"));
    private final MultiSelectComboBox<Long> absentEmployees =
            new MultiSelectComboBox<>(I18n.t("schedule.whatif.absentEmployees"));
    private final DatePicker absenceStart = new DatePicker(I18n.t("schedule.whatif.absenceStart"));
    private final DatePicker absenceEnd = new DatePicker(I18n.t("schedule.whatif.absenceEnd"));
    private final Checkbox infiniteMachines = new Checkbox(I18n.t("schedule.scenario.infiniteMachineCapacity"));
    private final ComboBox<MaterialShortagePolicy> materialShortage =
            new ComboBox<>(I18n.t("schedule.whatif.materialShortage"));

    ScheduleWhatIfFields(Map<Long, String> machineLabels, Map<Long, String> employeeLabels,
                         LocalDate scheduleStart, LocalDate scheduleEnd, boolean production) {
        setPadding(false);
        setSpacing(false);
        addClassName("schedule-whatif");
        Span title = new Span(I18n.t("schedule.whatif.title"));
        title.addClassName("schedule-whatif__title");

        demandPercent.setMin(ScheduleWhatIfDto.MIN_DEMAND_PERCENT);
        demandPercent.setMax(ScheduleWhatIfDto.MAX_DEMAND_PERCENT);
        demandPercent.setStepButtonsVisible(true);
        demandPercent.setValue(100);
        demandPercent.setHelperText(I18n.t("schedule.whatif.demandPercent.help"));
        demandPercent.setVisible(production);

        machine.setItems(machineLabels.keySet());
        machine.setItemLabelGenerator(id -> machineLabels.getOrDefault(id, String.valueOf(id)));
        machine.setClearButtonVisible(true);
        machineDelta.setMin(-ScheduleWhatIfDto.MAX_CAPACITY_DELTA);
        machineDelta.setMax(ScheduleWhatIfDto.MAX_CAPACITY_DELTA);
        machineDelta.setStepButtonsVisible(true);
        machineDelta.setHelperText(I18n.t("schedule.whatif.machineDelta.help"));

        absentEmployees.setItems(employeeLabels.keySet());
        absentEmployees.setItemLabelGenerator(id -> employeeLabels.getOrDefault(id, String.valueOf(id)));
        absenceStart.setMin(scheduleStart);
        absenceStart.setMax(scheduleEnd);
        absenceStart.setValue(scheduleStart);
        absenceEnd.setMin(scheduleStart);
        absenceEnd.setMax(scheduleEnd);
        absenceEnd.setValue(scheduleEnd);

        infiniteMachines.setHelperText(I18n.t("schedule.scenario.infiniteMachineCapacity.help"));
        materialShortage.setItems(MaterialShortagePolicy.values());
        materialShortage.setItemLabelGenerator(value -> I18n.t("schedule.whatif.materialShortage." + value.name()));
        materialShortage.setValue(MaterialShortagePolicy.HARD);
        materialShortage.setAllowCustomValue(false);
        materialShortage.setHelperText(I18n.t("schedule.whatif.materialShortage.help"));
        materialShortage.setVisible(production);

        add(title, demandPercent, new HorizontalLayout(machine, machineDelta),
                absentEmployees, new HorizontalLayout(absenceStart, absenceEnd), infiniteMachines,
                materialShortage);
    }

    /** The modifications entered, or {@code null} when nothing differs from the published schedule. */
    ScheduleWhatIfDto value() {
        List<ScheduleWhatIfDto.MachineChange> machineChanges = new ArrayList<>();
        if (machine.getValue() != null && machineDelta.getValue() != null && machineDelta.getValue() != 0) {
            machineChanges.add(new ScheduleWhatIfDto.MachineChange(machine.getValue(), machineDelta.getValue()));
        }
        Set<Long> absent = absentEmployees.getValue();
        ScheduleWhatIfDto value = new ScheduleWhatIfDto(demandPercent.getValue(), machineChanges,
                List.copyOf(absent), absenceStart.getValue(), absenceEnd.getValue(),
                infiniteMachines.getValue(), materialShortage.getValue());
        return value.hasChanges() ? value : null;
    }
}
