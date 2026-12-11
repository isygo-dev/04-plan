package eu.isygoit.service;

import eu.isygoit.com.rest.service.tenancy.IMultiFileTenantServiceOperations;
import eu.isygoit.model.Employee;

/**
 * Multi-file upload / retrieval service for {@link Employee}.
 * <p>
 * Mirrors {@link IInstitutionMultiFileService} for consistency across the workforce domain.
 */
public interface IEmployeeMultiFileService extends IMultiFileTenantServiceOperations<Long, Employee> {
}