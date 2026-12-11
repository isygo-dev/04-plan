package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.SkillServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.SkillDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.SkillMapper;
import eu.isygoit.model.Skill;
import eu.isygoit.service.impl.SkillService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/skill")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class,
        mapper = SkillMapper.class,
        minMapper = SkillMapper.class,
        service = SkillService.class)
public class SkillController
        extends MappedCrudTenantController<Long, Skill, SkillDto, SkillDto, SkillService>
        implements SkillServiceApi {
}
