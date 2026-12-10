package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.StudentServiceApi;
import eu.isygoit.com.rest.controller.ResponseFactory;
import eu.isygoit.com.rest.controller.constants.CtrlConstants;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.*;
import eu.isygoit.exception.handler.MaintenanceExceptionHandler;
import eu.isygoit.mapper.StudentMapper;
import eu.isygoit.mapper.StudentMinMapper;
import eu.isygoit.model.Student;
import eu.isygoit.service.impl.StudentService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CRUD controller for {@link Student}.
 * <p>
 * Mirrors {@link InstitutionController} for consistency across the maintenance domain.
 */
@Slf4j
@Validated
@Tag(name = "Student", description = "Endpoints for managing students")
@RestController
@RequestMapping(path = "/api/v1/private/student")
@InjectMapperAndService(handler = MaintenanceExceptionHandler.class,
        mapper = StudentMapper.class,
        minMapper = StudentMinMapper.class,
        service = StudentService.class)
public class StudentController
        extends MappedCrudTenantController<Long, Student, StudentMinDto, StudentDto, StudentService>
        implements StudentServiceApi {

}
