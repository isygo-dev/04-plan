package eu.isygoit.ui.plan.aps.views.imports;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.component.upload.receivers.MemoryBuffer;
import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.data.ProductionImportReportDto;
import eu.isygoit.dto.data.ProductionImportRowDto;
import eu.isygoit.enums.ProductionImportType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ProductionImportFeignService;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.common.view.ManagementVerticalView;
import eu.isygoit.ui.plan.aps.layout.ApsMainLayout;
import eu.isygoit.ui.plan.aps.views.common.ApsGridColumns;
import eu.isygoit.ui.plan.aps.views.common.ServiceErrors;
import eu.isygoit.ui.plan.aps.views.common.ApsUploads;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;
import java.util.Locale;
import java.util.Objects;

@Slf4j
@SpringComponent
@RouteScope
@Route(value = "aps/production-import", layout = ApsMainLayout.class)
@PermitAll
public class ProductionImportView extends ManagementVerticalView implements HasDynamicTitle {

    private final ProductionImportFeignService service;
    private final ComboBox<ProductionImportType> type = new ComboBox<>(I18n.t("aps.productionImport.type"));
    private final MemoryBuffer buffer = new MemoryBuffer();
    private final Upload upload = new Upload(buffer);
    private final Button apply = new Button(I18n.t("aps.productionImport.apply"), VaadinIcon.CHECK.create());
    private final Div reportPanel = new Div();
    private ProductionImportType selectedType = ProductionImportType.PROJECTS;
    private byte[] fileContent;
    private String filename;
    private ProductionImportReportDto report;

    @Autowired
    public ProductionImportView(ProductionImportFeignService service) {
        this.service = service;
        setSizeFull();
        setPadding(true);
        setSpacing(true);
        addClassName("management-view");
        add(new PageHeader("plan.aps.nav.production-import", "aps.productionImport.subtitle"));
        add(controls());
        configureUpload();
        add(upload);
        apply.addClickListener(event -> applyImport());
        apply.setEnabled(false);
        add(apply, reportPanel);
    }

    private HorizontalLayout controls() {
        type.setItems(ProductionImportType.values());
        type.setValue(selectedType);
        type.setItemLabelGenerator(value -> I18n.t("aps.productionImport.type."
                + value.name().toLowerCase(Locale.ROOT)));
        type.setWidth("16rem");
        type.addValueChangeListener(event -> {
            if (event.getValue() != null && event.isFromClient()) {
                selectedType = event.getValue();
                fileContent = null;
                filename = null;
                report = null;
                upload.clearFileList();
                reportPanel.removeAll();
                apply.setEnabled(false);
            }
        });
        Button template = new Button(I18n.t("aps.productionImport.template"), VaadinIcon.DOWNLOAD.create(),
                event -> downloadTemplate());
        template.setTooltipText(I18n.t("aps.productionImport.template.help"));
        HorizontalLayout controls = new HorizontalLayout(type, template);
        controls.setAlignItems(Alignment.END);
        controls.setWidthFull();
        return controls;
    }

    private void configureUpload() {
        upload.setAcceptedFileTypes(".csv", "text/csv", "application/vnd.ms-excel");
        upload.setMaxFileSize(ApsUploads.MAX_FILE_BYTES);
        upload.setMaxFiles(1);
        upload.setDropLabel(new Span(I18n.t("aps.productionImport.upload")));
        upload.addStartedListener(event -> {
            fileContent = null;
            filename = null;
            report = null;
            reportPanel.removeAll();
            apply.setEnabled(false);
        });
        upload.addSucceededListener(event -> preview(event.getFileName()));
        upload.addFileRejectedListener(event -> AppNotifications.error(
                I18n.t("aps.productionImport.fileRejected")));
    }

    private void downloadTemplate() {
        try {
            ResponseEntity<byte[]> response = service.template(selectedType.name());
            byte[] template = response == null ? null : response.getBody();
            if (template == null || template.length == 0) {
                throw new IllegalStateException("The APS service returned an empty CSV template.");
            }
            String encoded = Base64.getEncoder().encodeToString(template);
            getUI().ifPresent(ui -> ui.getPage().executeJs(
                    "const a=document.createElement('a');a.href='data:text/csv;base64,'+$0;"
                            + "a.download=$1;a.click();",
                    encoded, selectedType.name().toLowerCase(Locale.ROOT) + ".csv"));
        } catch (RuntimeException exception) {
            log.warn("Failed to download the {} CSV template", selectedType, exception);
            AppNotifications.error(ServiceErrors.withDetail(
                    I18n.t("aps.productionImport.templateError"), exception));
        }
    }

    private void preview(String uploadedFilename) {
        try {
            try (InputStream input = buffer.getInputStream()) {
                fileContent = input.readAllBytes();
            }
            filename = uploadedFilename;
            upload.clearFileList();
            ResponseEntity<ProductionImportReportDto> response = service.preview(selectedType.name(),
                    multipartFile());
            report = response == null ? null : response.getBody();
            if (report == null) {
                throw new IllegalStateException("The APS service returned no import preview.");
            }
            renderReport();
        } catch (IOException | RuntimeException exception) {
            fileContent = null;
            filename = null;
            report = null;
            apply.setEnabled(false);
            log.warn("Failed to preview the uploaded {} CSV", selectedType, exception);
            AppNotifications.error(ServiceErrors.withDetail(
                    I18n.t("aps.productionImport.previewError"), exception));
        }
    }

    private void applyImport() {
        if (fileContent == null || report == null || report.hasBlockingErrors()) {
            apply.setEnabled(false);
            return;
        }
        try {
            ResponseEntity<ProductionImportReportDto> response = service.apply(selectedType.name(), multipartFile());
            report = response == null ? null : response.getBody();
            if (report == null) {
                throw new IllegalStateException("The APS service returned no import result.");
            }
            renderReport();
        } catch (RuntimeException exception) {
            log.warn("Failed to apply the {} CSV import", selectedType, exception);
            AppNotifications.error(ServiceErrors.withDetail(
                    I18n.t("aps.productionImport.applyError"), exception));
        }
    }

    private InMemoryCsvMultipartFile multipartFile() {
        return new InMemoryCsvMultipartFile(filename, fileContent);
    }

    private void renderReport() {
        reportPanel.removeAll();
        reportPanel.addClassName("aps-production-import__report");
        Span summary = new Span(I18n.t("aps.productionImport.summary",
                String.valueOf(report.totalRows()), String.valueOf(report.created()),
                String.valueOf(report.updated()), String.valueOf(report.rejected())));
        summary.addClassName("aps-production-import__summary");
        reportPanel.add(summary);
        Grid<ProductionImportRowDto> grid = new Grid<>(ProductionImportRowDto.class, false);
        ApsGridColumns.textColumn(grid, I18n.t("aps.productionImport.row"), ProductionImportRowDto::rowNumber);
        ApsGridColumns.textColumn(grid, I18n.t("aps.productionImport.key"),
                value -> Objects.toString(value.key(), "—"));
        grid.addComponentColumn(value -> actionBadge(value.action()))
                .setHeader(I18n.t("aps.productionImport.action"));
        ApsGridColumns.textColumn(grid, I18n.t("aps.productionImport.message"), ProductionImportRowDto::message);
        grid.setItems(report.rows());
        grid.setAllRowsVisible(report.rows().size() <= 15);
        reportPanel.add(grid);
        apply.setEnabled(report.simulation() && !report.hasBlockingErrors() && fileContent != null);
    }

    private Span actionBadge(String action) {
        String normalized = action == null ? "" : action.toUpperCase(Locale.ROOT);
        String label = switch (normalized) {
            case "CREATE", "CREATED", "UPDATE", "UPDATED", "REJECTED" ->
                    I18n.t("aps.productionImport.action." + normalized.toLowerCase(Locale.ROOT));
            default -> Objects.toString(action, "—");
        };
        Span badge = new Span(label);
        badge.getElement().getThemeList().add(switch (normalized) {
            case "CREATE", "CREATED" -> "badge success";
            case "UPDATE", "UPDATED" -> "badge primary";
            case "REJECTED" -> "badge error";
            default -> "badge contrast";
        });
        return ApsGridColumns.withTooltip(badge, badge.getText());
    }

    @Override
    public String getPageTitle() {
        return I18n.t("plan.aps.nav.production-import");
    }
}
