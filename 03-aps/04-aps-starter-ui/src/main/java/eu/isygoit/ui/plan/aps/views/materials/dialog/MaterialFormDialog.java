package eu.isygoit.ui.plan.aps.views.materials.dialog;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.data.*;
import eu.isygoit.enums.MaterialKind;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.MaterialDeliveryFeignService;
import eu.isygoit.plan.feign.aps.MaterialFeignService;
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.plan.feign.workforce.ShiftTemplateFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.plan.aps.views.common.ApsDialogLayout;
import eu.isygoit.ui.plan.aps.views.common.ApsFieldHelp;
import eu.isygoit.ui.plan.aps.views.common.ApsGridColumns;
import eu.isygoit.ui.plan.aps.views.common.ServiceErrors;
import eu.isygoit.ui.plan.aps.views.materials.MaterialView;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Slf4j
public final class MaterialFormDialog extends AbstractEditionDialog {

    private final MaterialFeignService service;
    private final MaterialDeliveryFeignService deliveryService;
    private final ProductionLineFeignService lineService;
    private final ShiftTemplateFeignService shiftService;
    private final MaterialDto original;
    private final ComboBox<SiteDto> site = new ComboBox<>();
    private final TextField code = new TextField();
    private final TextField name = new TextField();
    private final ComboBox<MaterialKind> kind = new ComboBox<>();
    private final TextField unit = new TextField();
    private final BigDecimalField unitPrice = new BigDecimalField();
    private final BigDecimalField initialStock = new BigDecimalField();
    private final BigDecimalField minStock = new BigDecimalField();
    private final BigDecimalField maxStock = new BigDecimalField();
    private final IntegerField lossPercent = new IntegerField();
    private final Checkbox active = new Checkbox();
    private final Grid<MaterialDeliveryDto> deliveryGrid = new Grid<>(MaterialDeliveryDto.class, false);
    private final Div tabContent = new Div();
    private List<MaterialDeliveryDto> deliveryItems = List.of();
    private boolean referencesLoaded;

    public MaterialFormDialog(MaterialView parent, MaterialFeignService service,
                              MaterialDeliveryFeignService deliveryService, SiteFeignService siteService,
                              ProductionLineFeignService lineService, ShiftTemplateFeignService shiftService,
                              MaterialDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "aps.material.dialog.create" : "aps.material.dialog.update"), onSuccess);
        this.service = service;
        this.deliveryService = deliveryService;
        this.lineService = lineService;
        this.shiftService = shiftService;
        this.original = original;
        setOkButtonText(I18n.t("aps.material.dialog.save"));
        ApsDialogLayout.size(this, ApsDialogLayout.WIDTH_L);
        addContent(buildTabs());
        loadSites(siteService);
        fillForm();
    }

    private Component buildTabs() {
        Tab general = new Tab(I18n.t("aps.material.tab.general"));
        Tab deliveries = new Tab(I18n.t("aps.material.tab.deliveries"));
        Tab usage = new Tab(I18n.t("aps.material.tab.usage"));
        Tabs tabs = new Tabs(general, deliveries, usage);
        tabContent.setWidthFull();
        tabContent.add(buildGeneralForm());
        tabs.addSelectedChangeListener(event -> {
            tabContent.removeAll();
            if (event.getSelectedTab() == general) {
                tabContent.add(buildGeneralForm());
            } else if (event.getSelectedTab() == deliveries) {
                tabContent.add(buildDeliveries());
            } else {
                tabContent.add(buildUsage());
            }
        });
        Div layout = new Div(tabs, tabContent);
        layout.setWidthFull();
        return layout;
    }

    private FormLayout buildGeneralForm() {
        site.setLabel(I18n.t("aps.material.field.site"));
        site.setItemLabelGenerator(value -> value.getCode() + " — " + value.getName());
        site.setRequiredIndicatorVisible(true);
        code.setLabel(I18n.t("aps.material.field.code"));
        code.setReadOnly(true);
        name.setLabel(I18n.t("aps.material.field.name"));
        name.setMaxLength(100);
        name.setRequiredIndicatorVisible(true);
        kind.setLabel(I18n.t("aps.material.field.kind"));
        kind.setItems(MaterialKind.values());
        kind.setItemLabelGenerator(value -> I18n.t("aps.material.kind." + value.name()));
        kind.setRequiredIndicatorVisible(true);
        unit.setLabel(I18n.t("aps.material.field.unit"));
        unit.setMaxLength(30);
        unit.setRequiredIndicatorVisible(true);
        configureQuantity(unitPrice, "aps.material.field.unitPrice");
        configureQuantity(initialStock, "aps.material.field.initialStock");
        configureQuantity(minStock, "aps.material.field.minStock");
        configureQuantity(maxStock, "aps.material.field.maxStock");
        lossPercent.setLabel(I18n.t("aps.material.field.lossPercent"));
        lossPercent.setMin(0);
        lossPercent.setMax(100);
        lossPercent.setStepButtonsVisible(true);
        active.setLabel(I18n.t("aps.material.field.active"));
        FormLayout form = ApsDialogLayout.responsiveForm();
        form.add(site, code, name, ApsFieldHelp.of(kind, I18n.t("aps.material.help.kind")), unit,
                ApsFieldHelp.of(unitPrice, I18n.t("aps.material.help.unitPrice")),
                ApsFieldHelp.of(initialStock, I18n.t("aps.material.help.initialStock")),
                ApsFieldHelp.of(minStock, I18n.t("aps.material.help.minStock")),
                ApsFieldHelp.of(maxStock, I18n.t("aps.material.help.maxStock")),
                ApsFieldHelp.of(lossPercent, I18n.t("aps.material.help.lossPercent")), active);
        return form;
    }

    private void configureQuantity(BigDecimalField field, String labelKey) {
        field.setLabel(I18n.t(labelKey));
    }

    private Component buildDeliveries() {
        configureDeliveryGrid();
        refreshDeliveries();
        Button add = new Button(I18n.t("aps.material.delivery.add"), VaadinIcon.PLUS.create());
        add.setEnabled(original != null && original.getId() != null);
        add.addClickListener(event -> openDeliveryDialog(null));
        Span note = new Span(I18n.t("aps.material.delivery.saveFirst"));
        note.setVisible(original == null);
        HorizontalLayout actions = new HorizontalLayout(add, note);
        actions.setAlignItems(com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment.CENTER);
        Div content = new Div(actions, deliveryGrid);
        content.setWidthFull();
        return content;
    }

    private void configureDeliveryGrid() {
        if (deliveryGrid.getColumns().isEmpty()) {
            ApsGridColumns.textColumn(deliveryGrid, I18n.t("aps.material.delivery.reference"),
                    MaterialDeliveryDto::getReference);
            ApsGridColumns.textColumn(deliveryGrid, I18n.t("aps.material.delivery.date"),
                    value -> value.getDeliveryDate() == null ? "" : value.getDeliveryDate().toString());
            ApsGridColumns.textColumn(deliveryGrid, I18n.t("aps.material.delivery.shift"),
                    MaterialDeliveryDto::getShiftName);
            ApsGridColumns.textColumn(deliveryGrid, I18n.t("aps.material.delivery.quantity"),
                    value -> value.getQuantity() + " " + original.getUnit());
            ApsGridColumns.textColumn(deliveryGrid, I18n.t("aps.material.delivery.status"),
                    value -> value.getStatus() == null ? ""
                            : I18n.t("aps.material.delivery.status." + value.getStatus().name()));
            deliveryGrid.addComponentColumn(this::deliveryActions)
                    .setHeader(I18n.t("aps.material.delivery.actions")).setAutoWidth(true);
        }
        deliveryGrid.setWidthFull();
    }

    private Component deliveryActions(MaterialDeliveryDto delivery) {
        Button edit = new Button(VaadinIcon.EDIT.create());
        edit.setTooltipText(I18n.t("aps.material.delivery.edit"));
        edit.setAriaLabel(I18n.t("aps.material.delivery.edit"));
        edit.addClickListener(event -> openDeliveryDialog(delivery));
        Button delete = new Button(VaadinIcon.TRASH.create());
        delete.setTooltipText(I18n.t("aps.material.delivery.delete"));
        delete.setAriaLabel(I18n.t("aps.material.delivery.delete"));
        delete.addClickListener(event -> deleteDelivery(delivery));
        return new HorizontalLayout(edit, delete);
    }

    private void refreshDeliveries() {
        if (original == null || original.getId() == null) {
            deliveryGrid.setItems(List.of());
            return;
        }
        try {
            ResponseEntity<List<MaterialDeliveryDto>> response = deliveryService.findAllList();
            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("No delivery response");
            }
            deliveryItems = response.getBody().stream()
                    .filter(value -> Objects.equals(value.getMaterialId(), original.getId())).toList();
            deliveryGrid.setItems(deliveryItems);
        } catch (Exception exception) {
            log.error("Failed to load material deliveries", exception);
            append(I18n.t("aps.material.delivery.load.error",
                    ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails"))));
        }
    }

    private Component buildUsage() {
        Div usage = new Div();
        usage.setWidthFull();
        if (lineService == null || original == null || original.getId() == null) {
            usage.add(new Span(I18n.t("aps.material.usage.none")));
            return usage;
        }
        try {
            ResponseEntity<List<ProductionLineDto>> response = lineService.findAllList();
            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("No production-line response");
            }
            List<Span> rows = new ArrayList<>();
            for (ProductionLineDto line : response.getBody()) {
                List<LineMaterialFlowDto> flows = line.getMaterialFlows() == null ? List.of()
                        : line.getMaterialFlows().stream()
                        .filter(value -> Objects.equals(value.getMaterialId(), original.getId())).toList();
                for (LineMaterialFlowDto flow : flows) {
                    rows.add(new Span(I18n.t("aps.material.usage.row", line.getName(),
                            I18n.t("aps.material.direction." + flow.getDirection().name()),
                            flow.getQuantityPerRun(), original.getUnit())));
                }
            }
            if (rows.isEmpty()) {
                usage.add(new Span(I18n.t("aps.material.usage.none")));
            } else {
                rows.forEach(usage::add);
            }
        } catch (Exception exception) {
            log.error("Failed to load material usage", exception);
            usage.add(new Span(I18n.t("aps.material.usage.error",
                    ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails")))));
        }
        return usage;
    }

    private void openDeliveryDialog(MaterialDeliveryDto delivery) {
        new MaterialDeliveryFormDialog(deliveryService, shiftService, original, delivery, this::refreshDeliveries)
                .open();
    }

    private void deleteDelivery(MaterialDeliveryDto delivery) {
        try {
            ResponseEntity<?> response = deliveryService.delete(delivery.getId());
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                throw new IllegalStateException("Delivery deletion was not successful");
            }
            refreshDeliveries();
            showSuccess(I18n.t("aps.material.delivery.delete.success"));
        } catch (Exception exception) {
            log.error("Failed to delete a material delivery", exception);
            append(I18n.t("aps.material.delivery.delete.error",
                    ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails"))));
        }
    }

    private void loadSites(SiteFeignService siteService) {
        try {
            ResponseEntity<List<SiteDto>> response = siteService.findAllList();
            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("No site response");
            }
            List<SiteDto> available = new ArrayList<>(response.getBody().stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList());
            if (original != null && available.stream().noneMatch(value -> Objects.equals(value.getId(),
                    original.getSiteId()))) {
                SiteDto inactiveSite = SiteDto.builder()
                        .id(original.getSiteId())
                        .code(original.getSiteCode())
                        .name(original.getSiteName())
                        .active(Boolean.FALSE)
                        .build();
                available.add(inactiveSite);
            }
            site.setItems(available);
            referencesLoaded = true;
        } catch (Exception exception) {
            log.error("Failed to load Workforce sites for materials", exception);
            append(I18n.t("aps.references.error",
                    ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails"))));
        }
    }

    private void fillForm() {
        if (original == null) {
            active.setValue(true);
            kind.setValue(MaterialKind.RAW);
            initialStock.setValue(BigDecimal.ZERO);
            unitPrice.setValue(null);
            lossPercent.setValue(0);
            return;
        }
        if (referencesLoaded) {
            site.getListDataView().getItems()
                    .filter(value -> Objects.equals(value.getId(), original.getSiteId()))
                    .findFirst().ifPresent(site::setValue);
        }
        code.setValue(original.getCode() == null ? "" : original.getCode());
        name.setValue(original.getName() == null ? "" : original.getName());
        kind.setValue(original.getKind());
        unit.setValue(original.getUnit() == null ? "" : original.getUnit());
        unitPrice.setValue(original.getUnitPrice());
        initialStock.setValue(original.getInitialStock());
        minStock.setValue(original.getMinStock());
        maxStock.setValue(original.getMaxStock());
        lossPercent.setValue(original.getLossPercent());
        active.setValue(Boolean.TRUE.equals(original.getActive()));
    }

    private MaterialDto toDto() {
        MaterialDto dto = new MaterialDto();
        if (original != null) {
            dto.setId(original.getId());
            dto.setCode(original.getCode());
        }
        dto.setSiteId(site.getValue().getId());
        dto.setSiteCode(site.getValue().getCode());
        dto.setSiteName(site.getValue().getName());
        dto.setName(name.getValue().trim());
        dto.setKind(kind.getValue());
        dto.setUnit(unit.getValue().trim());
        dto.setUnitPrice(unitPrice.getValue());
        dto.setInitialStock(initialStock.getValue());
        dto.setMinStock(minStock.getValue());
        dto.setMaxStock(maxStock.getValue());
        dto.setLossPercent(lossPercent.getValue());
        dto.setActive(active.getValue());
        return dto;
    }

    @Override
    protected boolean onOk() {
        if (!referencesLoaded || site.getValue() == null || name.getValue() == null || name.getValue().isBlank()
                || kind.getValue() == null || unit.getValue() == null || unit.getValue().isBlank()
                || initialStock.getValue() == null || lossPercent.getValue() == null) {
            append(I18n.t("aps.material.error.required"));
            return false;
        }
        if (minStock.getValue() != null && maxStock.getValue() != null
                && minStock.getValue().compareTo(maxStock.getValue()) > 0) {
            append(I18n.t("aps.material.error.stock.range"));
            return false;
        }
        if (unitPrice.getValue() != null && unitPrice.getValue().signum() < 0) {
            append(I18n.t("aps.material.error.unitPrice"));
            return false;
        }
        if (initialStock.getValue().signum() < 0
                || minStock.getValue() != null && minStock.getValue().signum() < 0
                || maxStock.getValue() != null && maxStock.getValue().signum() < 0) {
            append(I18n.t("aps.material.error.stock.negative"));
            return false;
        }
        if (minStock.getValue() != null && minStock.getValue().compareTo(initialStock.getValue()) > 0
                || maxStock.getValue() != null && maxStock.getValue().compareTo(initialStock.getValue()) < 0) {
            append(I18n.t("aps.material.error.initial.range"));
            return false;
        }
        try {
            MaterialDto dto = toDto();
            ResponseEntity<MaterialDto> response = original == null
                    ? service.create(dto) : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("aps.material.dialog.save.error",
                        response == null ? I18n.t("aps.error.noResponse") : response.getStatusCode()));
                return false;
            }
            append(I18n.t("aps.material.dialog.save.success"));
            return true;
        } catch (Exception exception) {
            log.error("Failed to save material", exception);
            append(I18n.t("aps.material.dialog.save.error",
                    ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails"))));
            return false;
        }
    }
}
