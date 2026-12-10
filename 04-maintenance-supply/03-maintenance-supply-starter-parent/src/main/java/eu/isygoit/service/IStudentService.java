package eu.isygoit.service;

import eu.isygoit.com.rest.service.tenancy.ICrudTenantServiceOperations;
import eu.isygoit.model.Student;

import java.util.List;

/**
 * CRUD service for {@link Student}.
 * <p>
 * Mirrors {@link IInstitutionService} for consistency across the maintenance domain.
 */
public interface IStudentService extends ICrudTenantServiceOperations<Long, Student> {

}
