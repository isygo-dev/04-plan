package eu.isygoit.api;

import eu.isygoit.dto.common.CriteriaFieldDto;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.SetupMatrixEntryDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

public interface SetupMatrixEntryServiceApi {

    @GetMapping
    ResponseEntity<List<SetupMatrixEntryDto>> list(@RequestParam("siteId") Long siteId);

    @GetMapping("/filter/criteria")
    ResponseEntity<List<CriteriaFieldDto>> getAnnotatedCriteria();

    @GetMapping("/filter")
    ResponseEntity<PaginatedResponseDto<SetupMatrixEntryDto>> findAllFilteredByCriteria(
            @RequestParam("siteId") Long siteId,
            @RequestParam(value = "criteria", required = false, defaultValue = "") String criteria,
            @RequestParam(value = "page", required = false, defaultValue = "0") Integer page,
            @RequestParam(value = "size", required = false, defaultValue = "20") Integer size);

    @PostMapping
    ResponseEntity<SetupMatrixEntryDto> create(@RequestBody SetupMatrixEntryDto request);

    @PutMapping("/{id}")
    ResponseEntity<SetupMatrixEntryDto> update(@PathVariable("id") Long id,
                                               @RequestBody SetupMatrixEntryDto request);

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable("id") Long id);
}
