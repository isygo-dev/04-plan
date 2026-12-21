package eu.isygoit.ui.plan.aps.views.lines;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.plan.feign.aps.ProjectFeignService;
import eu.isygoit.plan.feign.workforce.WorkforceMachineFeignService;
import eu.isygoit.plan.feign.workforce.WorkforceShiftTemplateFeignService;
import eu.isygoit.plan.feign.workforce.WorkforceSkillFeignService;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.aps.layout.ApsMainLayout;
import eu.isygoit.ui.plan.aps.views.common.ApsCriteriaSupport;
import eu.isygoit.ui.plan.aps.views.common.ApsGridColumns;
import jakarta.annotation.security.PermitAll;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Production lines (chains): output per shift, target, machines, shifts and dependencies on other lines.
 */
@SpringComponent
@RouteScope
@Route(value = "aps/production-lines", layout = ApsMainLayout.class)
@PermitAll
public class ProductionLineView extends AbstractPaginatedView<ProductionLineDto> {

    private final ProductionLineFeignService service;
    private final ProjectFeignService projects;
    private final WorkforceMachineFeignService machines;
    private final WorkforceSkillFeignService skills;
    private final WorkforceShiftTemplateFeignService shifts;

    @Autowired
    public ProductionLineView(ProductionLineFeignService service, ProjectFeignService projects,
                              WorkforceMachineFeignService machines, WorkforceSkillFeignService skills,
                              WorkforceShiftTemplateFeignService shifts) {
        this.service = service;
        this.projects = projects;
        this.machines = machines;
        this.skills = skills;
        this.shifts = shifts;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<ProductionLineDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends ProductionLineDto> fetchFilteredPage(String criteria, int page,
                                                                                  int size) {
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return ApsCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria);
    }

    @Override
    protected Component renderItem(ProductionLineDto line) {
        return new ProductionLineCard(this, line);
    }

    @Override
    protected boolean configureGrid(Grid<ProductionLineDto> grid) {
        grid.addColumn(value -> value.getCode() == null ? "" : value.getCode())
                .setHeader(I18n.t("aps.line.field.code")).setAutoWidth(true);
        grid.addColumn(ProductionLineDto::getName).setHeader(I18n.t("aps.line.field.name")).setAutoWidth(true);
        grid.addColumn(value -> value.getProject() == null ? "" : value.getProject().getName())
                .setHeader(I18n.t("aps.line.field.project")).setAutoWidth(true);
        grid.addColumn(ProductionLineDto::getRatePerShift).setHeader(I18n.t("aps.line.field.rate"))
                .setAutoWidth(true);
        grid.addColumn(value -> value.getMachineNeeds() == null ? 0 : value.getMachineNeeds().size())
                .setHeader(I18n.t("aps.line.tab.machines")).setAutoWidth(true);
        grid.addColumn(value -> value.getDependencies() == null ? 0 : value.getDependencies().size())
                .setHeader(I18n.t("aps.line.tab.dependencies")).setAutoWidth(true);
        ApsGridColumns.activeColumn(grid, I18n.t("aps.line.field.active"), ProductionLineDto::getActive);
        ApsGridColumns.actionsColumn(grid, List.of(ApsGridColumns.RowAction.of(
                VaadinIcon.EDIT, I18n.t("aps.line.action.edit"), this::openUpdateDialog)));
        return true;
    }

    @Override
    protected boolean matchesSearch(ProductionLineDto value, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return contains(value.getCode(), query) || contains(value.getName(), query)
                || value.getProject() != null && contains(value.getProject().getName(), query);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void openCreateDialog() {
        new ProductionLineFormDialog(this, service, projects, machines, skills, shifts, null, this::refresh).open();
    }

    public void openUpdateDialog(ProductionLineDto value) {
        new ProductionLineFormDialog(this, service, projects, machines, skills, shifts, value, this::refresh).open();
    }

    @Override protected String getTitleKey() { return "aps.line.view.title"; }
    @Override protected String getSubtitleKey() { return "aps.line.view.subtitle"; }
    @Override protected String getCreateButtonKey() { return "aps.line.view.create"; }
    @Override protected String getSearchPlaceholderKey() { return "aps.line.view.search"; }
    @Override protected String getEmptyTitleKey() { return "aps.line.view.empty.title"; }
    @Override protected String getEmptyDescriptionKey() { return "aps.line.view.empty.description"; }
    @Override protected VaadinIcon getEmptyIcon() { return VaadinIcon.CLUSTER; }
    @Override protected String getLoadErrorKey() { return "aps.line.view.load.error"; }
    @Override public String getPageTitle() { return I18n.t("aps.line.view.title"); }
}
