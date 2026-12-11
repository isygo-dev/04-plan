package eu.isygoit.ui.plan.workforce.views.sites;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.common.view.AbstractPaginatedView;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCriteriaSupport;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceEntityCard;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Map;

@Slf4j
@SpringComponent
@RouteScope
@Route(value = "workforce/sites", layout = WorkforceMainLayout.class)
@PermitAll
public class SiteView extends AbstractPaginatedView<SiteDto> {

    private final SiteFeignService service;

    @Autowired
    public SiteView(SiteFeignService service) {
        this.service = service;
        initPaginatedView();
    }

    @Override
    protected PaginatedResponseDto<SiteDto> fetchPage(int page, int size) {
        var response = service.findAll(page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected PaginatedResponseDto<? extends SiteDto> fetchFilteredPage(String criteria, int page, int size) {
        var response = service.findAllFilteredByCriteria(criteria, page, size);
        return response == null ? null : response.getBody();
    }

    @Override
    protected Map<String, String> fetchCriteriaMetadata() {
        return WorkforceCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria);
    }

    @Override
    protected Component renderItem(SiteDto site) {
        return new WorkforceEntityCard<>(this, site, SiteDto::getCode, SiteDto::getName,
                item -> {
                    Span status = WorkforceEntityCard.detail(I18n.t(Boolean.TRUE.equals(item.getActive())
                            ? "site.status.active" : "site.status.inactive"));
                    status.addClassName("status-chip");
                    status.addClassName(Boolean.TRUE.equals(item.getActive())
                            ? "status-chip--success" : "status-chip--neutral");
                    return java.util.List.of(WorkforceEntityCard.detail(item.getTimezone()),
                            WorkforceEntityCard.detail(StringUtils.hasText(item.getAddress()) ? item.getAddress() : null),
                            status);
                },
                item -> {
                    Button edit = new Button(I18n.t("site.card.edit"), VaadinIcon.EDIT.create(),
                            event -> openUpdateDialog(item));
                    edit.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
                    Button toggle = new Button(
                            I18n.t(Boolean.TRUE.equals(item.getActive())
                                    ? "site.card.deactivate" : "site.card.activate"),
                            Boolean.TRUE.equals(item.getActive()) ? VaadinIcon.POWER_OFF.create() : VaadinIcon.CHECK.create(),
                            event -> toggleActive(item));
                    toggle.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
                    return java.util.List.of(edit, toggle);
                });
    }

    @Override
    protected boolean configureGrid(Grid<SiteDto> grid) {
        grid.addColumn(SiteDto::getCode)
                .setHeader(I18n.t("site.field.code"))
                .setAutoWidth(true).setFlexGrow(0).setSortable(true);
        grid.addColumn(SiteDto::getName)
                .setHeader(I18n.t("site.field.name"))
                .setAutoWidth(true).setFlexGrow(1).setSortable(true);
        grid.addColumn(SiteDto::getTimezone)
                .setHeader(I18n.t("site.field.timezone"))
                .setAutoWidth(true).setFlexGrow(1);
        grid.addColumn(site -> StringUtils.hasText(site.getAddress()) ? site.getAddress() : "—")
                .setHeader(I18n.t("site.field.address"))
                .setAutoWidth(true).setFlexGrow(1);
        WorkforceGridColumns.activeColumn(grid, I18n.t("site.field.active"), SiteDto::getActive);
        grid.addComponentColumn(site -> {
            boolean active = Boolean.TRUE.equals(site.getActive());
            Button edit = actionButton(VaadinIcon.EDIT, "site.card.edit",
                    () -> openUpdateDialog(site));
            Button toggle = actionButton(active ? VaadinIcon.POWER_OFF : VaadinIcon.CHECK,
                    active ? "site.card.deactivate" : "site.card.activate",
                    () -> toggleActive(site));
            HorizontalLayout actions = new HorizontalLayout(edit, toggle);
            actions.setSpacing(false);
            return actions;
        }).setHeader("").setAutoWidth(true).setFlexGrow(0);
        return true;
    }

    private Button actionButton(VaadinIcon icon, String labelKey, Runnable action) {
        String label = I18n.t(labelKey);
        Button button = new Button(icon.create());
        button.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
        button.addClassName("wams-action-btn");
        button.setTooltipText(label);
        button.setAriaLabel(label);
        button.addClickListener(event -> action.run());
        return button;
    }

    @Override
    protected boolean matchesSearch(SiteDto site, String search) {
        if (search == null || search.isBlank()) {
            return true;
        }
        String query = search.toLowerCase(Locale.ROOT);
        return contains(site.getCode(), query)
                || contains(site.getName(), query)
                || contains(site.getTimezone(), query)
                || contains(site.getAddress(), query);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void openCreateDialog() {
        new SiteFormDialog(this, service, null, this::refresh).open();
    }

    public void openUpdateDialog(SiteDto site) {
        new SiteFormDialog(this, service, site, this::refresh).open();
    }

    private void toggleActive(SiteDto site) {
        SiteDto update = SiteDto.builder()
                .id(site.getId())
                .code(site.getCode())
                .name(site.getName())
                .timezone(site.getTimezone())
                .address(site.getAddress())
                .active(!Boolean.TRUE.equals(site.getActive()))
                .build();
        try {
            ResponseEntity<SiteDto> response = service.update(site.getId(), update);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                throw new IllegalStateException(response == null
                        ? "No response from site service"
                        : "HTTP " + response.getStatusCode());
            }
            AppNotifications.success(I18n.t("site.dialog.active.updated"));
            refresh();
        } catch (Exception ex) {
            log.error("Failed to change active state for site {}", site.getId(), ex);
            AppNotifications.error(I18n.t("site.dialog.active.error", ex.getMessage()));
        }
    }

    @Override
    protected String getTitleKey() {
        return "site.view.title";
    }

    @Override
    protected String getSubtitleKey() {
        return "site.view.subtitle";
    }

    @Override
    protected String getCreateButtonKey() {
        return "site.view.create.button";
    }

    @Override
    protected String getSearchPlaceholderKey() {
        return "site.view.search.placeholder";
    }

    @Override
    protected String getEmptyTitleKey() {
        return "site.view.empty.title";
    }

    @Override
    protected String getEmptyDescriptionKey() {
        return "site.view.empty.description";
    }

    @Override
    protected VaadinIcon getEmptyIcon() {
        return VaadinIcon.MAP_MARKER;
    }

    @Override
    protected String getLoadErrorKey() {
        return "site.view.load.error";
    }

    @Override
    public String getPageTitle() {
        return I18n.t("site.view.title");
    }
}
