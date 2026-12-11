package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapper;
import eu.isygoit.annotation.InjectService;
import eu.isygoit.api.EmployeeMultiFileServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedMultiFileTenatController;
import eu.isygoit.dto.data.EmployeeDto;
import eu.isygoit.dto.data.EmployeeLinkedFileDto;
import eu.isygoit.dto.data.EmployeeMinDto;
import eu.isygoit.mapper.EntityMapper;
import eu.isygoit.mapper.EmployeeLinkedFileMapper;
import eu.isygoit.mapper.EmployeeMapper;
import eu.isygoit.mapper.EmployeeMinMapper;
import eu.isygoit.model.Employee;
import eu.isygoit.service.impl.EmployeeMultiFileService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Multi-file controller for {@link Employee}.
 * <p>
 * Mirrors {@link InstitutionMultiFileController} for consistency across the workforce domain.
 */

@InjectMapper(mapper = EmployeeMapper.class, minMapper = EmployeeMinMapper.class)
@InjectService(EmployeeMultiFileService.class)
@RestController
@RequestMapping("/api/v1/private/employee")
public class EmployeeMultiFileController
        extends MappedMultiFileTenatController<Long, Employee, EmployeeLinkedFileDto,
        EmployeeMinDto, EmployeeDto, EmployeeMultiFileService>
        implements EmployeeMultiFileServiceApi {

    @Autowired
    private EmployeeLinkedFileMapper employeeLinkedFileMapper;

    @Override
    public EntityMapper linkedFileMapper() {
        return employeeLinkedFileMapper;
    }
}