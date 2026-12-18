package eu.isygoit.api;

import eu.isygoit.dto.data.ScheduleArchiveDto;
import eu.isygoit.dto.data.ScheduleArchiveSummaryDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/** Consultation of the schedules that were archived after publication. */
public interface ScheduleArchiveServiceApi {
    @GetMapping
    ResponseEntity<List<ScheduleArchiveSummaryDto>> list();

    @GetMapping("/{id}")
    ResponseEntity<ScheduleArchiveDto> get(@PathVariable("id") Long id);
}
