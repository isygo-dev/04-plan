package eu.isygoit.controller;

import eu.isygoit.api.MachineUnavailabilityServiceApi;
import eu.isygoit.com.rest.controller.ResponseFactory;
import eu.isygoit.com.rest.controller.impl.ControllerUtils;
import eu.isygoit.dto.common.CriteriaFieldDto;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.MachineUnavailabilityDto;
import eu.isygoit.service.impl.MachineUnavailabilityService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/private/workforce/machine-unavailabilities")
public class MachineUnavailabilityController extends ControllerUtils implements MachineUnavailabilityServiceApi {

    private final MachineUnavailabilityService service;

    public MachineUnavailabilityController(MachineUnavailabilityService service) {
        this.service = service;
    }

    @Override
    public ResponseEntity<List<MachineUnavailabilityDto>> list(Long siteId, Long machineId) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        return ResponseEntity.ok(service.list(tenant, siteId, machineId));
    }

    @Override
    public ResponseEntity<PaginatedResponseDto<MachineUnavailabilityDto>> findAllFilteredByCriteria(
            String criteria, Integer page, Integer size, Long siteId, Long machineId,
            LocalDate fromDate, LocalDate toDate) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        return ResponseEntity.ok(service.findAllFilteredByCriteria(tenant, criteria,
                page == null ? 0 : page, size == null ? 20 : size, siteId, machineId, fromDate, toDate));
    }

    @Override
    public ResponseEntity<List<CriteriaFieldDto>> getAnnotatedCriteria() {
        return ResponseEntity.ok(service.getAnnotatedCriteria());
    }

    @Override
    public ResponseEntity<MachineUnavailabilityDto> create(MachineUnavailabilityDto request) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        return ResponseFactory.responseOk(service.create(tenant, request));
    }

    @Override
    public ResponseEntity<MachineUnavailabilityDto> update(Long id, MachineUnavailabilityDto request) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        return ResponseFactory.responseOk(service.update(tenant, id, request));
    }

    @Override
    public ResponseEntity<Void> delete(Long id) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        service.delete(tenant, id);
        return ResponseFactory.responseNoContent();
    }
}
