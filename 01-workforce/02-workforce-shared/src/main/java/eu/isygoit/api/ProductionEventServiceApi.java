package eu.isygoit.api;

import eu.isygoit.com.rest.api.IMappedCrudApi;
import eu.isygoit.dto.data.ProductionEventDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import java.util.List;

public interface ProductionEventServiceApi extends IMappedCrudApi<Long, ProductionEventDto, ProductionEventDto> {

    @GetMapping("/schedule/{scheduleId}")
    ResponseEntity<List<ProductionEventDto>> listBySchedule(@PathVariable("scheduleId") Long scheduleId);

    @PostMapping("/{id}/apply")
    ResponseEntity<ProductionEventDto> apply(@PathVariable("id") Long id);
}
