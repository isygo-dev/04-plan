package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.PositionServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.PositionDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.PositionMapper;
import eu.isygoit.model.Position;
import eu.isygoit.service.impl.PositionService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/position")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class,
        mapper = PositionMapper.class,
        minMapper = PositionMapper.class,
        service = PositionService.class)
public class PositionController
        extends MappedCrudTenantController<Long, Position, PositionDto, PositionDto, PositionService>
        implements PositionServiceApi {
}
