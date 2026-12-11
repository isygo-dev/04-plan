package eu.isygoit.ui.plan.workforce.views.coverage;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.CoverageRequirementDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.CoverageRequirementFeignService;
import eu.isygoit.plan.feign.workforce.PositionFeignService;
import eu.isygoit.plan.feign.workforce.ShiftTemplateFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.plan.feign.workforce.SkillFeignService;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceEntityCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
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
        return new WorkforceEntityCard<>(this, need, item -> null,
                item -> item.getPosition() == null ? null : item.getPosition().getName(),
                item -> {
                    java.util.ArrayList<Component> rows = new java.util.ArrayList<>(List.of(
                            WorkforceEntityCard.detail(item.getSite() == null ? null : item.getSite().getName()),
                            WorkforceEntityCard.detail(I18n.t("coverage.card.counts",
                                    String.valueOf(item.getMinimum()), String.valueOf(item.getTarget()),
                                    String.valueOf(item.getMaximum()))),
                            WorkforceEntityCard.detail(I18n.t("coverage.card.shift",
                                    item.getShiftTemplate() == null ? "" : item.getShiftTemplate().getName()))));
                    if (Boolean.TRUE.equals(item.getQualifiedEmployeeWarning())) {
                        Span warning = WorkforceEntityCard.detail(I18n.t("coverage.warning.noQualifiedEmployee"));
                        warning.getElement().getThemeList().add("badge error");
                        rows.add(warning);
                    }
                    return rows;
                },
                item -> List.of(
                        new Button(I18n.t("coverage.action.edit"), VaadinIcon.EDIT.create(),
                                event -> openUpdateDialog(item)),
                        new Button(I18n.t("coverage.action.derive"), VaadinIcon.COPY.create(),
                                event -> new CoverageWeekDeriveDialog(service, this::refresh).open())));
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
        WorkforceGridColumns.actionsColumn(grid, List.of(WorkforceGridColumns.RowAction.<CoverageRequirementDto>of(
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
