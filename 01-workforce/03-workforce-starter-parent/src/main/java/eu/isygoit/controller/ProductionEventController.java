package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.ProductionEventServiceApi;
import eu.isygoit.com.rest.controller.ResponseFactory;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.ProductionEventDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.ProductionEventMapper;
import eu.isygoit.model.ProductionEvent;
import eu.isygoit.service.impl.ProductionEventService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@Slf4j
@RestController
@RequestMapping("/api/v1/private/production-event")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class, mapper = ProductionEventMapper.class,
        minMapper = ProductionEventMapper.class, service = ProductionEventService.class)
public class ProductionEventController extends MappedCrudTenantController<Long, ProductionEvent,
        ProductionEventDto, ProductionEventDto, ProductionEventService> implements ProductionEventServiceApi {

    @Autowired
    private ProductionEventService eventService;

    @Autowired
    private ProductionEventMapper eventMapper;

    @Override
    public ResponseEntity<List<ProductionEventDto>> listBySchedule(Long scheduleId) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        return ResponseEntity.ok(eventService.listBySchedule(tenant, scheduleId).stream()
                .map(eventMapper::entityToDto)
                .toList());
    }

    @Override
    public ResponseEntity<PaginatedResponseDto<ProductionEventDto>> findByScheduleFiltered(
            Long scheduleId, String criteria, Integer page, Integer size) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        var result = eventService.findByScheduleFiltered(tenant, scheduleId, criteria,
                page == null ? 0 : page, size == null ? 20 : size);
        var content = result.getContent().stream().map(eventMapper::entityToDto).toList();
        return ResponseEntity.ok(PaginatedResponseDto.<ProductionEventDto>builder()
                .content(content)
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .pageNumber(result.getNumber())
                .pageSize(result.getSize())
                .build());
    }

    @Override
    public ResponseEntity<ProductionEventDto> apply(Long id) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        log.debug("Applying production event id={} tenant={}", id, senderTenant);
        try {
            ProductionEventDto result = eventMapper.entityToDto(eventService.apply(senderTenant, id));
            log.info("Successfully applied production event id={} tenant={}", id, senderTenant);
            return ResponseFactory.responseOk(result);
        } catch (Exception e) {
            log.error("Failed to apply production event id={} tenant={}", id, senderTenant, e);
            return getBackExceptionResponse(e);
        }
    }
}
