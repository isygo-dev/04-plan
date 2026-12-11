package eu.isygoit.service;

import eu.isygoit.com.rest.service.tenancy.ICrudTenantServiceOperations;
import eu.isygoit.model.EmployeeContract;

public interface IEmployeeContractService extends ICrudTenantServiceOperations<Long, EmployeeContract> {
}
