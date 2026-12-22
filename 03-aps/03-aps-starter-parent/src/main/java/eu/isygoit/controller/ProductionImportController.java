package eu.isygoit.controller;

import eu.isygoit.api.ProductionImportServiceApi;
import eu.isygoit.com.rest.controller.impl.ControllerUtils;
import eu.isygoit.dto.data.ProductionImportReportDto;
import eu.isygoit.enums.ProductionImportType;
import eu.isygoit.service.impl.ProductionImportService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;

@Validated
@RestController
@RequestMapping("/api/v1/private/production-import")
public class ProductionImportController extends ControllerUtils implements ProductionImportServiceApi {

    private final ProductionImportService imports;

    public ProductionImportController(ProductionImportService imports) {
        this.imports = imports;
    }

    @Override
    public ResponseEntity<ProductionImportReportDto> preview(String type, MultipartFile file) {
        return ResponseEntity.ok(imports.preview(tenant(), ProductionImportService.parseType(type), file));
    }

    @Override
    public ResponseEntity<ProductionImportReportDto> apply(String type, MultipartFile file) {
        return ResponseEntity.ok(imports.apply(tenant(), ProductionImportService.parseType(type), file));
    }

    @Override
    public ResponseEntity<byte[]> template(String type) {
        ProductionImportType importType = ProductionImportService.parseType(type);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + importType.name().toLowerCase(Locale.ROOT) + ".csv\"")
                .body(imports.template(importType));
    }

    private String tenant() {
        return requestContextService().getCurrentContext().getSenderTenant();
    }
}
