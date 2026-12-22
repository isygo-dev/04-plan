package eu.isygoit.ui.plan.aps.views.lines;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.BigDecimalField;
import eu.isygoit.dto.data.LineMaterialFlowDto;
import eu.isygoit.dto.data.MaterialDto;
import eu.isygoit.enums.LineMaterialDirection;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.plan.aps.views.common.ApsFieldHelp;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class LineMaterialFlowsEditor extends VerticalLayout {

    private final List<FlowRow> rows = new ArrayList<>();
    private final VerticalLayout rowsBox = new VerticalLayout();
    private List<MaterialDto> candidates = List.of();

    public LineMaterialFlowsEditor() {
        setPadding(false);
        setSpacing(true);
        rowsBox.setPadding(false);
        rowsBox.setSpacing(true);
        Button add = new Button(I18n.t("aps.line.material.add"), com.vaadin.flow.component.icon.VaadinIcon.PLUS
                .create(), event -> addFlow(null));
        add.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        add(rowsBox, add);
    }

    public void setCandidates(List<MaterialDto> materials) {
        candidates = materials == null ? List.of() : materials;
        for (FlowRow row : rows) {
            MaterialDto current = row.material.getValue();
            row.material.setItems(candidates);
            if (current != null) {
                candidates.stream().filter(value -> Objects.equals(value.getId(), current.getId())).findFirst()
                        .ifPresent(row.material::setValue);
            }
        }
    }

    public void setValue(List<LineMaterialFlowDto> flows) {
        rows.clear();
        rowsBox.removeAll();
        if (flows != null) {
            flows.forEach(this::addFlow);
        }
    }

    public List<LineMaterialFlowDto> getValue() {
        List<LineMaterialFlowDto> result = new ArrayList<>();
        for (FlowRow row : rows) {
            MaterialDto material = row.material.getValue();
            if (material == null || row.direction.getValue() == null || row.quantity.getValue() == null) {
                continue;
            }
            LineMaterialFlowDto flow = new LineMaterialFlowDto();
            flow.setMaterialId(material.getId());
            flow.setMaterialCode(material.getCode());
            flow.setMaterialName(material.getName());
            flow.setDirection(row.direction.getValue());
            flow.setQuantityPerRun(row.quantity.getValue());
            result.add(flow);
        }
        return result;
    }

    public Optional<String> validate() {
        Set<String> seen = new HashSet<>();
        for (FlowRow row : rows) {
            MaterialDto material = row.material.getValue();
            LineMaterialDirection direction = row.direction.getValue();
            BigDecimal quantity = row.quantity.getValue();
            if (material == null || direction == null || quantity == null || quantity.signum() <= 0) {
                return Optional.of(I18n.t("aps.line.material.error.required"));
            }
            if (!seen.add(material.getId() + ":" + direction.name())) {
                return Optional.of(I18n.t("aps.line.material.error.duplicate", material.getName()));
            }
        }
        return Optional.empty();
    }

    private void addFlow(LineMaterialFlowDto value) {
        FlowRow row = new FlowRow(value);
        rows.add(row);
        rowsBox.add(row.layout);
    }

    private final class FlowRow {
        private final ComboBox<MaterialDto> material = new ComboBox<>();
        private final ComboBox<LineMaterialDirection> direction = new ComboBox<>();
        private final BigDecimalField quantity = new BigDecimalField();
        private HorizontalLayout layout;

        private FlowRow(LineMaterialFlowDto value) {
            material.setLabel(I18n.t("aps.line.material.material"));
            material.setItems(candidates);
            material.setItemLabelGenerator(item -> item.getCode() + " — " + item.getName());
            direction.setLabel(I18n.t("aps.line.material.direction"));
            direction.setItems(LineMaterialDirection.values());
            direction.setItemLabelGenerator(item -> I18n.t("aps.material.direction." + item.name()));
            quantity.setLabel(I18n.t("aps.line.material.quantity"));
            Button remove = new Button(com.vaadin.flow.component.icon.VaadinIcon.TRASH.create(), event -> {
                rows.remove(this);
                rowsBox.remove(layout);
            });
            remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ERROR);
            remove.setTooltipText(I18n.t("aps.line.material.remove"));
            remove.setAriaLabel(I18n.t("aps.line.material.remove"));
            layout = new HorizontalLayout(material, direction,
                    ApsFieldHelp.of(quantity, I18n.t("aps.line.material.help.quantity")), remove);
            layout.setAlignItems(Alignment.END);
            layout.setWrap(true);
            fill(value);
        }

        private void fill(LineMaterialFlowDto value) {
            if (value == null) {
                return;
            }
            candidates.stream().filter(item -> Objects.equals(item.getId(), value.getMaterialId())).findFirst()
                    .ifPresentOrElse(material::setValue, () -> {
                        MaterialDto stub = new MaterialDto();
                        stub.setId(value.getMaterialId());
                        stub.setCode(value.getMaterialCode());
                        stub.setName(value.getMaterialName());
                        List<MaterialDto> withStub = new ArrayList<>(candidates);
                        withStub.add(stub);
                        material.setItems(withStub);
                        material.setValue(stub);
                    });
            direction.setValue(value.getDirection());
            quantity.setValue(value.getQuantityPerRun());
        }
    }
}
