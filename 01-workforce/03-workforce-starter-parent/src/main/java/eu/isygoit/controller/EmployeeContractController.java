package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.EmployeeContractServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.EmployeeContractDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.EmployeeContractMapper;
import eu.isygoit.model.EmployeeContract;
import eu.isygoit.service.impl.EmployeeContractService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/workforce/contracts")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class,
        mapper = EmployeeContractMapper.class,
        minMapper = EmployeeContractMapper.class,
        service = EmployeeContractService.class)
public class EmployeeContractController
        extends MappedCrudTenantController<Long, EmployeeContract, EmployeeContractDto, EmployeeContractDto,
        EmployeeContractService>
        implements EmployeeContractServiceApi {
}
