package eu.isygoit.service;

import eu.isygoit.com.rest.service.tenancy.ICrudTenantServiceOperations;
import eu.isygoit.model.Machine;

public interface IMachineService extends ICrudTenantServiceOperations<Long, Machine> {
}
