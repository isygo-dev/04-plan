package eu.isygoit.service;

import eu.isygoit.com.rest.service.tenancy.IFileTenantServiceOperations;
import eu.isygoit.model.Employee;

/**
 * Single-file upload / retrieval service for {@link Employee}.
 * <p>
 * Mirrors {@link IInstitutionFileService} for consistency across the workforce domain.
 */
public interface IEmployeeFileService extends IFileTenantServiceOperations<Long, Employee> {
}