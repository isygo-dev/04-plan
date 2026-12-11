package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.EmployeeServiceApi;
import eu.isygoit.audit.TenantContext;
import eu.isygoit.com.rest.controller.ResponseFactory;
import eu.isygoit.com.rest.controller.constants.CtrlConstants;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.*;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.EmployeeMapper;
import eu.isygoit.mapper.EmployeeMinMapper;
import eu.isygoit.model.Employee;
import eu.isygoit.model.EmployeeTeamMembership;
import eu.isygoit.service.impl.EmployeeService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CRUD controller for {@link Employee}.
 * <p>
 * Mirrors {@link InstitutionController} for consistency across the workforce domain.
 */
@Slf4j
@Validated
@Tag(name = "Employee", description = "Endpoints for managing employees")
@RestController
@RequestMapping(path = "/api/v1/private/employee")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class,
        mapper = EmployeeMapper.class,
        minMapper = EmployeeMinMapper.class,
        service = EmployeeService.class)
public class EmployeeController
        extends MappedCrudTenantController<Long, Employee, EmployeeMinDto, EmployeeDto, EmployeeService>
        implements EmployeeServiceApi {

    @Autowired
    private EmployeeService employeeService;

    @Override
    public EmployeeDto afterFindById(EmployeeDto dto) {
        List<EmployeeTeamMembershipDto> memberships = new java.util.ArrayList<>();
        for (EmployeeTeamMembership membership
                : employeeService.findTeamMemberships(requestContextService().getCurrentContext().getSenderTenant(), dto.getId())) {
            memberships.add(EmployeeTeamMembershipDto.builder()
                    .teamId(membership.getTeam().getId())
                    .teamCode(membership.getTeam().getCode())
                    .teamName(membership.getTeam().getName())
                    .startDate(membership.getStartDate())
                    .endDate(membership.getEndDate())
                    .build());
        }
        dto.setTeamMemberships(memberships);
        return dto;
    }
}
