package eu.isygoit.controller;
import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.EmployeePreferenceServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.EmployeePreferenceDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.EmployeePreferenceMapper;
import eu.isygoit.model.EmployeePreference;
import eu.isygoit.service.impl.EmployeePreferenceService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
@Validated @RestController @RequestMapping("/api/v1/private/employee-preference")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class, mapper = EmployeePreferenceMapper.class,
        minMapper = EmployeePreferenceMapper.class, service = EmployeePreferenceService.class)
public class EmployeePreferenceController extends MappedCrudTenantController<Long, EmployeePreference, EmployeePreferenceDto, EmployeePreferenceDto, EmployeePreferenceService>
        implements EmployeePreferenceServiceApi {}
