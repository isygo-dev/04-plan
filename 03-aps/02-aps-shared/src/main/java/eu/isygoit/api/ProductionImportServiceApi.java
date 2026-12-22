package eu.isygoit.api;

import eu.isygoit.dto.data.ProductionImportReportDto;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

public interface ProductionImportServiceApi {

    @PostMapping(value = "/{type}/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<ProductionImportReportDto> preview(
            @PathVariable("type") String type,
            @RequestPart("file") MultipartFile file);

    @PostMapping(value = "/{type}/apply", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<ProductionImportReportDto> apply(
            @PathVariable("type") String type,
            @RequestPart("file") MultipartFile file);

    @GetMapping(value = "/{type}/template", produces = "text/csv")
    ResponseEntity<byte[]> template(@PathVariable("type") String type);
}
