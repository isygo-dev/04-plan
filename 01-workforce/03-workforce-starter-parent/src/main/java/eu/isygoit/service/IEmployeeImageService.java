package eu.isygoit.service;

import eu.isygoit.com.rest.controller.impl.tenancy.IImageTenantServiceOperations;
import eu.isygoit.model.Employee;

/**
 * Image upload / retrieval service for {@link Employee}.
 * <p>
 * Mirrors {@link IInstitutionImageService} for consistency across the workforce domain.
 */
public interface IEmployeeImageService extends IImageTenantServiceOperations<Long, Employee> {
}