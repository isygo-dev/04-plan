package eu.isygoit.api;

import eu.isygoit.dto.data.MachineUnavailabilityDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

public interface MachineUnavailabilityServiceApi {

    @GetMapping
    ResponseEntity<List<MachineUnavailabilityDto>> list(
            @RequestParam(value = "siteId", required = false) Long siteId,
            @RequestParam(value = "machineId", required = false) Long machineId);

    @PostMapping
    ResponseEntity<MachineUnavailabilityDto> create(@RequestBody MachineUnavailabilityDto request);

    @PutMapping("/{id}")
    ResponseEntity<MachineUnavailabilityDto> update(@PathVariable("id") Long id,
                                                     @RequestBody MachineUnavailabilityDto request);

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable("id") Long id);
}
