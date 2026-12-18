package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.MachineServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.MachineDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.MachineMapper;
import eu.isygoit.model.Machine;
import eu.isygoit.service.impl.MachineService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/machine")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class,
        mapper = MachineMapper.class,
        minMapper = MachineMapper.class,
        service = MachineService.class)
public class MachineController
        extends MappedCrudTenantController<Long, Machine, MachineDto, MachineDto, MachineService>
        implements MachineServiceApi {
}
