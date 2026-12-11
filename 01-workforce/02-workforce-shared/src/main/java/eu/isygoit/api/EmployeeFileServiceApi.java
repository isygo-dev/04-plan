package eu.isygoit.api;

import eu.isygoit.com.rest.api.IMappedFileApi;
import eu.isygoit.dto.data.EmployeeDto;

/**
 * Single-file API for {@link eu.isygoit.model.Employee}.
 * <p>
 * Mirrors {@link InstitutionFileServiceApi} for consistency across the workforce domain.
 */
public interface EmployeeFileServiceApi extends IMappedFileApi<Long, EmployeeDto> {
}