package eu.isygoit.ui.plan.aps.views.orders;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.ProductionOrderDto;
import eu.isygoit.enums.ProductionOrderStatus;
import eu.isygoit.enums.ProductionPriority;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.plan.feign.aps.ProductionOrderFeignService;
import eu.isygoit.plan.feign.aps.ProjectFeignService;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.aps.layout.ApsMainLayout;
import eu.isygoit.ui.plan.aps.views.common.ApsCriteriaSupport;
import eu.isygoit.ui.plan.aps.views.common.ApsGridColumns;
import eu.isygoit.ui.plan.aps.views.common.dialog.ApsEntityDetailsDialog;
import eu.isygoit.ui.plan.aps.views.orders.dialog.ProductionOrderFormDialog;
import jakarta.annotation.security.PermitAll;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Customer orders: quantity, due date and priority; the scheduler protects the most critical ones first.
 */
@SpringComponent
@RouteScope
@Route(value = "aps/production-orders", layout = ApsMainLayout.class)
@PermitAll
public class ProductionOrderView extends AbstractPaginatedView<ProductionOrderDto> {

    private final ProductionOrderFeignService service;
    private final ProjectFeignService projects;
    private final ProductionLineFeignService lines;

    @Autowired
    public ProductionOrderView(ProductionOrderFeignService service, ProjectFeignService projects,
                               ProductionLineFeignService lines) {
        this.service = service;
        this.projects = projects;
        this.lines = lines;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<ProductionOrderDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends ProductionOrderDto> fetchFilteredPage(String criteria, int page,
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
                Map.of("priority", ProductionPriority.class, "status", ProductionOrderStatus.class),
                Map.of("priority", "aps.priority", "status", "aps.order.status"),
                this::applyCriteria, this::clearCriteria);
    }

    @Override
    protected Component renderItem(ProductionOrderDto order) {
        return new ProductionOrderCard(this, order);
    }

    @Override
    protected boolean configureGrid(Grid<ProductionOrderDto> grid) {
        ApsGridColumns.textColumn(grid, I18n.t("aps.order.field.code"), ProductionOrderDto::getCode);
        ApsGridColumns.textColumn(grid, I18n.t("aps.order.field.reference"), ProductionOrderDto::getReference);
        ApsGridColumns.textColumn(grid, I18n.t("aps.order.field.project"),
                value -> value.getProject() == null ? "" : value.getProject().getName());
        ApsGridColumns.textColumn(grid, I18n.t("aps.order.field.line"),
                value -> value.getLine() == null ? "" : value.getLine().getName());
        ApsGridColumns.textColumn(grid, I18n.t("aps.order.field.quantity"), ProductionOrderDto::getQuantity);
        ApsGridColumns.textColumn(grid, I18n.t("aps.order.field.dueDate"),
                value -> ApsGridColumns.date(value.getDueDate()));
        ApsGridColumns.tagColumn(grid, I18n.t("aps.order.field.priority"), ProductionOrderDto::getPriority,
                "aps.priority");
        ApsGridColumns.tagColumn(grid, I18n.t("aps.order.field.status"), ProductionOrderDto::getStatus,
                "aps.order.status");
        ApsGridColumns.actionsColumn(grid, List.of(
                ApsGridColumns.RowAction.<ProductionOrderDto>of(VaadinIcon.EYE,
                        I18n.t("common.action.view"), this::openDetailsDialog),
                ApsGridColumns.RowAction.<ProductionOrderDto>of(
                        VaadinIcon.EDIT, I18n.t("aps.order.action.edit"), this::openUpdateDialog)));
        return true;
    }

    @Override
    protected boolean matchesSearch(ProductionOrderDto value, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return contains(value.getCode(), query) || contains(value.getReference(), query)
                || value.getProject() != null && contains(value.getProject().getName(), query)
                || value.getLine() != null && contains(value.getLine().getName(), query);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void openCreateDialog() {
        new ProductionOrderFormDialog(this, service, projects, lines, null, this::refresh).open();
    }

    public void openUpdateDialog(ProductionOrderDto value) {
        new ProductionOrderFormDialog(this, service, projects, lines, value, this::refresh).open();
    }

    public void openDetailsDialog(ProductionOrderDto value) {
        ApsEntityDetailsDialog.open(value.getReference(), value,
                ApsEntityDetailsDialog.field("aps.order.field.code", VaadinIcon.CODE, value.getCode()),
                ApsEntityDetailsDialog.field("aps.order.field.reference", VaadinIcon.FILE_TEXT,
                        value.getReference()),
                ApsEntityDetailsDialog.field("aps.order.field.project", VaadinIcon.BUILDING,
                        value.getProject() == null ? null : value.getProject().getName()),
                ApsEntityDetailsDialog.field("aps.order.field.line", VaadinIcon.COG,
                        value.getLine() == null ? null : value.getLine().getName()),
                ApsEntityDetailsDialog.field("aps.order.field.quantity", VaadinIcon.COG, value.getQuantity()),
                ApsEntityDetailsDialog.field("aps.order.field.dueDate", VaadinIcon.CALENDAR, value.getDueDate()),
                ApsEntityDetailsDialog.enumeration("aps.order.field.priority", VaadinIcon.FLAG,
                        value.getPriority(), "aps.priority."),
                ApsEntityDetailsDialog.bool("aps.order.field.splitAllowed", VaadinIcon.EXCHANGE,
                        value.getSplitAllowed()),
                ApsEntityDetailsDialog.field("aps.order.field.minLotSize", VaadinIcon.COG, value.getMinLotSize()),
                ApsEntityDetailsDialog.enumeration("aps.order.field.status", VaadinIcon.INFO_CIRCLE,
                        value.getStatus(), "aps.order.status."),
                ApsEntityDetailsDialog.active("aps.order.field.active", VaadinIcon.CHECK, value.getActive()));
    }

    @Override protected String getTitleKey() { return "aps.order.view.title"; }
    @Override protected String getSubtitleKey() { return "aps.order.view.subtitle"; }
    @Override protected String getCreateButtonKey() { return "aps.order.view.create"; }
    @Override protected String getSearchPlaceholderKey() { return "aps.order.view.search"; }
    @Override protected String getEmptyTitleKey() { return "aps.order.view.empty.title"; }
    @Override protected String getEmptyDescriptionKey() { return "aps.order.view.empty.description"; }
    @Override protected VaadinIcon getEmptyIcon() { return VaadinIcon.CLIPBOARD_TEXT; }
    @Override protected String getLoadErrorKey() { return "aps.order.view.load.error"; }
    @Override public String getPageTitle() { return I18n.t("aps.order.view.title"); }
}
