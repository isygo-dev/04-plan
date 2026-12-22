package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.MaterialServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.MaterialDto;
import eu.isygoit.exception.handler.ApsExceptionHandler;
import eu.isygoit.mapper.MaterialMapper;
import eu.isygoit.model.Material;
import eu.isygoit.service.impl.MaterialService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/material")
@InjectMapperAndService(handler = ApsExceptionHandler.class, mapper = MaterialMapper.class,
        minMapper = MaterialMapper.class, service = MaterialService.class)
public class MaterialController
        extends MappedCrudTenantController<Long, Material, MaterialDto, MaterialDto, MaterialService>
        implements MaterialServiceApi {
}
