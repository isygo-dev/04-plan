package eu.isygoit.controller;
import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.EmployeeAvailabilityServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.EmployeeAvailabilityDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.EmployeeAvailabilityMapper;
import eu.isygoit.model.EmployeeAvailability;
import eu.isygoit.service.impl.EmployeeAvailabilityService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
@Validated @RestController @RequestMapping("/api/v1/private/employee-availability")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class, mapper = EmployeeAvailabilityMapper.class,
        minMapper = EmployeeAvailabilityMapper.class, service = EmployeeAvailabilityService.class)
public class EmployeeAvailabilityController extends MappedCrudTenantController<Long, EmployeeAvailability, EmployeeAvailabilityDto, EmployeeAvailabilityDto, EmployeeAvailabilityService>
        implements EmployeeAvailabilityServiceApi {}
