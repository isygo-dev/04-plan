package eu.isygoit.controller;
import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.LeaveRequestServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.LeaveRequestDto;
import eu.isygoit.enums.LeaveRequestStatus;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.LeaveRequestMapper;
import eu.isygoit.model.LeaveRequest;
import eu.isygoit.service.impl.LeaveRequestService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
@Validated @RestController @RequestMapping("/api/v1/private/leave-request")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class, mapper = LeaveRequestMapper.class,
        minMapper = LeaveRequestMapper.class, service = LeaveRequestService.class)
public class LeaveRequestController extends MappedCrudTenantController<Long, LeaveRequest, LeaveRequestDto, LeaveRequestDto, LeaveRequestService>
        implements LeaveRequestServiceApi {
    @Autowired private LeaveRequestService leaveRequestService;
    @Autowired private LeaveRequestMapper leaveRequestMapper;
    @Override @PostMapping("/{id}/transition") @Transactional
    public ResponseEntity<LeaveRequestDto> transition(@PathVariable Long id, @RequestParam LeaveRequestStatus status,
                                                       @RequestParam(required = false) String comment) {
        return ResponseEntity.ok(leaveRequestMapper.entityToDto(
                leaveRequestService.transition(requestContextService().getCurrentContext().getSenderTenant(), id, status, comment)));
    }
}
