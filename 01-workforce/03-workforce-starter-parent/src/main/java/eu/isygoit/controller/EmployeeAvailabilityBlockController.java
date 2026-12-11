package eu.isygoit.controller;
import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.EmployeeAvailabilityBlockServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.EmployeeAvailabilityBlockDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.EmployeeAvailabilityBlockMapper;
import eu.isygoit.model.EmployeeAvailabilityBlock;
import eu.isygoit.service.impl.EmployeeAvailabilityBlockService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
@Validated @RestController @RequestMapping("/api/v1/private/employee-availability-block")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class, mapper = EmployeeAvailabilityBlockMapper.class,
        minMapper = EmployeeAvailabilityBlockMapper.class, service = EmployeeAvailabilityBlockService.class)
public class EmployeeAvailabilityBlockController extends MappedCrudTenantController<Long, EmployeeAvailabilityBlock, EmployeeAvailabilityBlockDto, EmployeeAvailabilityBlockDto, EmployeeAvailabilityBlockService>
        implements EmployeeAvailabilityBlockServiceApi {}
