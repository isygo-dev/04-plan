package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.MaterialDeliveryServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.MaterialDeliveryDto;
import eu.isygoit.exception.handler.ApsExceptionHandler;
import eu.isygoit.mapper.MaterialDeliveryMapper;
import eu.isygoit.model.MaterialDelivery;
import eu.isygoit.service.impl.MaterialDeliveryService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/material-delivery")
@InjectMapperAndService(handler = ApsExceptionHandler.class, mapper = MaterialDeliveryMapper.class,
        minMapper = MaterialDeliveryMapper.class, service = MaterialDeliveryService.class)
public class MaterialDeliveryController
        extends MappedCrudTenantController<Long, MaterialDelivery, MaterialDeliveryDto, MaterialDeliveryDto,
        MaterialDeliveryService>
        implements MaterialDeliveryServiceApi {
}
