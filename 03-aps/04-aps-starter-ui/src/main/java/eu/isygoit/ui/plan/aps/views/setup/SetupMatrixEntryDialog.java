package eu.isygoit.ui.plan.aps.views.setup;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.SetupMatrixEntryDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.plan.feign.aps.SetupMatrixEntryFeignService;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.aps.views.common.ServiceErrors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Objects;

@Slf4j
final class SetupMatrixEntryDialog extends Dialog {

    private final SetupMatrixEntryFeignService service;
    private final Long siteId;
    private final SetupMatrixEntryDto original;
    private final Runnable onSuccess;
    private final ComboBox<String> fromClass = new ComboBox<>();
    private final ComboBox<String> toClass = new ComboBox<>();
    private final IntegerField setupMinutes = new IntegerField();

    SetupMatrixEntryDialog(SetupMatrixEntryFeignService service, ProductionLineFeignService lines, Long siteId,
                           SetupMatrixEntryDto original, Runnable onSuccess) {
        this.service = Objects.requireNonNull(service);
        this.siteId = Objects.requireNonNull(siteId);
        this.original = original;
        this.onSuccess = Objects.requireNonNull(onSuccess);
        setHeaderTitle(I18n.t(original == null
                ? "aps.setupMatrix.dialog.create" : "aps.setupMatrix.dialog.update"));
        setWidth("min(36rem, 95vw)");

        fromClass.setLabel(I18n.t("aps.setupMatrix.field.from"));
        toClass.setLabel(I18n.t("aps.setupMatrix.field.to"));
        fromClass.setAllowCustomValue(false);
        toClass.setAllowCustomValue(false);
        setupMinutes.setLabel(I18n.t("aps.setupMatrix.field.minutes"));
        setupMinutes.setMin(0);
        setupMinutes.setStepButtonsVisible(true);

        FormLayout form = new FormLayout(fromClass, toClass, setupMinutes);
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("32rem", 2));
        Button cancel = new Button(I18n.t("common.action.cancel"), event -> close());
        Button save = new Button(I18n.t("aps.setupMatrix.action.save"), event -> save());
        getFooter().add(cancel, save);
        add(form);
        loadClasses(lines);
        if (original != null) {
            fromClass.setValue(original.getFromClass());
            toClass.setValue(original.getToClass());
            setupMinutes.setValue(original.getSetupMinutes());
            fromClass.setReadOnly(true);
            toClass.setReadOnly(true);
        } else {
            setupMinutes.setValue(0);
        }
    }

    private void loadClasses(ProductionLineFeignService lines) {
        try {
            ResponseEntity<PaginatedResponseDto<ProductionLineDto>> response = lines.findAll(0, 1000);
            PaginatedResponseDto<ProductionLineDto> page = response == null ? null : response.getBody();
            if (response == null || !response.getStatusCode().is2xxSuccessful()
                    || page == null || page.getContent() == null) {
                throw new IllegalStateException("APS returned no production lines.");
            }
            List<String> classes = page.getContent().stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive()))
                    .filter(value -> Objects.equals(value.getSiteId(), siteId))
                    .map(ProductionLineDto::getSetupClass)
                    .filter(value -> value != null && !value.isBlank())
                    .map(String::trim).distinct().sorted(String.CASE_INSENSITIVE_ORDER).toList();
            fromClass.setItems(classes);
            toClass.setItems(classes);
        } catch (RuntimeException exception) {
            log.error("Failed to load setup classes for site {}", siteId, exception);
            AppNotifications.error(ServiceErrors.withDetail(
                    I18n.t("aps.setupMatrix.error.loadClasses"), exception));
        }
    }

    private void save() {
        if (fromClass.getValue() == null || toClass.getValue() == null || setupMinutes.getValue() == null
                || setupMinutes.getValue() < 0) {
            AppNotifications.error(I18n.t("aps.setupMatrix.error.required"));
            return;
        }
        SetupMatrixEntryDto request = SetupMatrixEntryDto.builder()
                .id(original == null ? null : original.getId())
                .siteId(siteId)
                .fromClass(fromClass.getValue())
                .toClass(toClass.getValue())
                .setupMinutes(setupMinutes.getValue())
                .build();
        try {
            ResponseEntity<SetupMatrixEntryDto> response = original == null
                    ? service.create(request) : service.update(original.getId(), request);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                throw new IllegalStateException("APS did not save the setup matrix entry.");
            }
            close();
            onSuccess.run();
        } catch (RuntimeException exception) {
            log.error("Failed to save setup matrix entry for site {}", siteId, exception);
            AppNotifications.error(ServiceErrors.withDetail(
                    I18n.t("aps.setupMatrix.error.save"), exception));
        }
    }
}
