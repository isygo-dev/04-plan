package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.ProductionActualServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.ProductionActualDto;
import eu.isygoit.exception.handler.ApsExceptionHandler;
import eu.isygoit.mapper.ProductionActualMapper;
import eu.isygoit.model.ProductionActual;
import eu.isygoit.service.impl.ProductionActualService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/production-actual")
@InjectMapperAndService(handler = ApsExceptionHandler.class,
        mapper = ProductionActualMapper.class,
        minMapper = ProductionActualMapper.class,
        service = ProductionActualService.class)
public class ProductionActualController
        extends MappedCrudTenantController<Long, ProductionActual, ProductionActualDto, ProductionActualDto,
        ProductionActualService>
        implements ProductionActualServiceApi {
}
