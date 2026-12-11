package eu.isygoit.service;

import eu.isygoit.com.rest.service.tenancy.ICrudTenantServiceOperations;
import eu.isygoit.model.Employee;

import java.util.List;

/**
 * CRUD service for {@link Employee}.
 * <p>
 * Mirrors {@link IInstitutionService} for consistency across the workforce domain.
 */
public interface IEmployeeService extends ICrudTenantServiceOperations<Long, Employee> {

}
