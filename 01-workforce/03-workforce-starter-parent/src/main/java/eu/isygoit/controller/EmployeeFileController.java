package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapper;
import eu.isygoit.annotation.InjectService;
import eu.isygoit.api.EmployeeFileServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedFileTenantController;
import eu.isygoit.dto.data.EmployeeDto;
import eu.isygoit.dto.data.EmployeeMinDto;
import eu.isygoit.mapper.EmployeeMapper;
import eu.isygoit.mapper.EmployeeMinMapper;
import eu.isygoit.model.Employee;
import eu.isygoit.service.impl.EmployeeFileService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Single-file controller for {@link Employee}.
 * <p>
 * Mirrors {@link InstitutionFileController} for consistency across the workforce domain.
 */

@InjectMapper(mapper = EmployeeMapper.class, minMapper = EmployeeMinMapper.class)
@InjectService(EmployeeFileService.class)
@RestController
@RequestMapping("/api/v1/private/employee")
public class EmployeeFileController
        extends MappedFileTenantController<Long, Employee, EmployeeMinDto, EmployeeDto, EmployeeFileService>
        implements EmployeeFileServiceApi {
}