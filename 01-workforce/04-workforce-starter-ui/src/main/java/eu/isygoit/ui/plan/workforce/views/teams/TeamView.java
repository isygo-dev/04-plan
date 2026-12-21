package eu.isygoit.ui.plan.workforce.views.teams;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.TeamDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.plan.workforce.views.common.dialog.WorkforceEntityDetailsDialog;
import eu.isygoit.plan.feign.aps.ApsProjectFeignService;
import eu.isygoit.plan.feign.aps.ApsProjectRef;
import eu.isygoit.plan.feign.workforce.EmployeeFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.plan.feign.workforce.TeamFeignService;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import eu.isygoit.ui.plan.workforce.views.teams.dialog.TeamFormDialog;
import jakarta.annotation.security.PermitAll;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@SpringComponent
@RouteScope
@Route(value = "workforce/teams", layout = WorkforceMainLayout.class)
@PermitAll
public class TeamView extends AbstractPaginatedView<TeamDto> {

    private final TeamFeignService service;
    private final SiteFeignService siteService;
    private final EmployeeFeignService employeeService;
    private final ApsProjectFeignService projectService;
    private Map<Long, String> projectNames;

    @Autowired
    public TeamView(TeamFeignService service, SiteFeignService siteService, EmployeeFeignService employeeService,
                    ApsProjectFeignService projectService) {
        this.service = service;
        this.siteService = siteService;
        this.employeeService = employeeService;
        this.projectService = projectService;
        initPaginatedView();
    }

    /**
     * Name of a production project (APS service), or null when unknown or when APS cannot be reached. The names are
     * read once per page load; an unreachable APS never prevents the teams from being shown.
     */
    String projectName(Long projectId) {
        if (projectId == null) {
            return null;
        }
        if (projectNames == null) {
            projectNames = new java.util.HashMap<>();
            try {
                var response = projectService.findAllList();
                if (response != null && response.getBody() != null) {
                    for (ApsProjectRef project : response.getBody()) {
                        projectNames.put(project.getId(), project.getName());
                    }
                }
            } catch (Exception exception) {
                org.slf4j.LoggerFactory.getLogger(TeamView.class)
                        .warn("The APS project names could not be read: {}", exception.toString());
            }
        }
        return projectNames.get(projectId);
    }

    @Override
    protected PaginatedResponseDto<TeamDto> fetchPage(int page, int size) {
        projectNames = null;
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends TeamDto> fetchFilteredPage(String criteria, int page, int size) {
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return WorkforceCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria);
    }

    @Override
    protected Component renderItem(TeamDto team) {
        return new TeamCard(this, team);
    }

    @Override
    protected boolean configureGrid(Grid<TeamDto> grid) {
        grid.addColumn(TeamDto::getCode).setHeader(I18n.t("team.field.code"))
                .setAutoWidth(true).setFlexGrow(0).setSortable(true);
        grid.addColumn(TeamDto::getName).setHeader(I18n.t("team.field.name"))
                .setAutoWidth(true).setFlexGrow(1).setSortable(true);
        grid.addColumn(team -> team.getSite() == null ? "" : team.getSite().getName())
                .setHeader(I18n.t("team.field.site")).setAutoWidth(true);
        grid.addColumn(team -> team.getManager() == null ? "" : team.getManager().getFullName())
                .setHeader(I18n.t("team.field.manager")).setAutoWidth(true);
        grid.addColumn(team -> {
                    String name = projectName(team.getHomeProjectId());
                    return name == null ? "" : name;
                }).setHeader(I18n.t("team.field.homeProject")).setAutoWidth(true);
        grid.addColumn(team -> team.getMembers() == null ? 0 : team.getMembers().size())
                .setHeader(I18n.t("team.member.title")).setAutoWidth(true);
        WorkforceGridColumns.activeColumn(grid, I18n.t("team.field.active"), TeamDto::getActive);
        WorkforceGridColumns.actionsColumn(grid, List.of(
                WorkforceGridColumns.RowAction.<TeamDto>of(VaadinIcon.EYE,
                        I18n.t("common.action.view"), this::openDetailsDialog),
                WorkforceGridColumns.RowAction.<TeamDto>of(VaadinIcon.EDIT,
                        I18n.t("team.card.edit"), this::openUpdateDialog)));
        return true;
    }

    @Override
    protected boolean matchesSearch(TeamDto team, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return contains(team.getCode(), query)
                || contains(team.getName(), query)
                || contains(team.getSite() == null ? null : team.getSite().getName(), query)
                || contains(team.getManager() == null ? null : team.getManager().getFullName(), query);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void openCreateDialog() {
        new TeamFormDialog(this, service, siteService, employeeService, projectService, null, this::refresh).open();
    }

    public void openUpdateDialog(TeamDto team) {
        new TeamFormDialog(this, service, siteService, employeeService, projectService, team, this::refresh).open();
    }

    public void openDetailsDialog(TeamDto team) {
        WorkforceEntityDetailsDialog.open(team.getName(), team,
                WorkforceEntityDetailsDialog.field("team.field.name", VaadinIcon.USERS, team.getName()),
                WorkforceEntityDetailsDialog.field("team.field.site", VaadinIcon.MAP_MARKER,
                        team.getSite() == null ? null : team.getSite().getName()),
                WorkforceEntityDetailsDialog.field("team.field.manager", VaadinIcon.USER,
                        team.getManager() == null ? null : team.getManager().getFullName()),
                WorkforceEntityDetailsDialog.field("team.member.title", VaadinIcon.USERS,
                        team.getMembers() == null ? null : team.getMembers().stream()
                                .map(member -> member.getEmployee() == null
                                        ? null : member.getEmployee().getFullName())
                                .filter(name -> name != null && !name.isBlank())
                                .collect(java.util.stream.Collectors.joining(", "))),
                WorkforceEntityDetailsDialog.field("team.field.homeProject", VaadinIcon.BUILDING,
                        projectName(team.getHomeProjectId())),
                WorkforceEntityDetailsDialog.active("team.field.active", VaadinIcon.CHECK, team.getActive()));
    }

    @Override
    protected String getTitleKey() {
        return "team.view.title";
    }

    @Override
    protected String getSubtitleKey() {
        return "team.view.subtitle";
    }

    @Override
    protected String getCreateButtonKey() {
        return "team.view.create.button";
    }

    @Override
    protected String getSearchPlaceholderKey() {
        return "team.view.search.placeholder";
    }

    @Override
    protected String getEmptyTitleKey() {
        return "team.view.empty.title";
    }

    @Override
    protected String getEmptyDescriptionKey() {
        return "team.view.empty.description";
    }

    @Override
    protected VaadinIcon getEmptyIcon() {
        return VaadinIcon.USERS;
    }

    @Override
    protected String getLoadErrorKey() {
        return "team.view.load.error";
    }

    @Override
    public String getPageTitle() {
        return I18n.t("team.view.title");
    }
}
