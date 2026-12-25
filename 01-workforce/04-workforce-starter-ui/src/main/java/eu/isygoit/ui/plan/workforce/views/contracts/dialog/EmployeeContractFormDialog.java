package eu.isygoit.ui.plan.workforce.views.contracts.dialog;

import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.EmployeeContractDto;
import eu.isygoit.dto.data.EmployeeMinDto;
import eu.isygoit.dto.data.RuleSetDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.EmployeeContractFeignService;
import eu.isygoit.plan.feign.workforce.EmployeeFeignService;
import eu.isygoit.plan.feign.workforce.RuleSetFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import eu.isygoit.ui.plan.workforce.views.contracts.EmployeeContractView;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Slf4j
public final class EmployeeContractFormDialog extends AbstractEditionDialog {

    private final EmployeeContractView parent;
    private final EmployeeContractFeignService service;
    private final EmployeeContractDto original;
    private final ComboBox<EmployeeMinDto> employee = new ComboBox<>();
    private final ComboBox<RuleSetDto> ruleSet = new ComboBox<>();
    private final TextField contractType = new TextField();
    private final NumberField fte = new NumberField();
    private final NumberField minimumHours = new NumberField();
    private final NumberField maximumHours = new NumberField();
    private final NumberField hourlyRate = new NumberField();
    private final DatePicker startDate = new DatePicker();
    private final DatePicker endDate = new DatePicker();
    private final Checkbox active = new Checkbox();
    private boolean referencesLoaded;

    public EmployeeContractFormDialog(EmployeeContractView parent, EmployeeContractFeignService service,
                               EmployeeFeignService employeeService, RuleSetFeignService ruleSetService,
                               EmployeeContractDto original, Runnable onSuccess) {
        super(I18n.t(original == null ? "contract.dialog.create.title" : "contract.dialog.update.title"),
                onSuccess);
        this.parent = parent;
        this.service = service;
        this.original = original;
        setOkButtonText(I18n.t("contract.dialog.save.button"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_M);
        addContent(buildForm());
        loadReferences(employeeService, ruleSetService);
        fillForm();
    }

    private FormLayout buildForm() {
        employee.setLabel(I18n.t("contract.field.employee"));
        employee.setTooltipText(I18n.t("workforce.dialog.tooltip.employee"));
        employee.setRequired(true);
        employee.setItemLabelGenerator(value -> value.getCode() + " — " + value.getFullName());
        ruleSet.setLabel(I18n.t("contract.field.ruleSet"));
        ruleSet.setTooltipText(I18n.t("workforce.dialog.tooltip.ruleSet"));
        ruleSet.setRequired(true);
        ruleSet.setItemLabelGenerator(value -> value.getName() + " v" + value.getVersion());
        contractType.setLabel(I18n.t("contract.field.type"));
        contractType.setTooltipText(I18n.t("contract.dialog.tooltip.type"));
        contractType.setRequired(true);
        fte.setLabel(I18n.t("contract.field.fte"));
        fte.setTooltipText(I18n.t("contract.dialog.tooltip.fte"));
        fte.setMin(0.001);
        fte.setMax(1.0);
        fte.setStep(0.001);
        fte.setRequiredIndicatorVisible(true);
        minimumHours.setLabel(I18n.t("contract.field.minimumHours"));
        minimumHours.setTooltipText(I18n.t("contract.dialog.tooltip.minimumHours"));
        configureHours(minimumHours);
        maximumHours.setLabel(I18n.t("contract.field.maximumHours"));
        maximumHours.setTooltipText(I18n.t("contract.dialog.tooltip.maximumHours"));
        configureHours(maximumHours);
        hourlyRate.setLabel(I18n.t("contract.field.hourlyRate"));
        hourlyRate.setTooltipText(I18n.t("contract.dialog.tooltip.hourlyRate"));
        hourlyRate.setMin(0.0);
        hourlyRate.setStep(0.01);
        startDate.setLabel(I18n.t("contract.field.startDate"));
        startDate.setTooltipText(I18n.t("workforce.dialog.tooltip.startDate"));
        startDate.setRequired(true);
        endDate.setLabel(I18n.t("contract.field.endDate"));
        endDate.setTooltipText(I18n.t("workforce.dialog.tooltip.endDate"));
        active.setLabel(I18n.t("contract.field.active"));
        active.setTooltipText(I18n.t("workforce.dialog.tooltip.active"));

        FormLayout form = WorkforceDialogLayout.responsiveForm();
        form.add(employee, ruleSet, contractType, fte, minimumHours, maximumHours,
                hourlyRate, startDate, endDate, active);
        return form;
    }

    private void configureHours(NumberField field) {
        field.setMin(0.0);
        field.setMax(168.0);
        field.setStep(0.25);
    }

    private void loadReferences(EmployeeFeignService employeeService, RuleSetFeignService ruleSetService) {
        try {
            List<EmployeeMinDto> availableEmployees = requireContent(employeeService.findAll(0, 1000), "employees");
            List<RuleSetDto> availableRuleSets = requireContent(ruleSetService.findAll(0, 1000), "rule sets")
                    .stream().filter(value -> Boolean.TRUE.equals(value.getActive())).toList();
            employee.setItems(availableEmployees);
            ruleSet.setItems(availableRuleSets);
            referencesLoaded = true;
        } catch (Exception ex) {
            log.error("Failed to load employee contract reference data", ex);
            AppNotifications.error(I18n.t("contract.dialog.references.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
        }
    }

    private void fillForm() {
        if (original == null) {
            fte.setValue(1.0);
            active.setValue(true);
            startDate.setValue(LocalDate.now());
            return;
        }
        employee.setValue(original.getEmployee());
        ruleSet.setValue(original.getRuleSet());
        contractType.setValue(valueOrEmpty(original.getContractType()));
        fte.setValue(number(original.getFte()));
        minimumHours.setValue(number(original.getMinimumHoursPerWeek()));
        maximumHours.setValue(number(original.getMaximumHoursPerWeek()));
        hourlyRate.setValue(number(original.getHourlyRate()));
        startDate.setValue(original.getStartDate());
        endDate.setValue(original.getEndDate());
        active.setValue(Boolean.TRUE.equals(original.getActive()));
    }

    @Override
    protected boolean onOk() {
        if (!referencesLoaded) {
            append(I18n.t("contract.dialog.references.error", ""));
            return false;
        }
        if (employee.getValue() == null || ruleSet.getValue() == null
                || !StringUtils.hasText(contractType.getValue()) || fte.getValue() == null
                || startDate.getValue() == null) {
            append(I18n.t("contract.error.required"));
            return false;
        }
        if (endDate.getValue() != null && endDate.getValue().isBefore(startDate.getValue())) {
            append(I18n.t("contract.error.period"));
            return false;
        }
        if (fte.getValue() < 0.001 || fte.getValue() > 1.0) {
            append(I18n.t("contract.error.fte"));
            return false;
        }
        if ((minimumHours.getValue() != null && minimumHours.getValue() < 0)
                || (maximumHours.getValue() != null && maximumHours.getValue() < 0)
                || (minimumHours.getValue() != null && maximumHours.getValue() != null
                && minimumHours.getValue() > maximumHours.getValue())
                || (hourlyRate.getValue() != null && hourlyRate.getValue() < 0)) {
            append(I18n.t("contract.error.hours"));
            return false;
        }

        EmployeeContractDto dto = original == null ? new EmployeeContractDto() : original;
        dto.setEmployee(employee.getValue());
        dto.setRuleSet(ruleSet.getValue());
        dto.setContractType(contractType.getValue().trim());
        dto.setFte(BigDecimal.valueOf(fte.getValue()));
        dto.setMinimumHoursPerWeek(decimal(minimumHours.getValue()));
        dto.setMaximumHoursPerWeek(decimal(maximumHours.getValue()));
        dto.setHourlyRate(decimal(hourlyRate.getValue()));
        dto.setStartDate(startDate.getValue());
        dto.setEndDate(endDate.getValue());
        dto.setActive(active.getValue());
        parent.showLoading(true);
        try {
            ResponseEntity<EmployeeContractDto> response = original == null
                    ? service.create(dto) : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("contract.dialog.save.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                return false;
            }
            append(I18n.t(original == null ? "contract.dialog.create.success" : "contract.dialog.update.success"));
            return true;
        } catch (Exception ex) {
            log.error("Failed to save employee contract", ex);
            AppNotifications.error(I18n.t("contract.dialog.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            append(I18n.t("contract.dialog.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            return false;
        } finally {
            parent.showLoading(false);
        }
    }

    private static BigDecimal decimal(Double value) {
        return value == null ? null : BigDecimal.valueOf(value);
    }

    private static double number(BigDecimal value) {
        return value == null ? 0.0 : value.doubleValue();
    }

    private static <T> List<T> requireContent(ResponseEntity<PaginatedResponseDto<T>> response, String label) {
        if (response == null || !response.getStatusCode().is2xxSuccessful()
                || response.getBody() == null || response.getBody().getContent() == null) {
            throw new IllegalStateException("No " + label + " response");
        }
        return response.getBody().getContent();
    }

    private static String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }
}
