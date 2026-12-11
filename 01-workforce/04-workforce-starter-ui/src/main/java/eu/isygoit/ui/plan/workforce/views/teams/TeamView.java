package eu.isygoit.ui.plan.workforce.views.teams;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.TeamDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.EmployeeFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.plan.feign.workforce.TeamFeignService;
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
@Route(value = "workforce/teams", layout = WorkforceMainLayout.class)
@PermitAll
public class TeamView extends AbstractPaginatedView<TeamDto> {

    private final TeamFeignService service;
    private final SiteFeignService siteService;
    private final EmployeeFeignService employeeService;

    @Autowired
    public TeamView(TeamFeignService service, SiteFeignService siteService, EmployeeFeignService employeeService) {
        this.service = service;
        this.siteService = siteService;
        this.employeeService = employeeService;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<TeamDto> fetchPage(int page, int size) {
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
        return new WorkforceEntityCard<>(this, team, TeamDto::getCode, TeamDto::getName,
                item -> List.of(
                        WorkforceEntityCard.detail(item.getSite() == null ? null : item.getSite().getName()),
                        WorkforceEntityCard.detail(item.getManager() == null ? null : item.getManager().getFullName()),
                        WorkforceEntityCard.detail(I18n.t("team.card.member.count",
                                Integer.toString(item.getMembers() == null ? 0 : item.getMembers().size())))),
                item -> List.of(new Button(I18n.t("team.card.edit"), VaadinIcon.EDIT.create(),
                        event -> openUpdateDialog(item))));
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
        grid.addColumn(team -> team.getMembers() == null ? 0 : team.getMembers().size())
                .setHeader(I18n.t("team.member.title")).setAutoWidth(true);
        WorkforceGridColumns.activeColumn(grid, I18n.t("team.field.active"), TeamDto::getActive);
        WorkforceGridColumns.actionsColumn(grid, List.of(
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
        new TeamFormDialog(this, service, siteService, employeeService, null, this::refresh).open();
    }

    public void openUpdateDialog(TeamDto team) {
        new TeamFormDialog(this, service, siteService, employeeService, team, this::refresh).open();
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
