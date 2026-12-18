package eu.isygoit.service;

import eu.isygoit.com.rest.service.tenancy.ICrudTenantServiceOperations;
import eu.isygoit.model.MachineShiftRequirement;

public interface IMachineShiftRequirementService
        extends ICrudTenantServiceOperations<Long, MachineShiftRequirement> {
}
