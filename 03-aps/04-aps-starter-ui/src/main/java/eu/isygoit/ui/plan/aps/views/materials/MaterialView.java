package eu.isygoit.ui.plan.aps.views.materials;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.MaterialDeliveryDto;
import eu.isygoit.dto.data.MaterialDto;
import eu.isygoit.enums.MaterialDeliveryStatus;
import eu.isygoit.enums.MaterialKind;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.MaterialDeliveryFeignService;
import eu.isygoit.plan.feign.aps.MaterialFeignService;
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.plan.feign.workforce.ShiftTemplateFeignService;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.aps.layout.ApsMainLayout;
import eu.isygoit.ui.plan.aps.views.common.ApsCriteriaSupport;
import eu.isygoit.ui.plan.aps.views.common.ApsGridColumns;
import eu.isygoit.ui.plan.aps.views.common.ServiceErrors;
import eu.isygoit.ui.plan.aps.views.common.dialog.ApsEntityDetailsDialog;
import eu.isygoit.ui.plan.aps.views.materials.dialog.MaterialFormDialog;
import jakarta.annotation.security.PermitAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@SpringComponent
@RouteScope
@Route(value = "aps/materials", layout = ApsMainLayout.class)
@PermitAll
@Slf4j
public class MaterialView extends AbstractPaginatedView<MaterialDto> {

    private final MaterialFeignService service;
    private final MaterialDeliveryFeignService deliveries;
    private final ProductionLineFeignService lines;
    private final SiteFeignService sites;
    private final ShiftTemplateFeignService shifts;
    private List<MaterialDeliveryDto> deliveryItems = List.of();

    @Autowired
    public MaterialView(MaterialFeignService service, MaterialDeliveryFeignService deliveries,
                        ProductionLineFeignService lines, SiteFeignService sites,
                        ShiftTemplateFeignService shifts) {
        this.service = service;
        this.deliveries = deliveries;
        this.lines = lines;
        this.sites = sites;
        this.shifts = shifts;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<MaterialDto> fetchPage(int page, int size) {
        refreshDeliveries();
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends MaterialDto> fetchFilteredPage(String criteria, int page, int size) {
        refreshDeliveries();
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    private void refreshDeliveries() {
        try {
            ResponseEntity<List<MaterialDeliveryDto>> response = deliveries.findAllList();
            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("No material-delivery response");
            }
            deliveryItems = response.getBody();
        } catch (Exception exception) {
            log.error("Failed to load material deliveries for the materials view", exception);
            deliveryItems = List.of();
            AppNotifications.error(I18n.t("aps.material.delivery.load.error",
                    ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails"))));
        }
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return ApsCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria);
    }

    @Override
    protected Component buildAdditionalToolbar() {
        return ApsCriteriaSupport.createFilterBar(fetchCriteriaMetadata(),
                Map.of("kind", MaterialKind.class),
                Map.of("kind", "aps.material.kind"),
                this::applyCriteria, this::clearCriteria);
    }

    @Override
    protected Component renderItem(MaterialDto material) {
        return new MaterialCard(this, material, nextDelivery(material));
    }

    @Override
    protected boolean configureGrid(Grid<MaterialDto> grid) {
        ApsGridColumns.textColumn(grid, I18n.t("aps.material.field.code"), MaterialDto::getCode);
        ApsGridColumns.textColumn(grid, I18n.t("aps.material.field.name"), MaterialDto::getName);
        ApsGridColumns.tagColumn(grid, I18n.t("aps.material.field.kind"), MaterialDto::getKind, "aps.material.kind");
        ApsGridColumns.textColumn(grid, I18n.t("aps.material.field.site"), MaterialDto::getSiteName);
        ApsGridColumns.textColumn(grid, I18n.t("aps.material.field.stock"), this::stockLabel);
        ApsGridColumns.activeColumn(grid, I18n.t("aps.material.field.active"), MaterialDto::getActive);
        ApsGridColumns.actionsColumn(grid, List.of(
                ApsGridColumns.RowAction.<MaterialDto>of(VaadinIcon.EYE, I18n.t("common.action.view"),
                        this::openDetailsDialog),
                ApsGridColumns.RowAction.<MaterialDto>of(VaadinIcon.EDIT, I18n.t("aps.material.action.edit"),
                        this::openUpdateDialog)));
        return true;
    }

    @Override
    protected boolean matchesSearch(MaterialDto value, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return contains(value.getCode(), query) || contains(value.getName(), query)
                || contains(value.getSiteName(), query);
    }

    private static boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private String stockLabel(MaterialDto value) {
        return I18n.t("aps.material.card.stock",
                value.getInitialStock() == null ? BigDecimal.ZERO : value.getInitialStock(), value.getUnit(),
                value.getMinStock() == null ? "—" : value.getMinStock(),
                value.getMaxStock() == null ? "—" : value.getMaxStock());
    }

    MaterialDeliveryDto nextDelivery(MaterialDto material) {
        LocalDate today = LocalDate.now();
        return deliveryItems.stream()
                .filter(value -> value.getMaterialId() != null && value.getMaterialId().equals(material.getId()))
                .filter(value -> value.getStatus() != MaterialDeliveryStatus.RECEIVED
                        && value.getDeliveryDate() != null && !value.getDeliveryDate().isBefore(today))
                .min(java.util.Comparator.comparing(MaterialDeliveryDto::getDeliveryDate))
                .orElse(null);
    }

    @Override
    protected void openCreateDialog() {
        new MaterialFormDialog(this, service, deliveries, sites, lines, shifts, null, this::refresh).open();
    }

    void openUpdateDialog(MaterialDto material) {
        new MaterialFormDialog(this, service, deliveries, sites, lines, shifts, material, this::refresh).open();
    }

    void openDetailsDialog(MaterialDto material) {
        ApsEntityDetailsDialog.open(material.getName(), material,
                ApsEntityDetailsDialog.field("aps.material.field.code", VaadinIcon.CODE, material.getCode()),
                ApsEntityDetailsDialog.field("aps.material.field.site", VaadinIcon.MAP_MARKER,
                        material.getSiteName()),
                ApsEntityDetailsDialog.enumeration("aps.material.field.kind", VaadinIcon.CUBES,
                        material.getKind(), "aps.material.kind."),
                ApsEntityDetailsDialog.field("aps.material.field.unit", VaadinIcon.COG, material.getUnit()),
                ApsEntityDetailsDialog.field("aps.material.field.initialStock", VaadinIcon.BAR_CHART,
                        material.getInitialStock()),
                ApsEntityDetailsDialog.field("aps.material.field.minStock", VaadinIcon.ARROW_DOWN,
                        material.getMinStock()),
                ApsEntityDetailsDialog.field("aps.material.field.maxStock", VaadinIcon.ARROW_UP,
                        material.getMaxStock()),
                ApsEntityDetailsDialog.field("aps.material.field.lossPercent", VaadinIcon.BAR_CHART,
                        material.getLossPercent()),
                ApsEntityDetailsDialog.active("aps.material.field.active", VaadinIcon.CHECK, material.getActive()));
    }

    @Override protected String getTitleKey() { return "aps.material.view.title"; }
    @Override protected String getSubtitleKey() { return "aps.material.view.subtitle"; }
    @Override protected String getCreateButtonKey() { return "aps.material.view.create"; }
    @Override protected String getSearchPlaceholderKey() { return "aps.material.view.search"; }
    @Override protected String getEmptyTitleKey() { return "aps.material.view.empty.title"; }
    @Override protected String getEmptyDescriptionKey() { return "aps.material.view.empty.description"; }
    @Override protected VaadinIcon getEmptyIcon() { return VaadinIcon.CUBES; }
    @Override protected String getLoadErrorKey() { return "aps.material.view.load.error"; }
    @Override public String getPageTitle() { return I18n.t("aps.material.view.title"); }
}
