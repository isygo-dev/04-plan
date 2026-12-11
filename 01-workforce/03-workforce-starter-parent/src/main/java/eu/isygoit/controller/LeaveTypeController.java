package eu.isygoit.controller;
import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.LeaveTypeServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.LeaveTypeDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.LeaveTypeMapper;
import eu.isygoit.model.LeaveType;
import eu.isygoit.service.impl.LeaveTypeService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
@Validated @RestController @RequestMapping("/api/v1/private/leave-type")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class, mapper = LeaveTypeMapper.class,
        minMapper = LeaveTypeMapper.class, service = LeaveTypeService.class)
public class LeaveTypeController extends MappedCrudTenantController<Long, LeaveType, LeaveTypeDto, LeaveTypeDto, LeaveTypeService>
        implements LeaveTypeServiceApi {}
