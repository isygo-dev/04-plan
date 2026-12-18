package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.MachineShiftRequirementServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.MachineShiftRequirementDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.MachineShiftRequirementMapper;
import eu.isygoit.model.MachineShiftRequirement;
import eu.isygoit.service.impl.MachineShiftRequirementService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/machine-shift-requirement")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class,
        mapper = MachineShiftRequirementMapper.class,
        minMapper = MachineShiftRequirementMapper.class,
        service = MachineShiftRequirementService.class)
public class MachineShiftRequirementController
        extends MappedCrudTenantController<Long, MachineShiftRequirement, MachineShiftRequirementDto,
        MachineShiftRequirementDto, MachineShiftRequirementService>
        implements MachineShiftRequirementServiceApi {
}
