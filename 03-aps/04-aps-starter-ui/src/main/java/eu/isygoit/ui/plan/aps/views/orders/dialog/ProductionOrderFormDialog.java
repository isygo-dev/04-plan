package eu.isygoit.ui.plan.aps.views.orders.dialog;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.ProductionOrderDto;
import eu.isygoit.dto.data.ProjectDto;
import eu.isygoit.enums.ProductionOrderStatus;
import eu.isygoit.enums.ProductionPriority;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.plan.feign.aps.ProductionOrderFeignService;
import eu.isygoit.plan.feign.aps.ProjectFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.plan.aps.views.common.ApsDialogLayout;
import eu.isygoit.ui.plan.aps.views.orders.ProductionOrderView;
import eu.isygoit.ui.plan.aps.views.common.ApsFieldHelp;
import eu.isygoit.ui.plan.aps.views.common.ServiceErrors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Create / edit a customer order. The lines proposed are those of the selected project; the priority starts at the
 * priority of the project; the status can be changed when editing (cancelling an order closes it).
 */
@Slf4j
public final class ProductionOrderFormDialog extends AbstractEditionDialog {

    private final ProductionOrderView parent;
    private final ProductionOrderFeignService service;
    private final ProductionOrderDto original;

    private final TextField code = new TextField();
    private final TextField reference = new TextField();
    private final ComboBox<ProjectDto> project = new ComboBox<>();
    private final ComboBox<ProductionLineDto> line = new ComboBox<>();
    private final IntegerField quantity = new IntegerField();
    private final DatePicker dueDate = new DatePicker();
    private final ComboBox<ProductionPriority> priority = new ComboBox<>();
    private final Checkbox splitAllowed = new Checkbox();
    private final IntegerField minLotSize = new IntegerField();
    private final ComboBox<ProductionOrderStatus> status = new ComboBox<>();

    private List<ProductionLineDto> allLines = List.of();
    private boolean referencesLoaded;

    public ProductionOrderFormDialog(ProductionOrderView parent, ProductionOrderFeignService service,
                              ProjectFeignService projectService, ProductionLineFeignService lineService,
                              ProductionOrderDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "aps.order.dialog.create" : "aps.order.dialog.update"), onSuccess);
        this.parent = parent;
        this.service = service;
        this.original = original;
        setOkButtonText(I18n.t("aps.order.dialog.save"));
        ApsDialogLayout.size(this, ApsDialogLayout.WIDTH_M);
        addContent(buildForm());
        loadReferences(projectService, lineService);
        fillForm();
    }

    private FormLayout buildForm() {
        code.setLabel(I18n.t("aps.order.field.code"));
        code.setReadOnly(true);
        reference.setLabel(I18n.t("aps.order.field.reference"));
        reference.setRequiredIndicatorVisible(true);
        reference.setMaxLength(50);
        project.setLabel(I18n.t("aps.order.field.project"));
        project.setItemLabelGenerator(value -> value.getName());
        project.setRequiredIndicatorVisible(true);
        project.addValueChangeListener(event -> onProjectChanged());
        line.setLabel(I18n.t("aps.order.field.line"));
        line.setItemLabelGenerator(value -> value.getName());
        line.setRequiredIndicatorVisible(true);
        quantity.setLabel(I18n.t("aps.order.field.quantity"));
        quantity.setMin(1);
        quantity.setStepButtonsVisible(true);
        quantity.setRequiredIndicatorVisible(true);
        dueDate.setLabel(I18n.t("aps.order.field.dueDate"));
        dueDate.setRequiredIndicatorVisible(true);
        priority.setLabel(I18n.t("aps.order.field.priority"));
        priority.setItems(ProductionPriority.values());
        priority.setItemLabelGenerator(value -> I18n.t("aps.priority." + value.name()));
        splitAllowed.setLabel(I18n.t("aps.order.field.splitAllowed"));
        splitAllowed.addValueChangeListener(event -> minLotSize.setVisible(Boolean.TRUE.equals(event.getValue())));
        minLotSize.setLabel(I18n.t("aps.order.field.minLotSize"));
        minLotSize.setMin(1);
        status.setLabel(I18n.t("aps.order.field.status"));
        status.setItems(ProductionOrderStatus.values());
        status.setItemLabelGenerator(value -> I18n.t("aps.order.status." + value.name()));
        status.setVisible(original != null);

        FormLayout form = ApsDialogLayout.responsiveForm();
        form.add(reference, code, project, line, quantity, dueDate,
                ApsFieldHelp.of(priority, I18n.t("aps.order.help.priority")),
                ApsFieldHelp.of(splitAllowed, I18n.t("aps.order.help.splitAllowed")),
                ApsFieldHelp.of(minLotSize, I18n.t("aps.order.help.minLotSize")),
                ApsFieldHelp.of(status, I18n.t("aps.order.help.status")));
        return form;
    }

    private void loadReferences(ProjectFeignService projectService, ProductionLineFeignService lineService) {
        try {
            List<ProjectDto> projects = content(projectService.findAllList(), "projects").stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList();
            allLines = content(lineService.findAllList(), "lines").stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList();
            List<ProjectDto> projectItems = new ArrayList<>(projects);
            if (original != null && original.getProject() != null && projectItems.stream()
                    .noneMatch(value -> Objects.equals(value.getId(), original.getProject().getId()))) {
                projectItems.add(original.getProject());
            }
            project.setItems(projectItems);
            referencesLoaded = true;
        } catch (Exception exception) {
            log.error("Failed to load the references of the order form", exception);
            append(I18n.t("aps.references.error",
                    ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails"))));
        }
    }

    private static <T> List<T> content(ResponseEntity<List<T>> response, String what) {
        if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            throw new IllegalStateException("No " + what + " response");
        }
        return response.getBody();
    }

    /**
     * Only the lines of the selected project can be ordered; the priority starts at the priority of the project.
     */
    private void onProjectChanged() {
        ProjectDto selected = project.getValue();
        ProductionLineDto current = line.getValue();
        List<ProductionLineDto> projectLines = allLines.stream()
                .filter(value -> selected != null && value.getProject() != null
                        && Objects.equals(value.getProject().getId(), selected.getId())).toList();
        line.setItems(projectLines);
        if (current != null) {
            projectLines.stream().filter(value -> Objects.equals(value.getId(), current.getId())).findFirst()
                    .ifPresent(line::setValue);
        }
        if (selected != null && priority.getValue() == null) {
            priority.setValue(selected.getPriority());
        }
    }

    private void fillForm() {
        if (original == null) {
            splitAllowed.setValue(true);
            status.setValue(ProductionOrderStatus.PLANNED);
            return;
        }
        code.setValue(original.getCode() == null ? "" : original.getCode());
        reference.setValue(original.getReference() == null ? "" : original.getReference());
        if (referencesLoaded && original.getProject() != null) {
            project.getListDataView().getItems()
                    .filter(value -> Objects.equals(value.getId(), original.getProject().getId()))
                    .findFirst().ifPresent(project::setValue);
            if (original.getLine() != null) {
                line.getListDataView().getItems()
                        .filter(value -> Objects.equals(value.getId(), original.getLine().getId()))
                        .findFirst().ifPresent(line::setValue);
            }
        }
        quantity.setValue(original.getQuantity() == null ? null : original.getQuantity().intValue());
        dueDate.setValue(original.getDueDate());
        priority.setValue(original.getPriority());
        splitAllowed.setValue(!Boolean.FALSE.equals(original.getSplitAllowed()));
        minLotSize.setValue(original.getMinLotSize() == null ? null : original.getMinLotSize().intValue());
        status.setValue(original.getStatus());
    }

    private ProductionOrderDto toDto() {
        ProductionOrderDto dto = new ProductionOrderDto();
        if (original != null) {
            dto.setId(original.getId());
            dto.setCode(original.getCode());
        }
        dto.setReference(reference.getValue().trim());
        dto.setProject(project.getValue());
        dto.setLine(line.getValue());
        dto.setQuantity(quantity.getValue() == null ? null : quantity.getValue().longValue());
        dto.setDueDate(dueDate.getValue());
        dto.setPriority(priority.getValue());
        dto.setSplitAllowed(splitAllowed.getValue());
        dto.setMinLotSize(Boolean.TRUE.equals(splitAllowed.getValue()) && minLotSize.getValue() != null
                ? minLotSize.getValue().longValue() : null);
        dto.setStatus(status.getValue() == null ? ProductionOrderStatus.PLANNED : status.getValue());
        dto.setActive(dto.getStatus() != ProductionOrderStatus.CANCELLED);
        return dto;
    }

    @Override
    protected boolean onOk() {
        if (!referencesLoaded || reference.getValue() == null || reference.getValue().isBlank()
                || project.getValue() == null || line.getValue() == null || quantity.getValue() == null
                || quantity.getValue() < 1 || dueDate.getValue() == null) {
            append(I18n.t("aps.order.error.required"));
            return false;
        }
        if (Boolean.TRUE.equals(splitAllowed.getValue()) && minLotSize.getValue() != null
                && (minLotSize.getValue() < 1 || minLotSize.getValue() > quantity.getValue())) {
            append(I18n.t("aps.order.error.minLot"));
            return false;
        }
        parent.showLoading(true);
        try {
            ProductionOrderDto dto = toDto();
            ResponseEntity<ProductionOrderDto> response = original == null
                    ? service.create(dto) : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("aps.order.dialog.save.error",
                        response == null ? I18n.t("aps.error.noResponse") : response.getStatusCode()));
                return false;
            }
            append(I18n.t("aps.order.dialog.save.success"));
            return true;
        } catch (Exception exception) {
            log.error("Failed to save the production order", exception);
            append(I18n.t("aps.order.dialog.save.error",
                    ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails"))));
            return false;
        } finally {
            parent.showLoading(false);
        }
    }
}
