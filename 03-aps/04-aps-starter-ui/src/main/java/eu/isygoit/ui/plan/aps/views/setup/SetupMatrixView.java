package eu.isygoit.ui.plan.aps.views.setup;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.SetupMatrixEntryDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.plan.feign.aps.SetupMatrixEntryFeignService;
import eu.isygoit.plan.feign.workforce.SiteFeignService;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.common.filters.FilterBar;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.aps.layout.ApsMainLayout;
import eu.isygoit.ui.plan.aps.views.common.ApsCriteriaSupport;
import eu.isygoit.ui.plan.aps.views.common.ApsFieldHelp;
import eu.isygoit.ui.plan.aps.views.common.ApsGridColumns;
import eu.isygoit.ui.plan.aps.views.common.ServiceErrors;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Slf4j
@SpringComponent
@RouteScope
@Route(value = "aps/setup-matrix", layout = ApsMainLayout.class)
@PermitAll
public class SetupMatrixView extends Div {

    private record SetupMatrixRow(String fromClass, Map<String, Integer> minutesByToClass) {
    }

    private final SetupMatrixEntryFeignService service;
    private final ProductionLineFeignService lines;
    private final SiteFeignService sites;
    private final ComboBox<SiteDto> site = new ComboBox<>();
    private final Grid<SetupMatrixRow> matrix = new Grid<>(SetupMatrixRow.class, false);
    private final Grid<SetupMatrixEntryDto> grid = new Grid<>(SetupMatrixEntryDto.class, false);
    private String criteria = "";

    public SetupMatrixView(SetupMatrixEntryFeignService service, ProductionLineFeignService lines,
                           SiteFeignService sites) {
        this.service = service;
        this.lines = lines;
        this.sites = sites;
        addClassName("management-view");
        Button create = new Button(I18n.t("aps.setupMatrix.action.create"),
                VaadinIcon.PLUS.create(), event -> createEntry());
        create.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button refresh = new Button(I18n.t("aps.setupMatrix.action.refresh"), VaadinIcon.REFRESH.create(),
                event -> refresh());
        add(new PageHeader("plan.aps.nav.setup-matrix", "aps.setupMatrix.view.subtitle")
                .withAction(new Div(create, refresh,
                        ApsFieldHelp.of(new Span(), I18n.t("aps.setupMatrix.help")))));

        site.setLabel(I18n.t("aps.setupMatrix.field.site"));
        site.setItemLabelGenerator(value -> value.getCode() + " — " + value.getName());
        site.setClearButtonVisible(true);
        site.addValueChangeListener(event -> refresh());
        ApsGridColumns.textColumn(grid, I18n.t("aps.setupMatrix.field.from"), SetupMatrixEntryDto::getFromClass);
        ApsGridColumns.textColumn(grid, I18n.t("aps.setupMatrix.field.to"), SetupMatrixEntryDto::getToClass);
        ApsGridColumns.textColumn(grid, I18n.t("aps.setupMatrix.field.minutes"),
                SetupMatrixEntryDto::getSetupMinutes);
        grid.addComponentColumn(this::actions).setHeader(I18n.t("aps.setupMatrix.field.actions"));
        grid.setWidthFull();
        ApsGridColumns.textColumn(matrix, I18n.t("aps.setupMatrix.field.from"), SetupMatrixRow::fromClass);
        matrix.setWidthFull();
        FilterBar filterBar = ApsCriteriaSupport.createFilterBar(
                ApsCriteriaSupport.fetchMetadata(service::getAnnotatedCriteria),
                Map.of(), Map.of(), this::applyCriteria, this::clearCriteria);
        if (filterBar == null) {
            add(site, matrix, grid);
        } else {
            add(site, filterBar, matrix, grid);
        }
        loadSites();
    }

    private void loadSites() {
        try {
            ResponseEntity<PaginatedResponseDto<SiteDto>> response = sites.findAllFull(0, 1000);
            PaginatedResponseDto<SiteDto> page = response == null ? null : response.getBody();
            if (response == null || !response.getStatusCode().is2xxSuccessful()
                    || page == null || page.getContent() == null) {
                throw new IllegalStateException("Workforce returned no site list.");
            }
            List<SiteDto> active = page.getContent().stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive())).toList();
            site.setItems(active);
            if (active.size() == 1) {
                site.setValue(active.get(0));
            }
        } catch (RuntimeException exception) {
            log.error("Failed to load APS setup matrix sites", exception);
            AppNotifications.error(ServiceErrors.withDetail(
                    I18n.t("aps.setupMatrix.error.loadSites"), exception));
        }
    }

    private void refresh() {
        SiteDto selected = site.getValue();
        grid.setItems(List.of());
        if (selected == null) {
            matrix.removeAllColumns();
            matrix.setItems(List.of());
            return;
        }
        List<String> classes;
        try {
            classes = loadClasses(selected.getId());
        } catch (RuntimeException exception) {
            log.error("Failed to load setup classes for site {}", selected.getId(), exception);
            AppNotifications.error(ServiceErrors.withDetail(
                    I18n.t("aps.setupMatrix.error.loadClasses"), exception));
            return;
        }
        try {
            ResponseEntity<List<SetupMatrixEntryDto>> response = service.list(selected.getId());
            if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("APS returned no setup matrix.");
            }
            List<SetupMatrixEntryDto> entries = response.getBody();
            List<SetupMatrixEntryDto> filteredEntries = criteria.isBlank()
                    ? entries : loadFilteredEntries(selected.getId());
            grid.setItems(filteredEntries);
            renderMatrix(classes, entries);
        } catch (RuntimeException exception) {
            log.error("Failed to load setup matrix for site {}", selected.getId(), exception);
            AppNotifications.error(ServiceErrors.withDetail(
                    I18n.t("aps.setupMatrix.error.loadEntries"), exception));
        }
    }

    private void applyCriteria(String value) {
        criteria = value == null ? "" : value;
        refresh();
    }

    private void clearCriteria() {
        criteria = "";
        refresh();
    }

    private List<SetupMatrixEntryDto> loadFilteredEntries(Long siteId) {
        List<SetupMatrixEntryDto> filteredEntries = new ArrayList<>();
        int pageNumber = 0;
        int totalPages;
        do {
            ResponseEntity<PaginatedResponseDto<SetupMatrixEntryDto>> response =
                    service.findAllFilteredByCriteria(siteId, criteria, pageNumber, 100);
            PaginatedResponseDto<SetupMatrixEntryDto> page = response == null ? null : response.getBody();
            if (response == null || !response.getStatusCode().is2xxSuccessful()
                    || page == null || page.getContent() == null) {
                throw new IllegalStateException("APS returned no filtered setup matrix entries.");
            }
            filteredEntries.addAll(page.getContent());
            totalPages = page.getTotalPages();
            pageNumber++;
        } while (pageNumber < totalPages);
        return filteredEntries;
    }

    private List<String> loadClasses(Long siteId) {
        ResponseEntity<PaginatedResponseDto<ProductionLineDto>> response = lines.findAll(0, 1000);
        PaginatedResponseDto<ProductionLineDto> page = response == null ? null : response.getBody();
        if (response == null || !response.getStatusCode().is2xxSuccessful()
                || page == null || page.getContent() == null) {
            throw new IllegalStateException("APS returned no production lines.");
        }
        return new TreeSet<>(page.getContent().stream()
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .filter(value -> Objects.equals(value.getSiteId(), siteId))
                .map(ProductionLineDto::getSetupClass)
                .filter(value -> value != null && !value.isBlank())
                .map(value -> value.trim().toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet())).stream().toList();
    }

    private void renderMatrix(List<String> classes, List<SetupMatrixEntryDto> entries) {
        matrix.removeAllColumns();
        ApsGridColumns.textColumn(matrix, I18n.t("aps.setupMatrix.field.from"), SetupMatrixRow::fromClass);
        for (String toClass : classes) {
            ApsGridColumns.textColumn(matrix, toClass, row -> row.minutesByToClass().getOrDefault(toClass, 0));
        }
        Map<String, Integer> transitionMinutes = entries.stream()
                .filter(entry -> entry.getFromClass() != null && entry.getToClass() != null)
                .collect(Collectors.toMap(entry -> transitionKey(entry.getFromClass(), entry.getToClass()),
                        SetupMatrixEntryDto::getSetupMinutes, (left, right) -> right));
        matrix.setItems(classes.stream().map(fromClass -> new SetupMatrixRow(fromClass,
                classes.stream().collect(Collectors.toMap(toClass -> toClass,
                        toClass -> transitionMinutes.getOrDefault(transitionKey(fromClass, toClass), 0)))))
                .toList());
    }

    private static String transitionKey(String fromClass, String toClass) {
        return fromClass.trim().toUpperCase(Locale.ROOT) + "\u0000" + toClass.trim().toUpperCase(Locale.ROOT);
    }

    private Div actions(SetupMatrixEntryDto entry) {
        Button edit = new Button(I18n.t("aps.setupMatrix.action.edit"), VaadinIcon.EDIT.create(),
                event -> editEntry(entry));
        edit.setTooltipText(I18n.t("aps.setupMatrix.action.edit"));
        edit.setAriaLabel(I18n.t("aps.setupMatrix.action.edit"));
        Button delete = new Button(I18n.t("aps.setupMatrix.action.delete"), VaadinIcon.TRASH.create(),
                event -> deleteEntry(entry));
        delete.setTooltipText(I18n.t("aps.setupMatrix.action.delete"));
        delete.setAriaLabel(I18n.t("aps.setupMatrix.action.delete"));
        return new Div(edit, delete);
    }

    private void createEntry() {
        SiteDto selected = site.getValue();
        if (selected == null) {
            AppNotifications.error(I18n.t("aps.setupMatrix.error.siteRequired"));
            return;
        }
        new SetupMatrixEntryDialog(service, lines, selected.getId(), null, this::refresh).open();
    }

    private void editEntry(SetupMatrixEntryDto entry) {
        SiteDto selected = site.getValue();
        if (selected != null) {
            new SetupMatrixEntryDialog(service, lines, selected.getId(), entry, this::refresh).open();
        }
    }

    private void deleteEntry(SetupMatrixEntryDto entry) {
        try {
            ResponseEntity<Void> response = service.delete(entry.getId());
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                throw new IllegalStateException("APS did not delete the setup matrix entry.");
            }
            refresh();
        } catch (RuntimeException exception) {
            log.error("Failed to delete setup matrix entry {}", entry.getId(), exception);
            AppNotifications.error(ServiceErrors.withDetail(
                    I18n.t("aps.setupMatrix.error.delete"), exception));
        }
    }
}
