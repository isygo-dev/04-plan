package eu.isygoit.ui.plan.workforce.views.academic.employee;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.api.EmployeeFacadeServiceApi;
import eu.isygoit.dto.common.CriteriaFieldDto;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.EmployeeDto;
import eu.isygoit.dto.data.EmployeeMinDto;
import eu.isygoit.enums.IEnumEmployeeStatus;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.QualificationFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.plan.feign.workforce.SkillFeignService;
import eu.isygoit.plan.feign.workforce.TeamFeignService;
import eu.isygoit.ui.common.component.PhoneField;
import eu.isygoit.ui.common.filters.FilterBar;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.academic.employee.dialog.*;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceEnumTag;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PLAN Workforce — Gestion des employés (pagination côté serveur).
 * <p>
 * Metadata-driven filter bar: fields are read from
 * {@code service.getAnnotatedCriteria()}, and the appropriate control is
 * chosen per field by {@link FilterBar}. The single enum criterion
 * ({@code status}) is resolved through a per-field hint.
 */
@Slf4j
@SpringComponent
@RouteScope
@Route(value = "workforce/employees", layout = WorkforceMainLayout.class)
@PermitAll
public class EmployeeView extends AbstractPaginatedView<EmployeeMinDto> {

    private final java.util.Map<Long, byte[]> photoCache = WorkforceGridColumns.newPhotoCache();
    private final EmployeeFacadeServiceApi service;
    private final SiteFeignService siteService;
    private final SkillFeignService skillService;
    private final QualificationFeignService qualificationService;
    private final TeamFeignService teamService;

    @Autowired
    public EmployeeView(EmployeeFacadeServiceApi service, SiteFeignService siteService,
                        SkillFeignService skillService, QualificationFeignService qualificationService,
                        TeamFeignService teamService) {
        this.service = service;
        this.siteService = siteService;
        this.skillService = skillService;
        this.qualificationService = qualificationService;
        this.teamService = teamService;

        initPaginatedView();   // ← template method
    }

    // ══════════════════════════════════════════════════════════════
    //  Contract — fetch / render / filter / create
    // ══════════════════════════════════════════════════════════════

    @Override
    protected PaginatedResponseDto<EmployeeMinDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response != null ? response.getBody() : null;
    }

    /**
     * The backend's {@code /filter} endpoint returns the <em>full</em> DTO
     * ({@code PaginatedResponseDto<EmployeeDto>}), so we widen the return type
     * to {@code ? extends EmployeeMinDto}. {@link AbstractPaginatedView#loadPage}
     * copies the content into a {@code List<EmployeeMinDto>} for rendering.
     */
    @Override
    protected PaginatedResponseDto<? extends EmployeeMinDto> fetchFilteredPage(
            String criteria, int page, int size) {
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response != null ? response.getBody() : null;
    }

    /**
     * Loads the criteria metadata (field name → field type) used by the
     * metadata-driven {@link FilterBar}.
     *
     * <p><b>Ordering.</b> The backend returns the metadata as an ordered JSON
     * array (see {@code IMappedCrudFetchApi.getAnnotatedCriteria} and
     * {@code CriteriaHelper.getCriteriaData}). A JSON array's element order is
     * fixed by RFC 8259, so it survives any {@code ObjectMapper} configuration
     * (including {@code ORDER_MAP_ENTRIES_BY_KEYS}) and any Feign decoder.
     * The list is rebuilt here into a {@link LinkedHashMap} so {@link FilterBar}
     * — which expects a {@code Map} — iterates it in the exact order the backend
     * declared, with no risk of the order being silently lost on a re-wrap.
     *
     * @return ordered map of field name → field type simple name
     */
    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        try {
            var response = service.getAnnotatedCriteria();
            if (response != null && response.getBody() != null) {
                LinkedHashMap<String, String> ordered = new LinkedHashMap<>(response.getBody().size());
                for (CriteriaFieldDto field : response.getBody()) {
                    ordered.put(field.name(), field.type());
                }
                return ordered;
            }
        } catch (Exception e) {
            log.warn("Cannot load criteria metadata", e);
        }
        return new LinkedHashMap<>();
    }

    @Override
    protected Component renderItem(EmployeeMinDto item) {
        return new EmployeeCard(this, item, service, this::refresh);
    }

    /**
     * Table mode: the same page as the cards, one row per employee, row actions in a menu.
     */
    @Override
    protected boolean configureGrid(Grid<EmployeeMinDto> grid) {
        WorkforceGridColumns.photoColumn(grid, EmployeeMinDto::getFullName, EmployeeMinDto::getId, this::downloadPhoto, photoCache);
        grid.addColumn(EmployeeMinDto::getCode).setHeader(I18n.t("employee.field.code"))
                .setAutoWidth(true).setFlexGrow(0).setSortable(true);
        grid.addColumn(s -> s.getFirstName() + " " + s.getLastName()).setHeader(I18n.t("employee.field.name"))
                .setAutoWidth(true).setFlexGrow(1).setSortable(true);
        grid.addColumn(EmployeeMinDto::getEmail).setHeader(I18n.t("employee.field.email")).setAutoWidth(true);
        grid.addColumn(s -> PhoneField.forDisplay(s.getPhone())).setHeader(I18n.t("employee.field.phone")).setAutoWidth(true);
        grid.addColumn(EmployeeMinDto::getEntryDate)
                .setHeader(I18n.t("employee.field.entry.date"))
                .setAutoWidth(true).setFlexGrow(0).setSortable(true);
        grid.addColumn(employee -> employee.getSite() == null ? "" : employee.getSite().getName())
                .setHeader(I18n.t("employee.field.site")).setAutoWidth(true);
        grid.addComponentColumn(s -> s.getStatus() == null ? new com.vaadin.flow.component.html.Span()
                        : WorkforceEnumTag.of(s.getStatus(), "employee.status"))
                .setHeader(I18n.t("employee.field.status")).setAutoWidth(true).setFlexGrow(0);
        WorkforceGridColumns.actionsColumn(grid, List.of(
                WorkforceGridColumns.RowAction.<EmployeeMinDto>of(VaadinIcon.EYE, I18n.t("employee.card.view.tooltip"),
                        this::openDetailsDialog),
                WorkforceGridColumns.RowAction.<EmployeeMinDto>of(VaadinIcon.EDIT, I18n.t("employee.card.edit.tooltip"),
                        this::openUpdateDialog),
                WorkforceGridColumns.RowAction.<EmployeeMinDto>danger(VaadinIcon.TRASH,
                        I18n.t("employee.card.delete.tooltip"), this::deleteEmployee)));
        return true;
    }

    private byte[] downloadPhoto(Long id) {
        try {
            var response = service.downloadImage(id);
            if (response != null && response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody().getContentAsByteArray();
            }
        } catch (Exception e) {
            log.debug("No photo for employee {}", id, e);
        }
        return null;
    }

    @Override
    protected boolean matchesSearch(EmployeeMinDto s, String search) {
        if (search == null || search.isBlank()) return true;
        String lower = search.toLowerCase();
        return contains(s.getFirstName(), lower)
                || contains(s.getLastName(), lower)
                || contains(s.getEmail(), lower)
                || contains(s.getPhone(), lower)
                || contains(s.getCode(), lower);
    }

    private boolean contains(String value, String lower) {
        return value != null && value.toLowerCase().contains(lower);
    }

    @Override
    protected void openCreateDialog() {
        new CreateEmployeeDialog(this, service, siteService, skillService, qualificationService,
                teamService, this::refresh).open();
    }

    // ══════════════════════════════════════════════════════════════
    //  Optional hooks
    // ══════════════════════════════════════════════════════════════

    /**
     * Metadata-driven filter bar.
     * <p>
     * The single enum criterion ({@code status}, of type
     * {@code IEnumEmployeeStatus.Types}) is resolved through a per-field
     * hint. The hint-based form is used here for symmetry with
     * {@code ParentView}, where two enums share the same nested simple
     * name {@code "Types"} and per-field hints are the only reliable
     * disambiguation.
     */
    @Override
    protected Component buildAdditionalToolbar() {
        Map<String, String> criteria = fetchCriteriaMetadata();

        FilterBar bar = new FilterBar(
                criteria,
                List.of(),                                     // no simple-name registry
                Map.of(                                        // per-field enum hints
                        "status", IEnumEmployeeStatus.Types.class
                ));
        bar.setEnumLabelPrefix("status", "employee.status");
        bar.setOnApply(this::applyCriteria);
        bar.setOnClear(this::clearCriteria);
        return bar;
    }

    // ══════════════════════════════════════════════════════════════
    //  i18n keys
    // ══════════════════════════════════════════════════════════════

    @Override
    protected String getTitleKey() {
        return "employee.view.title";
    }

    @Override
    protected String getSubtitleKey() {
        return "employee.view.subtitle";
    }

    @Override
    protected String getCreateButtonKey() {
        return "employee.view.create.button";
    }

    @Override
    protected String getSearchPlaceholderKey() {
        return "employee.view.search.placeholder";
    }

    @Override
    protected String getEmptyTitleKey() {
        return "employee.view.empty.title";
    }

    @Override
    protected String getEmptyDescriptionKey() {
        return "employee.view.empty.description";
    }

    @Override
    protected VaadinIcon getEmptyIcon() {
        return VaadinIcon.USER;
    }

    @Override
    protected String getLoadErrorKey() {
        return "employee.view.load.error";
    }

    // ══════════════════════════════════════════════════════════════
    //  Page title
    // ══════════════════════════════════════════════════════════════

    @Override
    public String getPageTitle() {
        return I18n.t("employee.view.title");
    }

    // ══════════════════════════════════════════════════════════════
    //  Card action helpers (called by EmployeeCard)
    // ══════════════════════════════════════════════════════════════



    public void deleteEmployee(EmployeeMinDto dto) {
        new DeleteEmployeeDialog(this, service, dto, this::refresh).open();
    }

    public void openDetailsDialog(EmployeeMinDto dto) {
        new EmployeeDetailsViewDialog(fetchFull(dto), service).open();
    }



    public void openUpdateDialog(EmployeeMinDto dto) {
        new UpdateEmployeeDialog(this, service, siteService, skillService, qualificationService,
                teamService, fetchFull(dto), this::refresh).open();
    }


    private EmployeeDto fetchFull(EmployeeMinDto dto) {
        try {
            var response = service.findById(dto.getId());
            if (response != null && response.getBody() != null) {
                return response.getBody();
            }
        } catch (Exception e) {
            log.warn("Cannot load employee {} details", dto.getId(), e);
        }
        return EmployeeDto.builder()
                .id(dto.getId())
                .code(dto.getCode())
                .status(dto.getStatus())
                .firstName(dto.getFirstName())
                .lastName(dto.getLastName())
                .email(dto.getEmail())
                .phone(dto.getPhone())
                .imagePath(dto.getImagePath())
                .originalFileName(dto.getOriginalFileName())
                .build();
    }
}