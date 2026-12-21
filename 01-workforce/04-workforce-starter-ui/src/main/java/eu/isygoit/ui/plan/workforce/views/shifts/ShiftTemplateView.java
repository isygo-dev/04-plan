package eu.isygoit.ui.plan.workforce.views.shifts;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.ShiftTemplateDto;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.plan.workforce.views.common.dialog.WorkforceEntityDetailsDialog;
import eu.isygoit.plan.feign.workforce.ShiftTemplateFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import eu.isygoit.ui.plan.workforce.views.shifts.dialog.ShiftTemplateFormDialog;
import jakarta.annotation.security.PermitAll;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@SpringComponent
@RouteScope
@Route(value = "workforce/shift-templates", layout = WorkforceMainLayout.class)
@PermitAll
public class ShiftTemplateView extends AbstractPaginatedView<ShiftTemplateDto> {
    private final ShiftTemplateFeignService service;
    private final SiteFeignService sites;

    @Autowired
    public ShiftTemplateView(ShiftTemplateFeignService service, SiteFeignService sites) {
        this.service = service;
        this.sites = sites;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<ShiftTemplateDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends ShiftTemplateDto> fetchFilteredPage(
            String criteria, int page, int size) {
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return WorkforceCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria);
    }

    @Override
    protected Component renderItem(ShiftTemplateDto shift) {
        return new ShiftTemplateCard(this, shift);
    }

    @Override
    protected boolean configureGrid(Grid<ShiftTemplateDto> grid) {
        grid.addColumn(ShiftTemplateDto::getName).setHeader(I18n.t("shiftTemplate.field.name")).setAutoWidth(true);
        grid.addColumn(shift -> shift.getSite() == null ? "" : shift.getSite().getName())
                .setHeader(I18n.t("shiftTemplate.field.site")).setAutoWidth(true);
        grid.addColumn(shift -> I18n.t("shiftTemplate.category." + shift.getCategory().name().toLowerCase(Locale.ROOT)))
                .setHeader(I18n.t("shiftTemplate.field.category")).setAutoWidth(true);
        grid.addColumn(shift -> shift.getStartTime() + " – " + shift.getEndTime())
                .setHeader(I18n.t("shiftTemplate.field.hours")).setAutoWidth(true);
        grid.addColumn(ShiftTemplateDto::getNetDurationMinutes)
                .setHeader(I18n.t("shiftTemplate.field.netDuration")).setAutoWidth(true);
        WorkforceGridColumns.activeColumn(grid, I18n.t("shiftTemplate.field.active"), ShiftTemplateDto::getActive);
        WorkforceGridColumns.actionsColumn(grid, List.of(
                WorkforceGridColumns.RowAction.<ShiftTemplateDto>of(VaadinIcon.EYE,
                        I18n.t("common.action.view"), this::openDetailsDialog),
                WorkforceGridColumns.RowAction.<ShiftTemplateDto>of(
                        VaadinIcon.EDIT, I18n.t("shiftTemplate.action.edit"), this::openUpdateDialog)));
        return true;
    }

    @Override
    protected boolean matchesSearch(ShiftTemplateDto shift, String search) {
        String query = search == null ? "" : search.toLowerCase(Locale.ROOT);
        return query.isBlank() || shift.getName().toLowerCase(Locale.ROOT).contains(query)
                || (shift.getSite() != null && shift.getSite().getName().toLowerCase(Locale.ROOT).contains(query));
    }

    @Override
    protected void openCreateDialog() {
        new ShiftTemplateFormDialog(this, service, sites, null, this::refresh).open();
    }

    public void openUpdateDialog(ShiftTemplateDto shift) {
        new ShiftTemplateFormDialog(this, service, sites, shift, this::refresh).open();
    }

    public void openDetailsDialog(ShiftTemplateDto shift) {
        WorkforceEntityDetailsDialog.open(shift.getName(), shift,
                WorkforceEntityDetailsDialog.field("shiftTemplate.field.name", VaadinIcon.CLOCK, shift.getName()),
                WorkforceEntityDetailsDialog.field("shiftTemplate.field.site", VaadinIcon.MAP_MARKER,
                        shift.getSite() == null ? null : shift.getSite().getName()),
                WorkforceEntityDetailsDialog.field("shiftTemplate.field.category", VaadinIcon.TAGS,
                        shift.getCategory()),
                WorkforceEntityDetailsDialog.field("shiftTemplate.field.start", VaadinIcon.CLOCK, shift.getStartTime()),
                WorkforceEntityDetailsDialog.field("shiftTemplate.field.end", VaadinIcon.CLOCK, shift.getEndTime()),
                WorkforceEntityDetailsDialog.field("shiftTemplate.field.pause", VaadinIcon.HOURGLASS,
                        shift.getPauseMinutes()),
                WorkforceEntityDetailsDialog.field("shiftTemplate.field.netDuration", VaadinIcon.CLOCK,
                        shift.getNetDurationMinutes()),
                WorkforceEntityDetailsDialog.field("shiftTemplate.field.breaks", VaadinIcon.CLOCK,
                        shift.getBreaks() == null ? null : shift.getBreaks().stream()
                                .map(value -> value.getStartTime() + "–" + value.getEndTime())
                                .collect(java.util.stream.Collectors.joining(", "))),
                WorkforceEntityDetailsDialog.active("shiftTemplate.field.active", VaadinIcon.CHECK, shift.getActive()));
    }

    @Override protected String getTitleKey() { return "shiftTemplate.view.title"; }
    @Override protected String getSubtitleKey() { return "shiftTemplate.view.subtitle"; }
    @Override protected String getCreateButtonKey() { return "shiftTemplate.view.create"; }
    @Override protected String getSearchPlaceholderKey() { return "shiftTemplate.view.search"; }
    @Override protected String getEmptyTitleKey() { return "shiftTemplate.view.empty.title"; }
    @Override protected String getEmptyDescriptionKey() { return "shiftTemplate.view.empty.description"; }
    @Override protected VaadinIcon getEmptyIcon() { return VaadinIcon.CLOCK; }
    @Override protected String getLoadErrorKey() { return "shiftTemplate.view.load.error"; }
    @Override public String getPageTitle() { return I18n.t("shiftTemplate.view.title"); }
}
