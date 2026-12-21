package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.ProjectServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.ProjectDto;
import eu.isygoit.exception.handler.ApsExceptionHandler;
import eu.isygoit.mapper.ProjectMapper;
import eu.isygoit.model.Project;
import eu.isygoit.service.impl.ProjectService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/project")
@InjectMapperAndService(handler = ApsExceptionHandler.class,
        mapper = ProjectMapper.class,
        minMapper = ProjectMapper.class,
        service = ProjectService.class)
public class ProjectController
        extends MappedCrudTenantController<Long, Project, ProjectDto, ProjectDto, ProjectService>
        implements ProjectServiceApi {
}
