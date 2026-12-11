package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.CoverageRequirementServiceApi;
import eu.isygoit.audit.TenantContext;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.CoverageRequirementDto;
import eu.isygoit.dto.data.CoverageWeekDeriveDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.CoverageRequirementMapper;
import eu.isygoit.model.CoverageRequirement;
import eu.isygoit.service.impl.CoverageRequirementService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/private/coverage-requirement")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class, mapper = CoverageRequirementMapper.class,
        minMapper = CoverageRequirementMapper.class, service = CoverageRequirementService.class)
public class CoverageRequirementController extends MappedCrudTenantController<Long, CoverageRequirement,
        CoverageRequirementDto, CoverageRequirementDto, CoverageRequirementService>
        implements CoverageRequirementServiceApi {
    private final CoverageRequirementMapper requirementMapper;
    private final CoverageRequirementService requirementService;

    public CoverageRequirementController(CoverageRequirementMapper requirementMapper,
                                         CoverageRequirementService requirementService) {
        this.requirementMapper = requirementMapper;
        this.requirementService = requirementService;
    }

    @Override
    public CoverageRequirementDto assess(CoverageRequirementDto dto) {
        CoverageRequirement requirement = requirementMapper.dtoToEntity(dto);
        var assessment = requirementService.assess(requestContextService().getCurrentContext().getSenderTenant(), requirement,
                dto.getStartDate());
        dto.setQualifiedEmployeeCount(assessment.qualifiedEmployeeCount());
        dto.setQualifiedEmployeeWarning(assessment.warning());
        return dto;
    }

    @Override
    public List<CoverageRequirementDto> deriveWeek(CoverageWeekDeriveDto request) {
        return requirementService.deriveWeek(requestContextService().getCurrentContext().getSenderTenant(), request).stream()
                .map(requirementMapper::entityToDto).toList();
    }
}
