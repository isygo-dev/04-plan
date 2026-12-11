package eu.isygoit.service;

import eu.isygoit.com.rest.service.tenancy.ICrudTenantServiceOperations;
import eu.isygoit.dto.data.CoverageWeekDeriveDto;
import eu.isygoit.model.CoverageRequirement;

import java.time.LocalDate;
import java.util.List;

public interface ICoverageRequirementService extends ICrudTenantServiceOperations<Long, CoverageRequirement> {
    CoverageAssessment assess(String tenant, CoverageRequirement requirement, LocalDate planningDate);
    List<CoverageRequirement> deriveWeek(String tenant, CoverageWeekDeriveDto request);

    record CoverageAssessment(int qualifiedEmployeeCount, boolean warning) {
    }
}
