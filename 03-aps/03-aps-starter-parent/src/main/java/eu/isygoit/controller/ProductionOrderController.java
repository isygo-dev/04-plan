package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.ProductionOrderServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.ProductionOrderDto;
import eu.isygoit.exception.handler.ApsExceptionHandler;
import eu.isygoit.mapper.ProductionOrderMapper;
import eu.isygoit.model.ProductionOrder;
import eu.isygoit.service.impl.ProductionOrderService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/production-order")
@InjectMapperAndService(handler = ApsExceptionHandler.class,
        mapper = ProductionOrderMapper.class,
        minMapper = ProductionOrderMapper.class,
        service = ProductionOrderService.class)
public class ProductionOrderController
        extends MappedCrudTenantController<Long, ProductionOrder, ProductionOrderDto, ProductionOrderDto,
        ProductionOrderService>
        implements ProductionOrderServiceApi {
}
