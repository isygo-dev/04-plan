package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.CoverageRequirementServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.CoverageRequirementDto;
import eu.isygoit.dto.data.CoverageWeekDeriveDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.CoverageRequirementMapper;
import eu.isygoit.model.CoverageRequirement;
import eu.isygoit.service.impl.CoverageRequirementService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@Slf4j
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
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        log.debug("Deriving weekly coverage requirements from week={} for target={}..{} tenant={}",
                request == null ? null : request.getSourceWeekStart(),
                request == null ? null : request.getTargetStart(),
                request == null ? null : request.getTargetEnd(), senderTenant);
        try {
            List<CoverageRequirementDto> result = requirementService.deriveWeek(senderTenant, request).stream()
                    .map(requirementMapper::entityToDto).toList();
            log.info("Successfully derived {} weekly coverage requirements tenant={}", result.size(), senderTenant);
            return result;
        } catch (RuntimeException e) {
            log.error("Failed to derive weekly coverage requirements tenant={}", senderTenant, e);
            throw e;
        }
    }
}
