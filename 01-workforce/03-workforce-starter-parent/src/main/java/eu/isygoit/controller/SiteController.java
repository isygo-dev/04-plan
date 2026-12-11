package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.SiteServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.SiteMapper;
import eu.isygoit.model.Site;
import eu.isygoit.service.impl.SiteService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/site")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class,
        mapper = SiteMapper.class,
        minMapper = SiteMapper.class,
        service = SiteService.class)
public class SiteController
        extends MappedCrudTenantController<Long, Site, SiteDto, SiteDto, SiteService>
        implements SiteServiceApi {
}
