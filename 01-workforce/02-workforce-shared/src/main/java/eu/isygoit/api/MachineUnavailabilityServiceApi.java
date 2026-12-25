package eu.isygoit.api;

import eu.isygoit.dto.data.MachineUnavailabilityDto;
import eu.isygoit.dto.common.CriteriaFieldDto;
import eu.isygoit.dto.common.PaginatedResponseDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

public interface MachineUnavailabilityServiceApi {

    @GetMapping
    ResponseEntity<List<MachineUnavailabilityDto>> list(
            @RequestParam(value = "siteId", required = false) Long siteId,
            @RequestParam(value = "machineId", required = false) Long machineId);

    @GetMapping("/filter")
    ResponseEntity<PaginatedResponseDto<MachineUnavailabilityDto>> findAllFilteredByCriteria(
            @RequestParam("criteria") String criteria,
            @RequestParam(value = "page", required = false, defaultValue = "0") Integer page,
            @RequestParam(value = "size", required = false, defaultValue = "20") Integer size,
            @RequestParam(value = "siteId", required = false) Long siteId,
            @RequestParam(value = "machineId", required = false) Long machineId,
            @RequestParam(value = "fromDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate);

    @GetMapping("/filter/criteria")
    ResponseEntity<List<CriteriaFieldDto>> getAnnotatedCriteria();

    @PostMapping
    ResponseEntity<MachineUnavailabilityDto> create(@RequestBody MachineUnavailabilityDto request);

    @PutMapping("/{id}")
    ResponseEntity<MachineUnavailabilityDto> update(@PathVariable("id") Long id,
                                                     @RequestBody MachineUnavailabilityDto request);

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable("id") Long id);
}
