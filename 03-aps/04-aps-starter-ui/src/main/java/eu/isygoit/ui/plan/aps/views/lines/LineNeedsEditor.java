package eu.isygoit.ui.plan.aps.views.lines;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.data.LineMachineNeedDto;
import eu.isygoit.dto.data.LineNeedMachineDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.WorkforceMachineRef;
import eu.isygoit.ui.plan.aps.views.common.ApsFieldHelp;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Editor of the machine needs of a production line: each need has a label, the number of machines to use at the same
 * time, and the list of compatible machines (alternatives) with their relative speed. The operators of the machines are
 * set in Workforce, not here.
 */
public class LineNeedsEditor extends VerticalLayout {

    private final List<NeedRow> rows = new ArrayList<>();
    private final VerticalLayout rowsBox = new VerticalLayout();
    private List<WorkforceMachineRef> candidates = List.of();

    public LineNeedsEditor() {
        setPadding(false);
        setSpacing(true);
        Span intro = new Span(I18n.t("aps.line.need.intro"));
        intro.getStyle().set("color", "var(--lumo-secondary-text-color)");
        rowsBox.setPadding(false);
        rowsBox.setSpacing(true);
        Button add = new Button(I18n.t("aps.line.need.add"), VaadinIcon.PLUS.create(), event -> addNeed(null, 1));
        add.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        add(intro, rowsBox, add);
    }

    /**
     * Sets the machines that can be chosen (the active machines of the site of the project).
     */
    public void setCandidates(List<WorkforceMachineRef> machines) {
        this.candidates = machines == null ? List.of() : machines;
        for (NeedRow row : rows) {
            for (MachineRow machineRow : row.machineRows) {
                WorkforceMachineRef current = machineRow.machine.getValue();
                machineRow.machine.setItems(candidates);
                if (current != null) {
                    candidates.stream().filter(value -> current.getId().equals(value.getId())).findFirst()
                            .ifPresent(machineRow.machine::setValue);
                }
            }
        }
    }

    public void setValue(List<LineMachineNeedDto> needs, List<LineNeedMachineDto> needMachines) {
        rows.clear();
        rowsBox.removeAll();
        if (needs == null) {
            return;
        }
        for (LineMachineNeedDto need : needs) {
            NeedRow row = addNeed(need.getLabel(), need.getMachineCount() == null ? 1 : need.getMachineCount());
            if (needMachines != null) {
                for (LineNeedMachineDto machine : needMachines) {
                    if (machine.getNeedLabel() != null && machine.getNeedLabel().equalsIgnoreCase(need.getLabel())) {
                        row.addMachine(machine.getMachineId(), machine.getSpeedPercent());
                    }
                }
            }
        }
    }

    public List<LineMachineNeedDto> needs() {
        List<LineMachineNeedDto> result = new ArrayList<>();
        for (NeedRow row : rows) {
            result.add(new LineMachineNeedDto(row.label.getValue().trim(), row.count.getValue()));
        }
        return result;
    }

    public List<LineNeedMachineDto> needMachines() {
        List<LineNeedMachineDto> result = new ArrayList<>();
        for (NeedRow row : rows) {
            for (MachineRow machineRow : row.machineRows) {
                WorkforceMachineRef machine = machineRow.machine.getValue();
                if (machine != null) {
                    result.add(new LineNeedMachineDto(row.label.getValue().trim(), machine.getId(),
                            machine.getCode(), machine.getName(),
                            machineRow.speed.getValue() == null ? 100 : machineRow.speed.getValue()));
                }
            }
        }
        return result;
    }

    /**
     * @return a message when the needs are incomplete: missing or repeated label, bad count, a need with fewer
     * compatible machines than machines to use, or a machine repeated inside a need
     */
    public Optional<String> validate() {
        Set<String> labels = new HashSet<>();
        for (NeedRow row : rows) {
            String label = row.label.getValue() == null ? "" : row.label.getValue().trim();
            if (label.isEmpty()) {
                return Optional.of(I18n.t("aps.line.error.need.label"));
            }
            if (!labels.add(label.toLowerCase(Locale.ROOT))) {
                return Optional.of(I18n.t("aps.line.error.need.duplicate", label));
            }
            if (row.count.getValue() == null || row.count.getValue() < 1) {
                return Optional.of(I18n.t("aps.line.error.need.count", label));
            }
            Set<Long> chosen = new HashSet<>();
            for (MachineRow machineRow : row.machineRows) {
                WorkforceMachineRef machine = machineRow.machine.getValue();
                if (machine != null && !chosen.add(machine.getId())) {
                    return Optional.of(I18n.t("aps.line.error.need.machine.duplicate", label));
                }
            }
            if (chosen.size() < row.count.getValue()) {
                return Optional.of(I18n.t("aps.line.error.need.machines", label, row.count.getValue(), chosen.size()));
            }
        }
        return Optional.empty();
    }

    private NeedRow addNeed(String label, int count) {
        NeedRow row = new NeedRow(label, count);
        rows.add(row);
        rowsBox.add(row.layout);
        return row;
    }

    private final class NeedRow {
        private final TextField label = new TextField();
        private final IntegerField count = new IntegerField();
        private final List<MachineRow> machineRows = new ArrayList<>();
        private final VerticalLayout machinesBox = new VerticalLayout();
        private final Div layout = new Div();

        private NeedRow(String labelValue, int countValue) {
            label.setLabel(I18n.t("aps.line.need.label"));
            label.setValue(labelValue == null ? "" : labelValue);
            label.setMaxLength(100);
            label.setRequiredIndicatorVisible(true);
            count.setLabel(I18n.t("aps.line.need.count"));
            count.setMin(1);
            count.setStepButtonsVisible(true);
            count.setValue(countValue);
            Button remove = new Button(VaadinIcon.TRASH.create(), event -> removeNeed());
            remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ERROR);
            remove.setTooltipText(I18n.t("aps.line.need.remove"));
            remove.setAriaLabel(I18n.t("aps.line.need.remove"));
            HorizontalLayout header = new HorizontalLayout(label, ApsFieldHelp.of(count,
                    I18n.t("aps.line.help.need.count")), remove);
            header.setAlignItems(Alignment.END);
            machinesBox.setPadding(false);
            machinesBox.setSpacing(false);
            Button addMachine = new Button(I18n.t("aps.line.need.machine.add"), VaadinIcon.PLUS.create(),
                    event -> addMachine(null, 100));
            addMachine.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
            layout.add(header, machinesBox, addMachine);
            layout.getStyle().set("border", "1px solid var(--lumo-contrast-10pct)")
                    .set("border-radius", "var(--lumo-border-radius-m)").set("padding", "var(--lumo-space-m)")
                    .set("width", "100%").set("box-sizing", "border-box");
        }

        private void addMachine(Long machineId, Integer speed) {
            MachineRow machineRow = new MachineRow(this, machineId, speed == null ? 100 : speed);
            machineRows.add(machineRow);
            machinesBox.add(machineRow.layout);
        }

        private void removeNeed() {
            rows.remove(this);
            rowsBox.remove(layout);
        }
    }

    private final class MachineRow {
        private final ComboBox<WorkforceMachineRef> machine = new ComboBox<>();
        private final IntegerField speed = new IntegerField();
        private HorizontalLayout layout;

        private MachineRow(NeedRow owner, Long machineId, int speedValue) {
            machine.setLabel(I18n.t("aps.line.need.machine"));
            machine.setItems(candidates);
            machine.setItemLabelGenerator(value -> value.getCode() + " — " + value.getName());
            if (machineId != null) {
                candidates.stream().filter(value -> machineId.equals(value.getId())).findFirst()
                        .ifPresent(machine::setValue);
            }
            speed.setLabel(I18n.t("aps.line.need.speed"));
            speed.setMin(1);
            speed.setMax(200);
            speed.setStepButtonsVisible(true);
            speed.setValue(speedValue);
            Button remove = new Button(VaadinIcon.CLOSE_SMALL.create(), event -> {
                owner.machineRows.remove(this);
                owner.machinesBox.remove(this.layout);
            });
            remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
            remove.setTooltipText(I18n.t("aps.line.need.machine.remove"));
            remove.setAriaLabel(I18n.t("aps.line.need.machine.remove"));
            layout = new HorizontalLayout(machine, ApsFieldHelp.of(speed, I18n.t("aps.line.help.need.speed")), remove);
            layout.setAlignItems(Alignment.END);
        }
    }
}
