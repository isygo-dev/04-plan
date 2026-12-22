package eu.isygoit.ui.plan.workforce.views.machines;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.MachineDto;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.plan.workforce.views.common.dialog.WorkforceEntityDetailsDialog;
import eu.isygoit.plan.feign.workforce.MachineFeignService;
import eu.isygoit.plan.feign.workforce.MachineUnavailabilityFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import eu.isygoit.ui.plan.workforce.views.machines.dialog.MachineFormDialog;
import jakarta.annotation.security.PermitAll;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@SpringComponent
@RouteScope
@Route(value = "workforce/machines", layout = WorkforceMainLayout.class)
@PermitAll
public class MachineView extends AbstractPaginatedView<MachineDto> {
    private final MachineFeignService service;
    private final SiteFeignService sites;
    private final MachineUnavailabilityFeignService unavailabilities;

    @Autowired
    public MachineView(MachineFeignService service, SiteFeignService sites,
                       MachineUnavailabilityFeignService unavailabilities) {
        this.service = service;
        this.sites = sites;
        this.unavailabilities = unavailabilities;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<MachineDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends MachineDto> fetchFilteredPage(String criteria, int page, int size) {
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return WorkforceCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria);
    }

    @Override
    protected Component renderItem(MachineDto machine) {
        return new MachineCard(this, machine);
    }

    @Override
    protected boolean configureGrid(Grid<MachineDto> grid) {
        grid.addColumn(value -> value.getCode() == null ? "" : value.getCode())
                .setHeader(I18n.t("machine.field.code")).setAutoWidth(true);
        grid.addColumn(MachineDto::getName).setHeader(I18n.t("machine.field.name")).setAutoWidth(true);
        grid.addColumn(value -> value.getCategory() == null ? "" : value.getCategory())
                .setHeader(I18n.t("machine.field.category")).setAutoWidth(true);
        grid.addColumn(value -> value.getSite() == null ? "" : value.getSite().getName())
                .setHeader(I18n.t("machine.field.site")).setAutoWidth(true);
        WorkforceGridColumns.activeColumn(grid, I18n.t("machine.field.active"), MachineDto::getActive);
        WorkforceGridColumns.actionsColumn(grid, List.of(
                WorkforceGridColumns.RowAction.<MachineDto>of(VaadinIcon.EYE,
                        I18n.t("common.action.view"), this::openDetailsDialog),
                WorkforceGridColumns.RowAction.<MachineDto>of(
                        VaadinIcon.EDIT, I18n.t("machine.action.edit"), this::openUpdateDialog)));
        return true;
    }

    @Override
    protected boolean matchesSearch(MachineDto value, String search) {
        if (search == null || search.isBlank()) return true;
        String query = search.toLowerCase(Locale.ROOT);
        return contains(value.getCode(), query) || contains(value.getName(), query) || contains(value.getCategory(), query)
                || value.getSite() != null && contains(value.getSite().getName(), query);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void openCreateDialog() {
        new MachineFormDialog(this, service, sites, null, this::refresh).open();
    }

    public void openUpdateDialog(MachineDto value) {
        new MachineFormDialog(this, service, sites, value, this::refresh).open();
    }

    public void openDetailsDialog(MachineDto value) {
        WorkforceEntityDetailsDialog.open(value.getName(), value,
                WorkforceEntityDetailsDialog.field("machine.field.code", VaadinIcon.CODE, value.getCode()),
                WorkforceEntityDetailsDialog.field("machine.field.name", VaadinIcon.COG, value.getName()),
                WorkforceEntityDetailsDialog.field("machine.field.category", VaadinIcon.TAGS, value.getCategory()),
                WorkforceEntityDetailsDialog.field("machine.field.site", VaadinIcon.MAP_MARKER,
                        value.getSite() == null ? null : value.getSite().getName()),
                WorkforceEntityDetailsDialog.field("machine.field.capacity", VaadinIcon.COG, value.getCapacity()),
                WorkforceEntityDetailsDialog.active("machine.field.active", VaadinIcon.CHECK, value.getActive()));
    }

    public void openQuickBreakdown(MachineDto machine) {
        if (machine == null || machine.getId() == null) {
            return;
        }
        new MachineUnavailabilityDialog(unavailabilities, service, null, this::refresh, machine).open();
    }

    @Override protected String getTitleKey() { return "machine.view.title"; }
    @Override protected String getSubtitleKey() { return "machine.view.subtitle"; }
    @Override protected String getCreateButtonKey() { return "machine.view.create"; }
    @Override protected String getSearchPlaceholderKey() { return "machine.view.search"; }
    @Override protected String getEmptyTitleKey() { return "machine.view.empty.title"; }
    @Override protected String getEmptyDescriptionKey() { return "machine.view.empty.description"; }
    @Override protected VaadinIcon getEmptyIcon() { return VaadinIcon.COG; }
    @Override protected String getLoadErrorKey() { return "machine.view.load.error"; }
    @Override public String getPageTitle() { return I18n.t("machine.view.title"); }
}
