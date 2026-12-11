package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.TeamServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.TeamDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.TeamMapper;
import eu.isygoit.model.Team;
import eu.isygoit.service.impl.TeamService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/team")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class,
        mapper = TeamMapper.class,
        minMapper = TeamMapper.class,
        service = TeamService.class)
public class TeamController
        extends MappedCrudTenantController<Long, Team, TeamDto, TeamDto, TeamService>
        implements TeamServiceApi {
}
