package eu.isygoit.ui.plan.workforce.views.contracts;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.EmployeeContractDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.EmployeeContractFeignService;
import eu.isygoit.plan.feign.workforce.EmployeeFeignService;
import eu.isygoit.plan.feign.workforce.RuleSetFeignService;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import eu.isygoit.ui.plan.workforce.views.common.dialog.WorkforceEntityDetailsDialog;
import eu.isygoit.ui.plan.workforce.views.contracts.dialog.EmployeeContractFormDialog;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

import java.util.Locale;
import java.util.Map;

@Slf4j
@SpringComponent
@RouteScope
@Route(value = "workforce/contracts", layout = WorkforceMainLayout.class)
@PermitAll
public class EmployeeContractView extends AbstractPaginatedView<EmployeeContractDto> {

    private final EmployeeContractFeignService service;
    private final EmployeeFeignService employees;
    private final RuleSetFeignService ruleSets;

    @Autowired
    public EmployeeContractView(EmployeeContractFeignService service, EmployeeFeignService employees,
                                RuleSetFeignService ruleSets) {
        this.service = service;
        this.employees = employees;
        this.ruleSets = ruleSets;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<EmployeeContractDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends EmployeeContractDto> fetchFilteredPage(
            String criteria, int page, int size) {
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return WorkforceCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria);
    }

    @Override
    protected Component renderItem(EmployeeContractDto contract) {
        return new EmployeeContractCard(this, contract, this::toggleActive);
    }

    @Override
    protected boolean configureGrid(Grid<EmployeeContractDto> grid) {
        grid.addColumn(value -> value.getEmployee() == null ? "" : value.getEmployee().getFullName())
                .setHeader(I18n.t("contract.field.employee")).setAutoWidth(true).setFlexGrow(1).setSortable(true);
        grid.addColumn(EmployeeContractDto::getContractType)
                .setHeader(I18n.t("contract.field.type")).setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(value -> value.getStartDate() + " – "
                        + (value.getEndDate() == null ? "—" : value.getEndDate()))
                .setHeader(I18n.t("contract.field.period")).setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(EmployeeContractDto::getFte)
                .setHeader(I18n.t("contract.field.fte")).setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(value -> value.getRuleSet() == null ? "" : value.getRuleSet().getName())
                .setHeader(I18n.t("contract.field.ruleSet")).setAutoWidth(true).setFlexGrow(1);
        WorkforceGridColumns.activeColumn(grid, I18n.t("contract.field.active"), EmployeeContractDto::getActive);
        grid.addComponentColumn(contract -> new HorizontalLayout(
                action(VaadinIcon.EYE, "common.action.view", () -> openDetailsDialog(contract)),
                action(VaadinIcon.EDIT, "contract.card.edit", () -> openUpdateDialog(contract)),
                action(Boolean.TRUE.equals(contract.getActive()) ? VaadinIcon.POWER_OFF : VaadinIcon.CHECK,
                        Boolean.TRUE.equals(contract.getActive())
                                ? "contract.card.deactivate" : "contract.card.activate",
                        () -> toggleActive(contract))))
                .setHeader("").setAutoWidth(true).setFlexGrow(0);
        return true;
    }

    private Button action(VaadinIcon icon, String labelKey, Runnable handler) {
        String label = I18n.t(labelKey);
        Button button = new Button(icon.create());
        button.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        button.addClassName("wams-action-btn");
        button.setTooltipText(label);
        button.setAriaLabel(label);
        button.addClickListener(event -> handler.run());
        return button;
    }

    private void toggleActive(EmployeeContractDto current) {
        EmployeeContractDto update = EmployeeContractDto.builder()
                .id(current.getId()).code(current.getCode()).employee(current.getEmployee())
                .ruleSet(current.getRuleSet()).contractType(current.getContractType()).fte(current.getFte())
                .minimumHoursPerWeek(current.getMinimumHoursPerWeek())
                .maximumHoursPerWeek(current.getMaximumHoursPerWeek()).hourlyRate(current.getHourlyRate())
                .startDate(current.getStartDate()).endDate(current.getEndDate())
                .active(!Boolean.TRUE.equals(current.getActive())).build();
        try {
            ResponseEntity<EmployeeContractDto> response = service.update(current.getId(), update);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                throw new IllegalStateException(
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response));
            }
            AppNotifications.success(I18n.t("contract.dialog.active.updated"));
            refresh();
        } catch (Exception ex) {
            log.error("Failed to change active state for employee contract {}", current.getId(), ex);
            AppNotifications.error(I18n.t("contract.dialog.active.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
        }
    }

    @Override
    protected boolean matchesSearch(EmployeeContractDto value, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return contains(value.getCode(), query)
                || contains(value.getContractType(), query)
                || (value.getEmployee() != null && (contains(value.getEmployee().getCode(), query)
                || contains(value.getEmployee().getFullName(), query)));
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void openCreateDialog() {
        new EmployeeContractFormDialog(this, service, employees, ruleSets, null, this::refresh).open();
    }

    public void openUpdateDialog(EmployeeContractDto contract) {
        new EmployeeContractFormDialog(this, service, employees, ruleSets, contract, this::refresh).open();
    }

    public void openDetailsDialog(EmployeeContractDto contract) {
        WorkforceEntityDetailsDialog.open(
                contract.getEmployee() == null ? null : contract.getEmployee().getFullName(), contract,
                WorkforceEntityDetailsDialog.field("contract.field.employee", VaadinIcon.USER,
                        contract.getEmployee() == null ? null : contract.getEmployee().getFullName()),
                WorkforceEntityDetailsDialog.field("contract.field.ruleSet", VaadinIcon.BOOK,
                        contract.getRuleSet() == null ? null : contract.getRuleSet().getName()),
                WorkforceEntityDetailsDialog.field("contract.field.type", VaadinIcon.FILE_TEXT,
                        contract.getContractType()),
                WorkforceEntityDetailsDialog.field("contract.field.fte", VaadinIcon.BAR_CHART,
                        contract.getFte()),
                WorkforceEntityDetailsDialog.field("contract.field.minimumHours", VaadinIcon.CLOCK,
                        contract.getMinimumHoursPerWeek()),
                WorkforceEntityDetailsDialog.field("contract.field.maximumHours", VaadinIcon.CLOCK,
                        contract.getMaximumHoursPerWeek()),
                WorkforceEntityDetailsDialog.field("contract.field.hourlyRate", VaadinIcon.BAR_CHART,
                        contract.getHourlyRate()),
                WorkforceEntityDetailsDialog.field("contract.field.startDate", VaadinIcon.CALENDAR,
                        contract.getStartDate()),
                WorkforceEntityDetailsDialog.field("contract.field.endDate", VaadinIcon.CALENDAR,
                        contract.getEndDate()),
                WorkforceEntityDetailsDialog.active("contract.field.active", VaadinIcon.CHECK,
                        contract.getActive()));
    }

    @Override
    protected String getTitleKey() {
        return "contract.view.title";
    }

    @Override
    protected String getSubtitleKey() {
        return "contract.view.subtitle";
    }

    @Override
    protected String getCreateButtonKey() {
        return "contract.view.create.button";
    }

    @Override
    protected String getSearchPlaceholderKey() {
        return "contract.view.search.placeholder";
    }

    @Override
    protected String getEmptyTitleKey() {
        return "contract.view.empty.title";
    }

    @Override
    protected String getEmptyDescriptionKey() {
        return "contract.view.empty.description";
    }

    @Override
    protected VaadinIcon getEmptyIcon() {
        return VaadinIcon.FILE_TEXT;
    }

    @Override
    protected String getLoadErrorKey() {
        return "contract.view.load.error";
    }

    @Override
    public String getPageTitle() {
        return I18n.t("contract.view.title");
    }
}
