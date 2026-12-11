package eu.isygoit.ui.plan.workforce.views.contracts;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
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
import eu.isygoit.ui.plan.workforce.views.common.WorkforceEntityCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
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
        return new WorkforceEntityCard<>(this, contract, EmployeeContractDto::getCode,
                value -> value.getEmployee() == null ? value.getContractType() : value.getEmployee().getFullName(),
                value -> java.util.List.of(
                        WorkforceEntityCard.detail(I18n.t("contract.card.period",
                                value.getStartDate(), value.getEndDate() == null ? "—" : value.getEndDate())),
                        WorkforceEntityCard.detail(I18n.t("contract.card.fte", value.getFte())),
                        WorkforceEntityCard.detail(value.getRuleSet() == null ? null : value.getRuleSet().getName()),
                        status(value)),
                value -> java.util.List.of(
                        action(VaadinIcon.EDIT, "contract.card.edit", () -> openUpdateDialog(value)),
                        action(Boolean.TRUE.equals(value.getActive()) ? VaadinIcon.POWER_OFF : VaadinIcon.CHECK,
                                Boolean.TRUE.equals(value.getActive())
                                        ? "contract.card.deactivate" : "contract.card.activate",
                                () -> toggleActive(value))));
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
                action(VaadinIcon.EDIT, "contract.card.edit", () -> openUpdateDialog(contract)),
                action(Boolean.TRUE.equals(contract.getActive()) ? VaadinIcon.POWER_OFF : VaadinIcon.CHECK,
                        Boolean.TRUE.equals(contract.getActive())
                                ? "contract.card.deactivate" : "contract.card.activate",
                        () -> toggleActive(contract))))
                .setHeader("").setAutoWidth(true).setFlexGrow(0);
        return true;
    }

    private Span status(EmployeeContractDto contract) {
        Span value = WorkforceEntityCard.detail(I18n.t(Boolean.TRUE.equals(contract.getActive())
                ? "contract.status.active" : "contract.status.inactive"));
        value.addClassName("status-chip");
        value.addClassName(Boolean.TRUE.equals(contract.getActive())
                ? "status-chip--success" : "status-chip--neutral");
        return value;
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
                throw new IllegalStateException(response == null ? "No response from contract service"
                        : "HTTP " + response.getStatusCode());
            }
            AppNotifications.success(I18n.t("contract.dialog.active.updated"));
            refresh();
        } catch (Exception ex) {
            log.error("Failed to change active state for employee contract {}", current.getId(), ex);
            AppNotifications.error(I18n.t("contract.dialog.active.error", ex.getMessage()));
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
