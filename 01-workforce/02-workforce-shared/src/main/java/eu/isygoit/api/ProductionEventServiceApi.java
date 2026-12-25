package eu.isygoit.api;

import eu.isygoit.com.rest.api.IMappedCrudApi;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.ProductionEventDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

public interface ProductionEventServiceApi extends IMappedCrudApi<Long, ProductionEventDto, ProductionEventDto> {

    @GetMapping("/schedule/{scheduleId}")
    ResponseEntity<List<ProductionEventDto>> listBySchedule(@PathVariable("scheduleId") Long scheduleId);

    @GetMapping("/schedule/{scheduleId}/filter")
    ResponseEntity<PaginatedResponseDto<ProductionEventDto>> findByScheduleFiltered(
            @PathVariable("scheduleId") Long scheduleId,
            @RequestParam("criteria") String criteria,
            @RequestParam(value = "page", required = false, defaultValue = "0") Integer page,
            @RequestParam(value = "size", required = false, defaultValue = "20") Integer size);

    @PostMapping("/{id}/apply")
    ResponseEntity<ProductionEventDto> apply(@PathVariable("id") Long id);
}
