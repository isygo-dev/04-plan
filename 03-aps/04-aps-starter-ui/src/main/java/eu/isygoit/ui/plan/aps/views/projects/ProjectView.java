package eu.isygoit.ui.plan.aps.views.projects;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.ProjectDto;
import eu.isygoit.enums.ProductionPriority;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ProjectFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.aps.layout.ApsMainLayout;
import eu.isygoit.ui.plan.aps.views.common.ApsCriteriaSupport;
import eu.isygoit.ui.plan.aps.views.common.ApsGridColumns;
import eu.isygoit.ui.plan.aps.views.common.dialog.ApsEntityDetailsDialog;
import eu.isygoit.ui.plan.aps.views.projects.dialog.ProjectFormDialog;
import jakarta.annotation.security.PermitAll;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Production projects: group production lines and carry their priority, due date and color.
 */
@SpringComponent
@RouteScope
@Route(value = "aps/projects", layout = ApsMainLayout.class)
@PermitAll
public class ProjectView extends AbstractPaginatedView<ProjectDto> {

    private final ProjectFeignService service;
    private final SiteFeignService sites;

    @Autowired
    public ProjectView(ProjectFeignService service, SiteFeignService sites) {
        this.service = service;
        this.sites = sites;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<ProjectDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends ProjectDto> fetchFilteredPage(String criteria, int page, int size) {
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
                Map.of("priority", ProductionPriority.class),
                Map.of("priority", "aps.priority"),
                this::applyCriteria, this::clearCriteria);
    }

    @Override
    protected Component renderItem(ProjectDto project) {
        return new ProjectCard(this, project);
    }

    @Override
    protected boolean configureGrid(Grid<ProjectDto> grid) {
        ApsGridColumns.textColumn(grid, I18n.t("aps.project.field.code"), ProjectDto::getCode);
        ApsGridColumns.textColumn(grid, I18n.t("aps.project.field.name"), ProjectDto::getName);
        ApsGridColumns.tagColumn(grid, I18n.t("aps.project.field.priority"), ProjectDto::getPriority,
                "aps.priority");
        ApsGridColumns.textColumn(grid, I18n.t("aps.project.field.dueDate"),
                value -> ApsGridColumns.date(value.getDueDate()));
        ApsGridColumns.textColumn(grid, I18n.t("aps.project.field.site"), ProjectDto::getSiteName);
        ApsGridColumns.activeColumn(grid, I18n.t("aps.project.field.active"), ProjectDto::getActive);
        ApsGridColumns.actionsColumn(grid, List.of(
                ApsGridColumns.RowAction.<ProjectDto>of(VaadinIcon.EYE,
                        I18n.t("common.action.view"), this::openDetailsDialog),
                ApsGridColumns.RowAction.<ProjectDto>of(
                        VaadinIcon.EDIT, I18n.t("aps.project.action.edit"), this::openUpdateDialog)));
        return true;
    }

    @Override
    protected boolean matchesSearch(ProjectDto value, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return contains(value.getCode(), query) || contains(value.getName(), query)
                || contains(value.getSiteName(), query);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void openCreateDialog() {
        new ProjectFormDialog(this, service, sites, null, this::refresh).open();
    }

    public void openUpdateDialog(ProjectDto value) {
        new ProjectFormDialog(this, service, sites, value, this::refresh).open();
    }

    public void openDetailsDialog(ProjectDto value) {
        ApsEntityDetailsDialog.open(value.getName(), value,
                ApsEntityDetailsDialog.field("aps.project.field.code", VaadinIcon.CODE, value.getCode()),
                ApsEntityDetailsDialog.field("aps.project.field.name", VaadinIcon.BUILDING, value.getName()),
                ApsEntityDetailsDialog.field("aps.project.field.description", VaadinIcon.FILE_TEXT,
                        value.getDescription()),
                ApsEntityDetailsDialog.enumeration("aps.project.field.priority", VaadinIcon.FLAG,
                        value.getPriority(), "aps.priority."),
                ApsEntityDetailsDialog.field("aps.project.field.dueDate", VaadinIcon.CALENDAR, value.getDueDate()),
                ApsEntityDetailsDialog.field("aps.project.field.site", VaadinIcon.MAP_MARKER, value.getSiteName()),
                ApsEntityDetailsDialog.field("aps.project.field.color", VaadinIcon.INFO_CIRCLE, value.getColor()),
                ApsEntityDetailsDialog.active("aps.project.field.active", VaadinIcon.CHECK, value.getActive()));
    }

    @Override protected String getTitleKey() { return "aps.project.view.title"; }
    @Override protected String getSubtitleKey() { return "aps.project.view.subtitle"; }
    @Override protected String getCreateButtonKey() { return "aps.project.view.create"; }
    @Override protected String getSearchPlaceholderKey() { return "aps.project.view.search"; }
    @Override protected String getEmptyTitleKey() { return "aps.project.view.empty.title"; }
    @Override protected String getEmptyDescriptionKey() { return "aps.project.view.empty.description"; }
    @Override protected VaadinIcon getEmptyIcon() { return VaadinIcon.ROCKET; }
    @Override protected String getLoadErrorKey() { return "aps.project.view.load.error"; }
    @Override public String getPageTitle() { return I18n.t("aps.project.view.title"); }
}
