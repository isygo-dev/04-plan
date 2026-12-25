package eu.isygoit.api;

import eu.isygoit.dto.data.ScheduleArchiveDto;
import eu.isygoit.dto.data.ScheduleArchiveSummaryDto;
import eu.isygoit.dto.common.CriteriaFieldDto;
import eu.isygoit.dto.common.PaginatedResponseDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/** Consultation of the schedules that were archived after publication. */
public interface ScheduleArchiveServiceApi {
    @GetMapping
    ResponseEntity<List<ScheduleArchiveSummaryDto>> list();

    @GetMapping("/filter")
    ResponseEntity<PaginatedResponseDto<ScheduleArchiveSummaryDto>> findAllFilteredByCriteria(
            @RequestParam("criteria") String criteria,
            @RequestParam(value = "page", required = false, defaultValue = "0") Integer page,
            @RequestParam(value = "size", required = false, defaultValue = "20") Integer size);

    @GetMapping("/filter/criteria")
    ResponseEntity<List<CriteriaFieldDto>> getAnnotatedCriteria();

    @GetMapping("/{id}")
    ResponseEntity<ScheduleArchiveDto> get(@PathVariable("id") Long id);
}
