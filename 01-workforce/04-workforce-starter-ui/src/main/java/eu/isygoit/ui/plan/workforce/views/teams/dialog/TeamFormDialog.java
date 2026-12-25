package eu.isygoit.ui.plan.workforce.views.teams.dialog;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.EmployeeMinDto;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.dto.data.TeamDto;
import eu.isygoit.dto.data.TeamMembershipDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ApsProjectFeignService;
import eu.isygoit.plan.feign.workforce.EmployeeFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.plan.feign.workforce.TeamFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import eu.isygoit.ui.plan.workforce.views.teams.TeamView;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceFieldHelp;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import eu.isygoit.dto.data.ProjectDto;

@Slf4j
public final class TeamFormDialog extends AbstractEditionDialog {

    private final TeamView parentView;
    private final TeamFeignService service;
    private final TeamDto original;
    private final TextField nameField = new TextField();
    private final ComboBox<SiteDto> siteField = new ComboBox<>();
    private final ComboBox<EmployeeMinDto> managerField = new ComboBox<>();
    private final ComboBox<ProjectDto> homeProjectField = new ComboBox<>();
    private final Checkbox activeField = new Checkbox();
    private final VerticalLayout memberRows = new VerticalLayout();
    private List<EmployeeMinDto> employees = List.of();
    private boolean referencesLoaded;
    private boolean projectsLoaded;

    public TeamFormDialog(TeamView parentView, TeamFeignService service, SiteFeignService siteService,
                   EmployeeFeignService employeeService, ApsProjectFeignService projectService, TeamDto original,
                   Runnable onSuccess) {
        super(I18n.t(original == null ? "team.dialog.create.title" : "team.dialog.update.title"), onSuccess);
        this.parentView = parentView;
        this.service = service;
        this.original = original;
        setOkButtonText(I18n.t("team.dialog.save.button"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_L);
        addContent(buildForm());
        loadReferences(siteService, employeeService);
        loadProjects(projectService);
        fillForm();
    }

    private VerticalLayout buildForm() {
        nameField.setLabel(I18n.t("team.field.name"));
        nameField.setTooltipText(I18n.t("workforce.dialog.tooltip.name"));
        nameField.setRequired(true);
        siteField.setLabel(I18n.t("team.field.site"));
        siteField.setTooltipText(I18n.t("workforce.dialog.tooltip.site"));
        siteField.setRequired(true);
        siteField.setItemLabelGenerator(site -> site.getCode() + " — " + site.getName());
        managerField.setLabel(I18n.t("team.field.manager"));
        managerField.setTooltipText(I18n.t("workforce.dialog.tooltip.manager"));
        managerField.setItemLabelGenerator(EmployeeMinDto::getFullName);
        homeProjectField.setLabel(I18n.t("team.field.homeProject"));
        homeProjectField.setItemLabelGenerator(ProjectDto::getName);
        homeProjectField.setClearButtonVisible(true);
        activeField.setLabel(I18n.t("team.field.active"));
        activeField.setTooltipText(I18n.t("workforce.dialog.tooltip.active"));

        memberRows.setPadding(false);
        memberRows.setSpacing(false);
        Button addMember = new Button(I18n.t("team.member.add"), VaadinIcon.PLUS.create(),
                event -> addMemberRow(null));
        addMember.addThemeVariants(ButtonVariant.LUMO_TERTIARY);

        FormLayout form = WorkforceDialogLayout.responsiveForm();
        form.add(nameField, siteField);
        form.add(managerField, WorkforceFieldHelp.of(homeProjectField, I18n.t("team.help.homeProject")), activeField);
        VerticalLayout content = new VerticalLayout(form,
                new com.vaadin.flow.component.html.H4(I18n.t("team.member.title")), addMember, memberRows);
        content.setPadding(false);
        return content;
    }

    private void loadReferences(SiteFeignService siteService, EmployeeFeignService employeeService) {
        try {
            // Only active sites can receive a team; the team's current site stays selectable when it was deactivated.
            List<SiteDto> sites = requireContent(siteService.findAll(0, 1000), "sites").stream()
                    .filter(site -> Boolean.TRUE.equals(site.getActive()) || original != null
                            && original.getSite() != null && java.util.Objects.equals(site.getId(), original.getSite().getId()))
                    .toList();
            employees = requireContent(employeeService.findAll(0, 1000), "employees");
            siteField.setItems(sites);
            managerField.setItems(employees);
            referencesLoaded = true;
        } catch (Exception ex) {
            log.error("Failed to load team form reference data", ex);
            AppNotifications.error(I18n.t("team.dialog.references.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
        }
    }

    /**
     * The home project is optional and owned by the APS service: when APS cannot be reached the field is disabled and
     * the saved value is left unchanged.
     */
    private void loadProjects(ApsProjectFeignService projectService) {
        try {
            var response = projectService.findAllList();
            if (response == null || response.getBody() == null) {
                throw new IllegalStateException("No project response");
            }
            homeProjectField.setItems(response.getBody().stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())
                            || original != null && value.getId().equals(original.getHomeProjectId()))
                    .toList());
            projectsLoaded = true;
        } catch (Exception ex) {
            log.warn("The APS projects could not be loaded for the team form: {}", ex.toString());
            homeProjectField.setEnabled(false);
            homeProjectField.setHelperText(I18n.t("team.homeProject.unavailable"));
        }
    }

    private void fillForm() {
        if (original == null) {
            activeField.setValue(true);
            return;
        }
        nameField.setValue(nvl(original.getName()));
        siteField.setValue(original.getSite());
        managerField.setValue(original.getManager());
        if (projectsLoaded && original.getHomeProjectId() != null) {
            homeProjectField.getListDataView().getItems()
                    .filter(value -> value.getId().equals(original.getHomeProjectId()))
                    .findFirst().ifPresent(homeProjectField::setValue);
        }
        activeField.setValue(Boolean.TRUE.equals(original.getActive()));
        if (original.getMembers() != null) {
            original.getMembers().forEach(this::addMemberRow);
        }
    }

    private void addMemberRow(TeamMembershipDto existing) {
        ComboBox<EmployeeMinDto> employee = new ComboBox<>(I18n.t("team.member.employee"));
        employee.setTooltipText(I18n.t("team.dialog.tooltip.memberEmployee"));
        employee.setItems(employees);
        employee.setItemLabelGenerator(EmployeeMinDto::getFullName);
        employee.setRequired(true);
        DatePicker startDate = new DatePicker(I18n.t("team.member.start.date"));
        startDate.setTooltipText(I18n.t("workforce.dialog.tooltip.startDate"));
        startDate.setRequired(true);
        DatePicker endDate = new DatePicker(I18n.t("team.member.end.date"));
        endDate.setTooltipText(I18n.t("workforce.dialog.tooltip.endDate"));
        Button remove = new Button(VaadinIcon.TRASH.create());
        remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE, ButtonVariant.LUMO_ERROR);
        remove.setTooltipText(I18n.t("team.member.remove"));
        remove.setAriaLabel(I18n.t("team.member.remove"));
        HorizontalLayout row = new HorizontalLayout(employee, startDate, endDate, remove);
        row.setWidthFull();
        row.setAlignItems(HorizontalLayout.Alignment.END);
        remove.addClickListener(event -> memberRows.remove(row));
        if (existing != null) {
            employee.setValue(existing.getEmployee());
            startDate.setValue(existing.getStartDate());
            endDate.setValue(existing.getEndDate());
        }
        memberRows.add(row);
    }

    @Override
    protected boolean onOk() {
        if (!referencesLoaded) {
            append(I18n.t("team.dialog.references.error", ""));
            return false;
        }
        String name = nvl(nameField.getValue()).trim();
        if (!StringUtils.hasText(name) || siteField.getValue() == null) {
            append(I18n.t("team.error.required"));
            return false;
        }

        List<TeamMembershipDto> memberships = new ArrayList<>();
        for (var component : memberRows.getChildren().toList()) {
            if (!(component instanceof HorizontalLayout row)) {
                continue;
            }
            ComboBox<?> employeeField = (ComboBox<?>) row.getComponentAt(0);
            DatePicker startDateField = (DatePicker) row.getComponentAt(1);
            DatePicker endDateField = (DatePicker) row.getComponentAt(2);
            Object selectedEmployee = employeeField.getValue();
            if (!(selectedEmployee instanceof EmployeeMinDto employee)
                    || startDateField.getValue() == null
                    || (endDateField.getValue() != null
                    && endDateField.getValue().isBefore(startDateField.getValue()))) {
                append(I18n.t("team.error.member.period"));
                return false;
            }
            memberships.add(TeamMembershipDto.builder()
                    .employee(employee)
                    .startDate(startDateField.getValue())
                    .endDate(endDateField.getValue())
                    .build());
        }

        TeamDto dto = original == null ? new TeamDto() : original;
        dto.setName(name);
        dto.setSite(siteField.getValue());
        dto.setManager(managerField.getValue());
        if (projectsLoaded) {
            dto.setHomeProjectId(homeProjectField.getValue() == null ? null : homeProjectField.getValue().getId());
        }
        dto.setMembers(memberships);
        dto.setActive(activeField.getValue());
        parentView.showLoading(true);
        try {
            ResponseEntity<TeamDto> response = original == null
                    ? service.create(dto)
                    : service.update(dto.getId(), dto);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("team.dialog.save.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                return false;
            }
            append(I18n.t(original == null ? "team.dialog.create.success" : "team.dialog.update.success"));
            return true;
        } catch (Exception ex) {
            log.error("Failed to save team", ex);
            append(I18n.t("team.dialog.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            return false;
        } finally {
            parentView.showLoading(false);
        }
    }

    private static <T> List<T> requireContent(ResponseEntity<PaginatedResponseDto<T>> response, String label) {
        if (response == null || !response.getStatusCode().is2xxSuccessful()
                || response.getBody() == null || response.getBody().getContent() == null) {
            throw new IllegalStateException("No " + label + " response");
        }
        return response.getBody().getContent();
    }

    private static String nvl(String value) {
        return value == null ? "" : value;
    }
}
