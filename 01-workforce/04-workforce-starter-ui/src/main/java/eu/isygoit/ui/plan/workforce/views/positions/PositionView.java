package eu.isygoit.ui.plan.workforce.views.positions;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.PositionDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.PositionFeignService;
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
@Route(value = "workforce/positions", layout = WorkforceMainLayout.class)
@PermitAll
public class PositionView extends AbstractPaginatedView<PositionDto> {

    private final PositionFeignService service;
    private final SiteFeignService siteService;
    private final SkillFeignService skillService;

    @Autowired
    public PositionView(PositionFeignService service, SiteFeignService siteService, SkillFeignService skillService) {
        this.service = service;
        this.siteService = siteService;
        this.skillService = skillService;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<PositionDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends PositionDto> fetchFilteredPage(String criteria, int page, int size) {
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return WorkforceCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria);
    }

    @Override
    protected Component renderItem(PositionDto position) {
        return new WorkforceEntityCard<>(this, position, PositionDto::getCode, PositionDto::getName,
                item -> List.of(
                        WorkforceEntityCard.detail(item.getSite() == null ? null : item.getSite().getName()),
                        WorkforceEntityCard.detail(I18n.t("position.card.details",
                                Integer.toString(item.getRequiredSkills() == null ? 0 : item.getRequiredSkills().size()),
                                Boolean.TRUE.equals(item.getActive())
                                        ? I18n.t("common.status.active") : I18n.t("common.status.inactive")))),
                item -> List.of(new Button(I18n.t("position.card.edit"), VaadinIcon.EDIT.create(),
                        event -> openUpdateDialog(item))));
    }

    @Override
    protected boolean configureGrid(Grid<PositionDto> grid) {
        grid.addColumn(PositionDto::getCode).setHeader(I18n.t("position.field.code"))
                .setAutoWidth(true).setFlexGrow(0).setSortable(true);
        grid.addColumn(PositionDto::getName).setHeader(I18n.t("position.field.name"))
                .setAutoWidth(true).setFlexGrow(1).setSortable(true);
        grid.addColumn(position -> position.getSite() == null ? "" : position.getSite().getName())
                .setHeader(I18n.t("position.field.site")).setAutoWidth(true);
        grid.addColumn(position -> position.getRequiredSkills() == null ? 0 : position.getRequiredSkills().size())
                .setHeader(I18n.t("position.field.skills")).setAutoWidth(true);
        WorkforceGridColumns.activeColumn(grid, I18n.t("position.field.active"), PositionDto::getActive);
        WorkforceGridColumns.actionsColumn(grid, List.of(
                WorkforceGridColumns.RowAction.<PositionDto>of(VaadinIcon.EDIT,
                        I18n.t("position.card.edit"), this::openUpdateDialog)));
        return true;
    }

    @Override
    protected boolean matchesSearch(PositionDto position, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return contains(position.getCode(), query)
                || contains(position.getName(), query)
                || contains(position.getSite() == null ? null : position.getSite().getName(), query);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void openCreateDialog() {
        new PositionFormDialog(this, service, siteService, skillService, null, this::refresh).open();
    }

    public void openUpdateDialog(PositionDto position) {
        new PositionFormDialog(this, service, siteService, skillService, position, this::refresh).open();
    }

    @Override
    protected String getTitleKey() {
        return "position.view.title";
    }

    @Override
    protected String getSubtitleKey() {
        return "position.view.subtitle";
    }

    @Override
    protected String getCreateButtonKey() {
        return "position.view.create.button";
    }

    @Override
    protected String getSearchPlaceholderKey() {
        return "position.view.search.placeholder";
    }

    @Override
    protected String getEmptyTitleKey() {
        return "position.view.empty.title";
    }

    @Override
    protected String getEmptyDescriptionKey() {
        return "position.view.empty.description";
    }

    @Override
    protected VaadinIcon getEmptyIcon() {
        return VaadinIcon.TOOLS;
    }

    @Override
    protected String getLoadErrorKey() {
        return "position.view.load.error";
    }

    @Override
    public String getPageTitle() {
        return I18n.t("position.view.title");
    }
}
