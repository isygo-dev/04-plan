package eu.isygoit.controller;

import eu.isygoit.api.ScheduleArchiveServiceApi;
import eu.isygoit.com.rest.controller.impl.ControllerUtils;
import eu.isygoit.dto.data.ScheduleArchiveDto;
import eu.isygoit.dto.data.ScheduleArchiveSummaryDto;
import eu.isygoit.service.impl.ScheduleArchiveService;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/private/workforce/schedule-archives")
public class ScheduleArchiveController extends ControllerUtils implements ScheduleArchiveServiceApi {
    private final ScheduleArchiveService archives;

    public ScheduleArchiveController(ScheduleArchiveService archives) {
        this.archives = archives;
    }

    @Override
    public ResponseEntity<List<ScheduleArchiveSummaryDto>> list() {
        return ResponseEntity.ok(archives.list(requestContextService().getCurrentContext().getSenderTenant()));
    }

    @Override
    public ResponseEntity<eu.isygoit.dto.common.PaginatedResponseDto<ScheduleArchiveSummaryDto>>
    findAllFilteredByCriteria(String criteria, Integer page, Integer size) {
        return ResponseEntity.ok(archives.findAllFilteredByCriteria(
                requestContextService().getCurrentContext().getSenderTenant(), criteria,
                page == null ? 0 : page, size == null ? 20 : size));
    }

    @Override
    public ResponseEntity<List<eu.isygoit.dto.common.CriteriaFieldDto>> getAnnotatedCriteria() {
        return ResponseEntity.ok(archives.getAnnotatedCriteria());
    }

    @Override
    public ResponseEntity<ScheduleArchiveDto> get(Long id) {
        return ResponseEntity.ok(archives.get(requestContextService().getCurrentContext().getSenderTenant(), id));
    }
}
