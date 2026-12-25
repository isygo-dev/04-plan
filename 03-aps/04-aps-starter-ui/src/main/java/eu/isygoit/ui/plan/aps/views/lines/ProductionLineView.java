package eu.isygoit.ui.plan.aps.views.lines;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.enums.TargetPeriod;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ProductionActualFeignService;
import eu.isygoit.plan.feign.aps.MaterialFeignService;
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.plan.feign.aps.ProjectFeignService;
import eu.isygoit.plan.feign.workforce.MachineFeignService;
import eu.isygoit.plan.feign.workforce.ShiftTemplateFeignService;
import eu.isygoit.plan.feign.workforce.SkillFeignService;
import eu.isygoit.ui.common.component.ManagementViewModeSwitch;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.aps.layout.ApsMainLayout;
import eu.isygoit.ui.plan.aps.views.common.ApsCriteriaSupport;
import eu.isygoit.ui.plan.aps.views.common.ApsGridColumns;
import eu.isygoit.ui.plan.aps.views.common.dialog.ApsEntityDetailsDialog;
import eu.isygoit.ui.plan.aps.views.lines.dialog.LineDependencyDialog;
import eu.isygoit.ui.plan.aps.views.lines.dialog.ProductionActualDialog;
import eu.isygoit.ui.plan.aps.views.lines.dialog.ProductionLineFormDialog;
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
    private final ProductionActualFeignService actuals;
    private final MaterialFeignService materials;
    private final ProjectFeignService projects;
    private final MachineFeignService machines;
    private final SkillFeignService skills;
    private final ShiftTemplateFeignService shifts;
    private final ProductionLineFlowView flow;
    private String activeCriteria = "";
    private boolean initialized;

    @Autowired
    public ProductionLineView(ProductionLineFeignService service, ProductionActualFeignService actuals,
                              MaterialFeignService materials,
                              ProjectFeignService projects,
                              MachineFeignService machines, SkillFeignService skills,
                              ShiftTemplateFeignService shifts) {
        this.service = service;
        this.actuals = actuals;
        this.materials = materials;
        this.projects = projects;
        this.machines = machines;
        this.skills = skills;
        this.shifts = shifts;
        this.flow = new ProductionLineFlowView(service, this::openUpdateDialog, this::openDependencyDialog);
        flow.setVisible(false);
        initPaginatedView();
        add(flow);
        initialized = true;
    }

    @Override
    protected void configureViewModes(ManagementViewModeSwitch switchBar) {
        switchBar.addMode("flow", VaadinIcon.SITEMAP, "aps.line.flow.mode", this::setFlowMode);
    }

    private void setFlowMode(boolean active) {
        customModeActive = active;
        flow.setVisible(active);
        // while the view is being built, the first page load fills the diagram
        if (initialized) {
            if (active) {
                flow.reload(activeCriteria);
            }
            applyLocalFilter();
            showLoading(false);
        }
    }

    @Override
    protected void onPageLoaded() {
        if (customModeActive) {
            flow.reload(activeCriteria);
        }
    }

    @Override
    public void applyCriteria(String criteria) {
        activeCriteria = criteria == null ? "" : criteria;
        super.applyCriteria(criteria);
    }

    @Override
    public void clearCriteria() {
        activeCriteria = "";
        super.clearCriteria();
    }

    @Override
    protected void onSearchChanged() {
        super.onSearchChanged();
        flow.search(searchField.getValue());
    }

    /**
     * Edits the dependencies of a line from the diagram; {@code newUpstream} is proposed as an additional one.
     */
    private void openDependencyDialog(ProductionLineDto line, ProductionLineDto newUpstream) {
        new LineDependencyDialog(service, line, flow.lines(), newUpstream, this::refresh).open();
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
    protected Component buildAdditionalToolbar() {
        return ApsCriteriaSupport.createFilterBar(fetchCriteriaMetadata(),
                Map.of("targetPeriod", TargetPeriod.class),
                Map.of("targetPeriod", "aps.period"),
                this::applyCriteria, this::clearCriteria);
    }

    @Override
    protected Component renderItem(ProductionLineDto line) {
        return new ProductionLineCard(this, line);
    }

    @Override
    protected boolean configureGrid(Grid<ProductionLineDto> grid) {
        ApsGridColumns.textColumn(grid, I18n.t("aps.line.field.code"), ProductionLineDto::getCode);
        ApsGridColumns.textColumn(grid, I18n.t("aps.line.field.name"), ProductionLineDto::getName);
        ApsGridColumns.textColumn(grid, I18n.t("aps.line.field.project"),
                value -> value.getProject() == null ? "" : value.getProject().getName());
        ApsGridColumns.textColumn(grid, I18n.t("aps.line.field.rate"), ProductionLineDto::getRatePerShift);
        ApsGridColumns.textColumn(grid, I18n.t("aps.line.tab.machines"),
                value -> value.getMachineNeeds() == null ? 0 : value.getMachineNeeds().size());
        ApsGridColumns.textColumn(grid, I18n.t("aps.line.tab.dependencies"),
                value -> value.getDependencies() == null ? 0 : value.getDependencies().size());
        ApsGridColumns.activeColumn(grid, I18n.t("aps.line.field.active"), ProductionLineDto::getActive);
        ApsGridColumns.actionsColumn(grid, List.of(
                ApsGridColumns.RowAction.<ProductionLineDto>of(VaadinIcon.EYE,
                        I18n.t("common.action.view"), this::openDetailsDialog),
                ApsGridColumns.RowAction.<ProductionLineDto>of(
                        VaadinIcon.EDIT, I18n.t("aps.line.action.edit"), this::openUpdateDialog),
                ApsGridColumns.RowAction.<ProductionLineDto>of(VaadinIcon.CHECK,
                        I18n.t("aps.actual.action.declare"), this::openProductionActualDialog)));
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
        new ProductionLineFormDialog(this, service, materials, projects, machines, skills, shifts, null,
                this::refresh).open();
    }

    public void openUpdateDialog(ProductionLineDto value) {
        new ProductionLineFormDialog(this, service, materials, projects, machines, skills, shifts, value,
                this::refresh).open();
    }

    public void openProductionActualDialog(ProductionLineDto value) {
        new ProductionActualDialog(this, actuals, value, this::refresh).open();
    }

    public void openDetailsDialog(ProductionLineDto value) {
        ApsEntityDetailsDialog.open(value.getName(), value,
                ApsEntityDetailsDialog.field("aps.line.field.code", VaadinIcon.CODE, value.getCode()),
                ApsEntityDetailsDialog.field("aps.line.field.project", VaadinIcon.BUILDING,
                        value.getProject() == null ? null : value.getProject().getName()),
                ApsEntityDetailsDialog.field("aps.line.field.name", VaadinIcon.COG, value.getName()),
                ApsEntityDetailsDialog.field("aps.line.field.output", VaadinIcon.COG, value.getOutputLabel()),
                ApsEntityDetailsDialog.field("aps.line.field.unit", VaadinIcon.COG, value.getUnit()),
                ApsEntityDetailsDialog.field("aps.line.field.rate", VaadinIcon.BAR_CHART,
                        value.getRatePerShift()),
                ApsEntityDetailsDialog.field("aps.line.field.target", VaadinIcon.FLAG,
                        value.getTargetQuantity()),
                ApsEntityDetailsDialog.enumeration("aps.line.field.targetPeriod", VaadinIcon.CALENDAR,
                        value.getTargetPeriod(), "aps.period."),
                ApsEntityDetailsDialog.field("aps.line.field.yield", VaadinIcon.BAR_CHART,
                        value.getYieldPercent()),
                ApsEntityDetailsDialog.field("aps.line.field.setupClass", VaadinIcon.COG, value.getSetupClass()),
                ApsEntityDetailsDialog.field("aps.line.field.supervisorSkill", VaadinIcon.STAR,
                        value.getSupervisorSkillName()),
                ApsEntityDetailsDialog.field("aps.line.field.supervisorLevel", VaadinIcon.STAR,
                        value.getSupervisorMinLevel()),
                ApsEntityDetailsDialog.field("aps.line.field.shifts", VaadinIcon.CLOCK,
                        value.getAllowedShifts() == null ? null : value.getAllowedShifts().stream()
                                .map(shift -> shift.getShiftName())
                                .filter(name -> name != null && !name.isBlank())
                                .collect(java.util.stream.Collectors.joining(", "))),
                ApsEntityDetailsDialog.field("aps.line.tab.machines", VaadinIcon.COG,
                        value.getMachineNeeds() == null ? null : value.getMachineNeeds().stream()
                                .map(need -> need.getLabel() + " × " + need.getMachineCount())
                                .collect(java.util.stream.Collectors.joining(", "))),
                ApsEntityDetailsDialog.field("aps.line.field.compatibleMachines", VaadinIcon.COG,
                        value.getNeedMachines() == null ? null : value.getNeedMachines().stream()
                                .map(machine -> machine.getNeedLabel() + ": " + machine.getMachineName()
                                        + " (" + machine.getSpeedPercent() + "%)")
                                .collect(java.util.stream.Collectors.joining(", "))),
                ApsEntityDetailsDialog.field("aps.line.tab.dependencies", VaadinIcon.EXCHANGE,
                        value.getDependencies() == null ? null : value.getDependencies().stream()
                                .map(dependency -> dependency.getUpstreamLineName() + " ("
                                        + (dependency.getType() == null ? "—"
                                        : I18n.t("aps.dependency.type." + dependency.getType().name())) + ")")
                                .collect(java.util.stream.Collectors.joining(", "))),
                ApsEntityDetailsDialog.active("aps.line.field.active", VaadinIcon.CHECK, value.getActive()));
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
