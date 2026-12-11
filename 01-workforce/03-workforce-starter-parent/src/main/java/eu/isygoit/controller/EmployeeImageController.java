package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapper;
import eu.isygoit.annotation.InjectService;
import eu.isygoit.api.EmployeeImageServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedImageTenantController;
import eu.isygoit.dto.data.EmployeeDto;
import eu.isygoit.dto.data.EmployeeMinDto;
import eu.isygoit.mapper.EmployeeMapper;
import eu.isygoit.mapper.EmployeeMinMapper;
import eu.isygoit.model.Employee;
import eu.isygoit.service.impl.EmployeeImageService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Image controller for {@link Employee}.
 * <p>
 * Mirrors {@link InstitutionImageController} for consistency across the workforce domain.
 */

@InjectMapper(mapper = EmployeeMapper.class, minMapper = EmployeeMinMapper.class)
@InjectService(EmployeeImageService.class)
@RestController
@RequestMapping("/api/v1/private/employee")
public class EmployeeImageController
        extends MappedImageTenantController<Long, Employee, EmployeeMinDto, EmployeeDto, EmployeeImageService>
        implements EmployeeImageServiceApi {
}