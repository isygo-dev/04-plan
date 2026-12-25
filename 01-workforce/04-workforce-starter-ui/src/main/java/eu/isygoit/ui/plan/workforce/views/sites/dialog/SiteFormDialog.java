package eu.isygoit.ui.plan.workforce.views.sites.dialog;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import eu.isygoit.ui.plan.workforce.views.sites.SiteView;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

@Slf4j
public final class SiteFormDialog extends AbstractEditionDialog {

    private final SiteView parentView;
    private final SiteFeignService service;
    private final SiteDto original;
    private final TextField nameField = new TextField();
    private final TextField addressField = new TextField();
    private final ComboBox<String> timezoneField = new ComboBox<>();
    private final com.vaadin.flow.component.checkbox.Checkbox activeField =
            new com.vaadin.flow.component.checkbox.Checkbox();

    public SiteFormDialog(SiteView parentView, SiteFeignService service, SiteDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "site.dialog.create.title" : "site.dialog.update.title"), onSuccess);
        this.parentView = parentView;
        this.service = service;
        this.original = original;
        setOkButtonText(I18n.t("site.dialog.save.button"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_M);
        addContent(buildForm());
        fillForm();
    }

    private FormLayout buildForm() {
        nameField.setLabel(I18n.t("site.field.name"));
        nameField.setPlaceholder(I18n.t("site.field.name.placeholder"));
        nameField.setTooltipText(I18n.t("workforce.dialog.tooltip.name"));
        nameField.setRequired(true);
        nameField.setClearButtonVisible(true);

        addressField.setLabel(I18n.t("site.field.address"));
        addressField.setPlaceholder(I18n.t("site.field.address.placeholder"));
        addressField.setTooltipText(I18n.t("site.dialog.tooltip.address"));
        addressField.setClearButtonVisible(true);

        timezoneField.setLabel(I18n.t("site.field.timezone"));
        timezoneField.setTooltipText(I18n.t("site.dialog.tooltip.timezone"));
        timezoneField.setRequired(true);
        timezoneField.setAllowCustomValue(false);
        List<String> zones = new ArrayList<>(new TreeSet<>(ZoneId.getAvailableZoneIds()));
        timezoneField.setItems(zones);
        timezoneField.setItemLabelGenerator(zone -> zone);

        activeField.setLabel(I18n.t("site.field.active"));
        activeField.setTooltipText(I18n.t("workforce.dialog.tooltip.active"));

        FormLayout form = WorkforceDialogLayout.responsiveForm();
        form.add(nameField, addressField);
        form.add(timezoneField, activeField);
        return form;
    }

    private void fillForm() {
        if (original == null) {
            activeField.setValue(true);
            timezoneField.setValue(ZoneId.systemDefault().getId());
            return;
        }
        nameField.setValue(nvl(original.getName()));
        addressField.setValue(nvl(original.getAddress()));
        timezoneField.setValue(original.getTimezone());
        activeField.setValue(Boolean.TRUE.equals(original.getActive()));
    }

    @Override
    protected boolean onOk() {
        String name = nameField.getValue() == null ? "" : nameField.getValue().trim();
        String timezone = timezoneField.getValue();
        if (!StringUtils.hasText(name) || !StringUtils.hasText(timezone)) {
            append(I18n.t("site.error.required"));
            return false;
        }
        try {
            ZoneId.of(timezone);
        } catch (DateTimeException ex) {
            append(I18n.t("site.error.timezone.invalid"));
            return false;
        }

        SiteDto dto = original == null ? new SiteDto() : original;
        dto.setName(name);
        dto.setTimezone(timezone);
        dto.setAddress(blankToNull(addressField.getValue()));
        dto.setActive(activeField.getValue());
        parentView.showLoading(true);
        try {
            ResponseEntity<SiteDto> response = original == null
                    ? service.create(dto)
                    : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                String reason = eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response);
                append(I18n.t("site.dialog.save.error", reason));
                return false;
            }
            append(I18n.t(original == null
                    ? "site.dialog.create.success" : "site.dialog.update.success"));
            return true;
        } catch (Exception ex) {
            log.error("Failed to save site", ex);
            append(I18n.t("site.dialog.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            return false;
        } finally {
            parentView.showLoading(false);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String nvl(String value) {
        return value == null ? "" : value;
    }
}
