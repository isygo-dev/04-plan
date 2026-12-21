package eu.isygoit.api;

import eu.isygoit.dto.data.OptimizationProfileDto;
import eu.isygoit.com.rest.api.IMappedCrudApi;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

public interface OptimizationProfileServiceApi
        extends IMappedCrudApi<Long, OptimizationProfileDto, OptimizationProfileDto> {
    @GetMapping("/presets")
    ResponseEntity<List<OptimizationProfileDto>> presets();
}
