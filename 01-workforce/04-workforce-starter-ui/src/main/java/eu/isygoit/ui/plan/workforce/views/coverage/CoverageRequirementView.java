package eu.isygoit.ui.plan.workforce.views.coverage;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.CoverageRequirementDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.plan.workforce.views.common.dialog.WorkforceEntityDetailsDialog;
import eu.isygoit.plan.feign.workforce.CoverageRequirementFeignService;
import eu.isygoit.plan.feign.workforce.PositionFeignService;
import eu.isygoit.plan.feign.workforce.ShiftTemplateFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.plan.feign.workforce.SkillFeignService;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import eu.isygoit.ui.plan.workforce.views.coverage.dialog.CoverageRequirementFormDialog;
import eu.isygoit.ui.plan.workforce.views.coverage.dialog.CoverageWeekDeriveDialog;
import jakarta.annotation.security.PermitAll;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@SpringComponent
@RouteScope
@Route(value = "workforce/coverage-needs", layout = WorkforceMainLayout.class)
@PermitAll
public class CoverageRequirementView extends AbstractPaginatedView<CoverageRequirementDto> {
    private final CoverageRequirementFeignService service;
    private final SiteFeignService sites;
    private final PositionFeignService positions;
    private final ShiftTemplateFeignService shifts;
    private final SkillFeignService skills;

    @Autowired
    public CoverageRequirementView(CoverageRequirementFeignService service, SiteFeignService sites,
                                   PositionFeignService positions, ShiftTemplateFeignService shifts,
                                   SkillFeignService skills) {
        this.service = service;
        this.sites = sites;
        this.positions = positions;
        this.shifts = shifts;
        this.skills = skills;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<CoverageRequirementDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends CoverageRequirementDto> fetchFilteredPage(
            String criteria, int page, int size) {
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return WorkforceCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria);
    }

    @Override
    protected Component renderItem(CoverageRequirementDto need) {
        return new CoverageRequirementCard(this, need,
                () -> new CoverageWeekDeriveDialog(service, this::refresh).open());
    }

    @Override
    protected boolean configureGrid(Grid<CoverageRequirementDto> grid) {
        grid.addColumn(value -> value.getSite() == null ? "" : value.getSite().getName())
                .setHeader(I18n.t("coverage.field.site")).setAutoWidth(true);
        grid.addColumn(value -> value.getPosition() == null ? "" : value.getPosition().getName())
                .setHeader(I18n.t("coverage.field.position")).setAutoWidth(true);
        grid.addColumn(value -> value.getShiftTemplate() == null ? "" : value.getShiftTemplate().getName())
                .setHeader(I18n.t("coverage.field.shift")).setAutoWidth(true);
        grid.addColumn(value -> value.getMinimum() + " / " + value.getTarget() + " / " + value.getMaximum())
                .setHeader(I18n.t("coverage.field.counts")).setAutoWidth(true);
        grid.addColumn(value -> value.getDayType() == null ? I18n.t("coverage.period.dates")
                        : I18n.t("coverage.dayType." + value.getDayType().name().toLowerCase(Locale.ROOT)))
                .setHeader(I18n.t("coverage.field.period")).setAutoWidth(true);
        grid.addColumn(value -> Boolean.TRUE.equals(value.getQualifiedEmployeeWarning())
                        ? I18n.t("coverage.warning.noQualifiedEmployee")
                        : String.valueOf(value.getQualifiedEmployeeCount()))
                .setHeader(I18n.t("coverage.field.qualifiedEmployees")).setAutoWidth(true);
        WorkforceGridColumns.activeColumn(grid, I18n.t("coverage.field.active"), CoverageRequirementDto::getActive);
        WorkforceGridColumns.actionsColumn(grid, List.of(
                WorkforceGridColumns.RowAction.<CoverageRequirementDto>of(VaadinIcon.EYE,
                        I18n.t("common.action.view"), this::openDetailsDialog),
                WorkforceGridColumns.RowAction.<CoverageRequirementDto>of(
                        VaadinIcon.EDIT, I18n.t("coverage.action.edit"), this::openUpdateDialog),
                WorkforceGridColumns.RowAction.<CoverageRequirementDto>of(VaadinIcon.COPY,
                        I18n.t("coverage.action.derive"), value -> new CoverageWeekDeriveDialog(service, this::refresh).open())));
        return true;
    }

    @Override
    protected boolean matchesSearch(CoverageRequirementDto value, String search) {
        if (search == null || search.isBlank()) return true;
        String query = search.toLowerCase(Locale.ROOT);
        return value.getSite() != null && value.getSite().getName().toLowerCase(Locale.ROOT).contains(query)
                || value.getPosition() != null && value.getPosition().getName().toLowerCase(Locale.ROOT).contains(query)
                || value.getShiftTemplate() != null && value.getShiftTemplate().getName().toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void openCreateDialog() {
        new CoverageRequirementFormDialog(this, service, sites, positions, shifts, skills, null, this::refresh).open();
    }

    public void openUpdateDialog(CoverageRequirementDto value) {
        new CoverageRequirementFormDialog(this, service, sites, positions, shifts, skills, value, this::refresh).open();
    }

    public void openDetailsDialog(CoverageRequirementDto value) {
        WorkforceEntityDetailsDialog.open(
                value.getPosition() == null ? null : value.getPosition().getName(), value,
                WorkforceEntityDetailsDialog.field("coverage.field.site", VaadinIcon.MAP_MARKER,
                        value.getSite() == null ? null : value.getSite().getName()),
                WorkforceEntityDetailsDialog.field("coverage.field.position", VaadinIcon.BRIEFCASE,
                        value.getPosition() == null ? null : value.getPosition().getName()),
                WorkforceEntityDetailsDialog.field("coverage.field.shift", VaadinIcon.CLOCK,
                        value.getShiftTemplate() == null ? null : value.getShiftTemplate().getName()),
                WorkforceEntityDetailsDialog.enumerationLowerCase("coverage.field.dayType", VaadinIcon.CALENDAR,
                        value.getDayType(), "coverage.dayType."),
                WorkforceEntityDetailsDialog.field("coverage.field.startDate", VaadinIcon.CALENDAR, value.getStartDate()),
                WorkforceEntityDetailsDialog.field("coverage.field.endDate", VaadinIcon.CALENDAR, value.getEndDate()),
                WorkforceEntityDetailsDialog.field("coverage.field.minimum", VaadinIcon.USERS, value.getMinimum()),
                WorkforceEntityDetailsDialog.field("coverage.field.target", VaadinIcon.USERS, value.getTarget()),
                WorkforceEntityDetailsDialog.field("coverage.field.maximum", VaadinIcon.USERS, value.getMaximum()),
                WorkforceEntityDetailsDialog.field("coverage.field.skills", VaadinIcon.STAR,
                        value.getSkillNeeds() == null ? null : value.getSkillNeeds().stream()
                                .map(need -> need.getSkill() == null ? null
                                        : need.getSkill().getName() + " (≥ " + need.getMinimumLevel() + ")")
                                .filter(skill -> skill != null)
                                .collect(java.util.stream.Collectors.joining(", "))),
                WorkforceEntityDetailsDialog.field("coverage.field.qualifiedEmployees", VaadinIcon.CHECK,
                        value.getQualifiedEmployeeCount()),
                WorkforceEntityDetailsDialog.active("coverage.field.active", VaadinIcon.CHECK, value.getActive()));
    }

    @Override protected String getTitleKey() { return "coverage.view.title"; }
    @Override protected String getSubtitleKey() { return "coverage.view.subtitle"; }
    @Override protected String getCreateButtonKey() { return "coverage.view.create"; }
    @Override protected String getSearchPlaceholderKey() { return "coverage.view.search"; }
    @Override protected String getEmptyTitleKey() { return "coverage.view.empty.title"; }
    @Override protected String getEmptyDescriptionKey() { return "coverage.view.empty.description"; }
    @Override protected VaadinIcon getEmptyIcon() { return VaadinIcon.GROUP; }
    @Override protected String getLoadErrorKey() { return "coverage.view.load.error"; }
    @Override public String getPageTitle() { return I18n.t("coverage.view.title"); }
}
