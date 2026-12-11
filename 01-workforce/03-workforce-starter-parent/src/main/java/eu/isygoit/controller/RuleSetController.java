package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.RuleSetServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.RuleSetDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.RuleSetMapper;
import eu.isygoit.model.RuleSet;
import eu.isygoit.service.impl.RuleSetService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/workforce/rule-sets")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class,
        mapper = RuleSetMapper.class,
        minMapper = RuleSetMapper.class,
        service = RuleSetService.class)
public class RuleSetController
        extends MappedCrudTenantController<Long, RuleSet, RuleSetDto, RuleSetDto, RuleSetService>
        implements RuleSetServiceApi {
}
