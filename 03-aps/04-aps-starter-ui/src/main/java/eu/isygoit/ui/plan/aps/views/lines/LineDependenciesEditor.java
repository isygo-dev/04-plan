package eu.isygoit.ui.plan.aps.views.lines;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.data.LineDependencyDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.enums.LineDependencyType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.plan.aps.views.common.ApsFieldHelp;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Editor of the dependencies of a production line on other lines of the same site. Which parameter is shown depends on
 * the type of the dependency (delay in shifts, quantity threshold, or condition). All the dependencies of a line must
 * hold at the same time.
 */
public class LineDependenciesEditor extends VerticalLayout {

    private final List<DependencyRow> rows = new ArrayList<>();
    private final VerticalLayout rowsBox = new VerticalLayout();
    private final Span cycleError = new Span();
    private List<ProductionLineDto> candidates = List.of();

    public LineDependenciesEditor() {
        setPadding(false);
        setSpacing(true);
        Span intro = new Span(I18n.t("aps.line.dep.intro"));
        intro.getStyle().set("color", "var(--lumo-secondary-text-color)");
        rowsBox.setPadding(false);
        rowsBox.setSpacing(true);
        cycleError.getStyle().set("color", "var(--lumo-error-text-color)");
        cycleError.setVisible(false);
        Button add = new Button(I18n.t("aps.line.dep.add"), VaadinIcon.PLUS.create(), event -> addDependency(null));
        add.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        add(intro, rowsBox, cycleError, add);
    }

    /**
     * Sets the lines that can be chosen as upstream lines (the other active lines of the site).
     */
    public void setCandidates(List<ProductionLineDto> lines) {
        this.candidates = lines == null ? List.of() : lines;
        for (DependencyRow row : rows) {
            ProductionLineDto current = row.upstream.getValue();
            row.upstream.setItems(candidates);
            if (current != null) {
                candidates.stream().filter(value -> current.getId().equals(value.getId())).findFirst()
                        .ifPresent(row.upstream::setValue);
            }
        }
    }

    public void setValue(List<LineDependencyDto> dependencies) {
        rows.clear();
        rowsBox.removeAll();
        if (dependencies != null) {
            dependencies.forEach(this::addDependency);
        }
    }

    public List<LineDependencyDto> getValue() {
        List<LineDependencyDto> result = new ArrayList<>();
        for (DependencyRow row : rows) {
            ProductionLineDto upstream = row.upstream.getValue();
            LineDependencyType type = row.type.getValue();
            if (upstream == null || type == null) {
                continue;
            }
            LineDependencyDto dependency = new LineDependencyDto();
            dependency.setUpstreamLineId(upstream.getId());
            dependency.setUpstreamLineCode(upstream.getCode());
            dependency.setUpstreamLineName(upstream.getName());
            dependency.setType(type);
            switch (type) {
                case SEQUENTIAL, TEMPORAL -> dependency.setShiftOffset(row.offset.getValue());
                case QUANTITY -> dependency.setQuantityThreshold(
                        row.threshold.getValue() == null ? null : row.threshold.getValue().longValue());
                case CONDITIONAL -> {
                    dependency.setConditionLabel(row.condition.getValue().trim());
                    dependency.setConditionSatisfied(row.satisfied.getValue());
                }
                case SIMULTANEOUS -> {
                    // no parameter
                }
            }
            result.add(dependency);
        }
        return result;
    }

    /**
     * Shows the message (for example a dependency cycle refused by the service) under the table; null hides it.
     */
    public void showError(String message) {
        cycleError.setText(message == null ? "" : message);
        cycleError.setVisible(message != null && !message.isBlank());
    }

    /**
     * @return a message when a dependency is incomplete: no upstream line, no type, a missing parameter, a repeated
     * dependency
     */
    public Optional<String> validate() {
        Set<String> seen = new HashSet<>();
        for (DependencyRow row : rows) {
            if (row.upstream.getValue() == null || row.type.getValue() == null) {
                return Optional.of(I18n.t("aps.line.error.dep.incomplete"));
            }
            LineDependencyType type = row.type.getValue();
            if (!seen.add(row.upstream.getValue().getId() + ":" + type)) {
                return Optional.of(I18n.t("aps.line.error.dep.duplicate", row.upstream.getValue().getName()));
            }
            switch (type) {
                case TEMPORAL -> {
                    if (row.offset.getValue() == null || row.offset.getValue() < 1) {
                        return Optional.of(I18n.t("aps.line.error.dep.offset"));
                    }
                }
                case QUANTITY -> {
                    if (row.threshold.getValue() == null || row.threshold.getValue() < 1) {
                        return Optional.of(I18n.t("aps.line.error.dep.threshold"));
                    }
                }
                case CONDITIONAL -> {
                    if (row.condition.getValue() == null || row.condition.getValue().isBlank()) {
                        return Optional.of(I18n.t("aps.line.error.dep.condition"));
                    }
                }
                default -> {
                    // no required parameter
                }
            }
        }
        return Optional.empty();
    }

    private void addDependency(LineDependencyDto value) {
        DependencyRow row = new DependencyRow(value);
        rows.add(row);
        rowsBox.add(row.layout);
    }

    private final class DependencyRow {
        private final ComboBox<ProductionLineDto> upstream = new ComboBox<>();
        private final ComboBox<LineDependencyType> type = new ComboBox<>();
        private final IntegerField offset = new IntegerField();
        private final IntegerField threshold = new IntegerField();
        private final TextField condition = new TextField();
        private final Checkbox satisfied = new Checkbox();
        private HorizontalLayout layout;

        private DependencyRow(LineDependencyDto value) {
            upstream.setLabel(I18n.t("aps.line.dep.upstream"));
            upstream.setItems(candidates);
            upstream.setItemLabelGenerator(line -> line.getName());
            type.setLabel(I18n.t("aps.line.dep.type"));
            type.setItems(LineDependencyType.values());
            type.setItemLabelGenerator(item -> I18n.t("aps.dependency.type." + item.name()));
            offset.setLabel(I18n.t("aps.line.dep.offset"));
            offset.setMin(0);
            offset.setStepButtonsVisible(true);
            threshold.setLabel(I18n.t("aps.line.dep.threshold"));
            threshold.setMin(1);
            condition.setLabel(I18n.t("aps.line.dep.condition"));
            condition.setMaxLength(100);
            satisfied.setLabel(I18n.t("aps.line.dep.satisfied"));
            type.addValueChangeListener(event -> refreshParameters());
            Button remove = new Button(VaadinIcon.TRASH.create(), event -> {
                rows.remove(this);
                rowsBox.remove(this.layout);
            });
            remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ERROR);
            remove.setTooltipText(I18n.t("aps.line.dep.remove"));
            remove.setAriaLabel(I18n.t("aps.line.dep.remove"));
            layout = new HorizontalLayout(upstream, ApsFieldHelp.of(type, I18n.t("aps.line.help.dep.type")), offset,
                    threshold, condition, satisfied, remove);
            layout.setAlignItems(Alignment.END);
            layout.setWrap(true);
            fill(value);
            refreshParameters();
        }

        private void fill(LineDependencyDto value) {
            if (value == null) {
                return;
            }
            candidates.stream().filter(line -> line.getId().equals(value.getUpstreamLineId())).findFirst()
                    .ifPresentOrElse(upstream::setValue, () -> {
                        ProductionLineDto stub = new ProductionLineDto();
                        stub.setId(value.getUpstreamLineId());
                        stub.setCode(value.getUpstreamLineCode());
                        stub.setName(value.getUpstreamLineName());
                        List<ProductionLineDto> withStub = new ArrayList<>(candidates);
                        withStub.add(stub);
                        upstream.setItems(withStub);
                        upstream.setValue(stub);
                    });
            type.setValue(value.getType());
            offset.setValue(value.getShiftOffset());
            threshold.setValue(value.getQuantityThreshold() == null ? null : value.getQuantityThreshold().intValue());
            condition.setValue(value.getConditionLabel() == null ? "" : value.getConditionLabel());
            satisfied.setValue(Boolean.TRUE.equals(value.getConditionSatisfied()));
        }

        private void refreshParameters() {
            LineDependencyType current = type.getValue();
            offset.setVisible(current == LineDependencyType.SEQUENTIAL || current == LineDependencyType.TEMPORAL);
            threshold.setVisible(current == LineDependencyType.QUANTITY);
            condition.setVisible(current == LineDependencyType.CONDITIONAL);
            satisfied.setVisible(current == LineDependencyType.CONDITIONAL);
            if (current == LineDependencyType.TEMPORAL) {
                offset.setMin(1);
            } else {
                offset.setMin(0);
            }
        }
    }
}
