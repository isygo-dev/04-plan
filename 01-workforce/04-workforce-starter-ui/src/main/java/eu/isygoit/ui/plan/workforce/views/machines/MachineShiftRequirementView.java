package eu.isygoit.ui.plan.workforce.views.machines;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.MachineShiftRequirementDto;
import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.plan.workforce.views.common.dialog.WorkforceEntityDetailsDialog;
import eu.isygoit.plan.feign.workforce.MachineFeignService;
import eu.isygoit.plan.feign.workforce.MachineShiftRequirementFeignService;
import eu.isygoit.plan.feign.workforce.QualificationFeignService;
import eu.isygoit.plan.feign.workforce.ShiftTemplateFeignService;
import eu.isygoit.plan.feign.workforce.SkillFeignService;
import eu.isygoit.ui.common.filters.FilterBar;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import eu.isygoit.ui.plan.workforce.views.machines.dialog.MachineShiftRequirementFormDialog;
import jakarta.annotation.security.PermitAll;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@SpringComponent
@RouteScope
@Route(value = "workforce/machine-shift-needs", layout = WorkforceMainLayout.class)
@PermitAll
public class MachineShiftRequirementView extends AbstractPaginatedView<MachineShiftRequirementDto> {
    private final MachineShiftRequirementFeignService service;
    private final MachineFeignService machines;
    private final ShiftTemplateFeignService shifts;
    private final SkillFeignService skills;
    private final QualificationFeignService qualifications;

    @Autowired
    public MachineShiftRequirementView(MachineShiftRequirementFeignService service, MachineFeignService machines,
                                       ShiftTemplateFeignService shifts, SkillFeignService skills,
                                       QualificationFeignService qualifications) {
        this.service = service;
        this.machines = machines;
        this.shifts = shifts;
        this.skills = skills;
        this.qualifications = qualifications;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<MachineShiftRequirementDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends MachineShiftRequirementDto> fetchFilteredPage(
            String criteria, int page, int size) {
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return WorkforceCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria);
    }

    @Override
    protected Component buildAdditionalToolbar() {
        Map<String, String> criteria = fetchCriteriaMetadata();
        if (criteria == null || criteria.isEmpty()) {
            return null;
        }
        FilterBar filterBar = new FilterBar(criteria, List.of(),
                Map.of("dayType", CoverageDayType.class));
        filterBar.addClassName("management-filter-bar");
        filterBar.setEnumLabelPrefix("dayType", "coverage.dayType");
        filterBar.setOnApply(this::applyCriteria);
        filterBar.setOnClear(this::clearCriteria);
        return filterBar;
    }

    @Override
    protected Component renderItem(MachineShiftRequirementDto need) {
        return new MachineShiftRequirementCard(this, need);
    }

    @Override
    protected boolean configureGrid(Grid<MachineShiftRequirementDto> grid) {
        grid.addColumn(value -> value.getMachine() == null ? "" : value.getMachine().getName())
                .setHeader(I18n.t("machine.field.name")).setAutoWidth(true);
        grid.addColumn(value -> value.getShiftTemplate() == null ? "" : value.getShiftTemplate().getName())
                .setHeader(I18n.t("coverage.field.shift")).setAutoWidth(true);
        grid.addColumn(MachineShiftRequirementDto::getOperatorCount)
                .setHeader(I18n.t("machine.requirement.operators")).setAutoWidth(true);
        grid.addColumn(value -> value.getSkillNeeds() == null ? 0 : value.getSkillNeeds().size())
                .setHeader(I18n.t("machine.requirement.skills")).setAutoWidth(true);
        grid.addColumn(value -> value.getQualificationNeeds() == null ? 0 : value.getQualificationNeeds().size())
                .setHeader(I18n.t("machine.requirement.qualifications")).setAutoWidth(true);
        WorkforceGridColumns.activeColumn(grid, I18n.t("machine.field.active"), MachineShiftRequirementDto::getActive);
        WorkforceGridColumns.actionsColumn(grid, List.of(
                WorkforceGridColumns.RowAction.<MachineShiftRequirementDto>of(VaadinIcon.EYE,
                        I18n.t("common.action.view"), this::openDetailsDialog),
                WorkforceGridColumns.RowAction.<MachineShiftRequirementDto>of(
                        VaadinIcon.EDIT, I18n.t("machine.action.edit"), this::openUpdateDialog)));
        return true;
    }

    @Override
    protected boolean matchesSearch(MachineShiftRequirementDto value, String search) {
        if (search == null || search.isBlank()) return true;
        String query = search.toLowerCase(Locale.ROOT);
        return value.getMachine() != null && contains(value.getMachine().getName(), query)
                || value.getShiftTemplate() != null && contains(value.getShiftTemplate().getName(), query);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void openCreateDialog() {
        new MachineShiftRequirementFormDialog(this, service, machines, shifts, skills,
                qualifications, null, this::refresh).open();
    }

    public void openUpdateDialog(MachineShiftRequirementDto value) {
        new MachineShiftRequirementFormDialog(this, service, machines, shifts, skills,
                qualifications, value, this::refresh).open();
    }

    public void openDetailsDialog(MachineShiftRequirementDto value) {
        WorkforceEntityDetailsDialog.open(
                value.getMachine() == null ? null : value.getMachine().getName(), value,
                WorkforceEntityDetailsDialog.field("machine.field.name", VaadinIcon.COG,
                        value.getMachine() == null ? null : value.getMachine().getName()),
                WorkforceEntityDetailsDialog.field("coverage.field.shift", VaadinIcon.CLOCK,
                        value.getShiftTemplate() == null ? null : value.getShiftTemplate().getName()),
                WorkforceEntityDetailsDialog.enumerationLowerCase("coverage.field.dayType", VaadinIcon.CALENDAR,
                        value.getDayType(), "coverage.dayType."),
                WorkforceEntityDetailsDialog.field("coverage.field.startDate", VaadinIcon.CALENDAR,
                        value.getStartDate()),
                WorkforceEntityDetailsDialog.field("coverage.field.endDate", VaadinIcon.CALENDAR,
                        value.getEndDate()),
                WorkforceEntityDetailsDialog.field("machine.requirement.operators", VaadinIcon.USERS,
                        value.getOperatorCount()),
                WorkforceEntityDetailsDialog.field("coverage.field.skills", VaadinIcon.STAR,
                        value.getSkillNeeds() == null ? null : value.getSkillNeeds().stream()
                                .map(need -> need.getSkill() == null ? null
                                        : need.getSkill().getName() + " (≥ " + need.getMinimumLevel() + ")")
                                .filter(skill -> skill != null)
                                .collect(java.util.stream.Collectors.joining(", "))),
                WorkforceEntityDetailsDialog.field("machine.requirement.qualifications", VaadinIcon.CHECK,
                        value.getQualificationNeeds() == null ? null : value.getQualificationNeeds().stream()
                                .map(need -> need.getQualification() == null
                                        ? null : need.getQualification().getName())
                                .filter(name -> name != null)
                                .collect(java.util.stream.Collectors.joining(", "))),
                WorkforceEntityDetailsDialog.active("machine.field.active", VaadinIcon.CHECK, value.getActive()));
    }

    @Override protected String getTitleKey() { return "machine.requirement.view.title"; }
    @Override protected String getSubtitleKey() { return "machine.requirement.view.subtitle"; }
    @Override protected String getCreateButtonKey() { return "machine.requirement.view.create"; }
    @Override protected String getSearchPlaceholderKey() { return "machine.requirement.view.search"; }
    @Override protected String getEmptyTitleKey() { return "machine.requirement.view.empty.title"; }
    @Override protected String getEmptyDescriptionKey() { return "machine.requirement.view.empty.description"; }
    @Override protected VaadinIcon getEmptyIcon() { return VaadinIcon.GROUP; }
    @Override protected String getLoadErrorKey() { return "machine.requirement.view.load.error"; }
    @Override public String getPageTitle() { return I18n.t("machine.requirement.view.title"); }
}
