package eu.isygoit.ui.plan.workforce.views.skills;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.SkillDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.plan.workforce.views.common.dialog.WorkforceEntityDetailsDialog;
import eu.isygoit.plan.feign.workforce.SkillFeignService;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import eu.isygoit.ui.plan.workforce.views.skills.dialog.SkillFormDialog;
import jakarta.annotation.security.PermitAll;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@SpringComponent
@RouteScope
@Route(value = "workforce/skills", layout = WorkforceMainLayout.class)
@PermitAll
public class SkillView extends AbstractPaginatedView<SkillDto> {

    private final SkillFeignService service;

    @Autowired
    public SkillView(SkillFeignService service) {
        this.service = service;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<SkillDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends SkillDto> fetchFilteredPage(String criteria, int page, int size) {
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return WorkforceCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria);
    }

    @Override
    protected Component renderItem(SkillDto skill) {
        return new SkillCard(this, skill);
    }

    @Override
    protected boolean configureGrid(Grid<SkillDto> grid) {
        grid.addColumn(SkillDto::getCode).setHeader(I18n.t("skill.field.code"))
                .setAutoWidth(true).setFlexGrow(0).setSortable(true);
        grid.addColumn(SkillDto::getName).setHeader(I18n.t("skill.field.name"))
                .setAutoWidth(true).setFlexGrow(1).setSortable(true);
        grid.addColumn(skill -> skill.getCategory() == null ? "" : skill.getCategory())
                .setHeader(I18n.t("skill.field.category")).setAutoWidth(true);
        WorkforceGridColumns.activeColumn(grid, I18n.t("skill.field.active"), SkillDto::getActive);
        WorkforceGridColumns.actionsColumn(grid, List.of(
                WorkforceGridColumns.RowAction.<SkillDto>of(VaadinIcon.EYE,
                        I18n.t("common.action.view"), this::openDetailsDialog),
                WorkforceGridColumns.RowAction.<SkillDto>of(VaadinIcon.EDIT,
                        I18n.t("skill.card.edit"), this::openUpdateDialog)));
        return true;
    }

    @Override
    protected boolean matchesSearch(SkillDto skill, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return contains(skill.getCode(), query) || contains(skill.getName(), query)
                || contains(skill.getCategory(), query);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void openCreateDialog() {
        new SkillFormDialog(this, service, null, this::refresh).open();
    }

    public void openUpdateDialog(SkillDto skill) {
        new SkillFormDialog(this, service, skill, this::refresh).open();
    }

    public void openDetailsDialog(SkillDto skill) {
        WorkforceEntityDetailsDialog.open(skill.getName(), skill,
                WorkforceEntityDetailsDialog.field("skill.field.code", VaadinIcon.CODE, skill.getCode()),
                WorkforceEntityDetailsDialog.field("skill.field.name", VaadinIcon.STAR, skill.getName()),
                WorkforceEntityDetailsDialog.field("skill.field.category", VaadinIcon.TAGS, skill.getCategory()),
                WorkforceEntityDetailsDialog.active("skill.field.active", VaadinIcon.CHECK, skill.getActive()));
    }

    @Override
    protected String getTitleKey() {
        return "skill.view.title";
    }

    @Override
    protected String getSubtitleKey() {
        return "skill.view.subtitle";
    }

    @Override
    protected String getCreateButtonKey() {
        return "skill.view.create.button";
    }

    @Override
    protected String getSearchPlaceholderKey() {
        return "skill.view.search.placeholder";
    }

    @Override
    protected String getEmptyTitleKey() {
        return "skill.view.empty.title";
    }

    @Override
    protected String getEmptyDescriptionKey() {
        return "skill.view.empty.description";
    }

    @Override
    protected VaadinIcon getEmptyIcon() {
        return VaadinIcon.LIGHTBULB;
    }

    @Override
    protected String getLoadErrorKey() {
        return "skill.view.load.error";
    }

    @Override
    public String getPageTitle() {
        return I18n.t("skill.view.title");
    }
}
