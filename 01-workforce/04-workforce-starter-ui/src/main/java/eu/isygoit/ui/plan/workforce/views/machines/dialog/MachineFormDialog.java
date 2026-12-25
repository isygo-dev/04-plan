package eu.isygoit.ui.plan.workforce.views.machines.dialog;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.MachineDto;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.MachineFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import eu.isygoit.ui.plan.workforce.views.machines.MachineView;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceFieldHelp;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
public final class MachineFormDialog extends AbstractEditionDialog {
    private final MachineView parent;
    private final MachineFeignService service;
    private final MachineDto original;
    private final ComboBox<SiteDto> site = new ComboBox<>();
    private final TextField code = new TextField();
    private final TextField name = new TextField();
    private final TextField category = new TextField();
    private final IntegerField capacity = new IntegerField();
    private final NumberField hourlyRate = new NumberField();
    private final Checkbox active = new Checkbox();
    private boolean referencesLoaded;

    public MachineFormDialog(MachineView parent, MachineFeignService service, SiteFeignService sites,
                      MachineDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "machine.dialog.create" : "machine.dialog.update"), onSuccess);
        this.parent = parent;
        this.service = service;
        this.original = original;
        setOkButtonText(I18n.t("machine.dialog.save"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_L);
        addContent(buildTabs());
        loadSites(sites);
        fillForm();
    }

    private Component buildTabs() {
        Tab generalTab = new Tab(I18n.t("machine.dialog.tab.general"));
        Tab unavailabilityTab = new Tab(I18n.t("machine.dialog.tab.unavailability"));
        Tabs tabs = new Tabs(generalTab, unavailabilityTab);
        Div general = new Div(buildForm());
        Div unavailability = new Div(new Span(I18n.t("machine.unavailability.quick.description")));
        Button declareBreakdown = new Button(I18n.t("machine.unavailability.quick.action"),
                VaadinIcon.WARNING.create(), event -> parent.openQuickBreakdown(original));
        declareBreakdown.setEnabled(original != null && Boolean.TRUE.equals(original.getActive()));
        unavailability.add(declareBreakdown);
        unavailability.setVisible(false);
        tabs.addSelectedChangeListener(event -> {
            boolean showGeneral = event.getSelectedTab() == generalTab;
            general.setVisible(showGeneral);
            unavailability.setVisible(!showGeneral);
        });
        return new Div(tabs, general, unavailability);
    }

    private FormLayout buildForm() {
        site.setLabel(I18n.t("machine.field.site"));
        site.setItemLabelGenerator(value -> value.getCode() + " — " + value.getName());
        code.setLabel(I18n.t("machine.field.code"));
        code.setReadOnly(true);
        name.setLabel(I18n.t("machine.field.name"));
        category.setLabel(I18n.t("machine.field.category"));
        capacity.setLabel(I18n.t("machine.field.capacity"));
        capacity.setMin(1);
        capacity.setStepButtonsVisible(true);
        capacity.setValue(1);
        hourlyRate.setLabel(I18n.t("machine.field.hourlyRate"));
        hourlyRate.setMin(0);
        hourlyRate.setStep(0.01);
        active.setLabel(I18n.t("machine.field.active"));
        FormLayout form = WorkforceDialogLayout.responsiveForm();
        form.add(site, code, name, category,
                WorkforceFieldHelp.of(capacity, I18n.t("machine.help.capacity")),
                WorkforceFieldHelp.of(hourlyRate, I18n.t("machine.help.hourlyRate")), active);
        return form;
    }

    private void loadSites(SiteFeignService siteService) {
        try {
            ResponseEntity<PaginatedResponseDto<SiteDto>> response = siteService.findAll(0, 1000);
            if (response == null || !response.getStatusCode().is2xxSuccessful()
                    || response.getBody() == null || response.getBody().getContent() == null) {
                throw new IllegalStateException("No site response");
            }
            List<SiteDto> available = new java.util.ArrayList<>(response.getBody().getContent().stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList());
            if (original != null && original.getSite() != null
                    && available.stream().noneMatch(value -> java.util.Objects.equals(
                    value.getId(), original.getSite().getId()))) {
                available.add(original.getSite());
            }
            site.setItems(available);
            referencesLoaded = true;
            if (available.isEmpty()) AppNotifications.error(I18n.t("workforce.site.none.active"));
        } catch (Exception exception) {
            log.error("Failed to load machine sites", exception);
            append(I18n.t("machine.dialog.references.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
        }
    }

    private void fillForm() {
        if (original == null) {
            active.setValue(true);
            return;
        }
        site.setValue(original.getSite());
        code.setValue(original.getCode() == null ? "" : original.getCode());
        name.setValue(original.getName());
        category.setValue(original.getCategory() == null ? "" : original.getCategory());
        capacity.setValue(original.getCapacity() == null ? 1 : original.getCapacity());
        hourlyRate.setValue(original.getHourlyRate() == null ? null : original.getHourlyRate().doubleValue());
        active.setValue(Boolean.TRUE.equals(original.getActive()));
    }

    private MachineDto toDto() {
        MachineDto dto = new MachineDto();
        if (original != null) dto.setId(original.getId());
        dto.setSite(site.getValue());
        dto.setCode(original == null ? null : original.getCode());
        dto.setName(name.getValue());
        dto.setCategory(category.getValue());
        dto.setCapacity(capacity.getValue() == null ? 1 : capacity.getValue());
        dto.setHourlyRate(hourlyRate.getValue() == null ? null : BigDecimal.valueOf(hourlyRate.getValue()));
        dto.setActive(active.getValue());
        return dto;
    }

    @Override
    protected boolean onOk() {
        if (!referencesLoaded || site.getValue() == null || name.getValue() == null || name.getValue().isBlank()
                || capacity.getValue() == null || capacity.getValue() < 1) {
            append(I18n.t("machine.error.required"));
            return false;
        }
        if (hourlyRate.getValue() != null && hourlyRate.getValue() < 0) {
            append(I18n.t("machine.error.hourlyRate"));
            return false;
        }
        parent.showLoading(true);
        try {
            MachineDto dto = toDto();
            ResponseEntity<MachineDto> response = original == null
                    ? service.create(dto) : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("machine.dialog.save.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                return false;
            }
            append(I18n.t("machine.dialog.save.success"));
            return true;
        } catch (Exception exception) {
            log.error("Failed to save machine", exception);
            append(I18n.t("machine.dialog.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
            return false;
        } finally {
            parent.showLoading(false);
        }
    }
}
