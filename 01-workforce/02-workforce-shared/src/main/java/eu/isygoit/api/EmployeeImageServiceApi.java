package eu.isygoit.api;

import eu.isygoit.com.rest.api.IMappedImageApi;
import eu.isygoit.dto.data.EmployeeDto;

/**
 * Image API for {@link eu.isygoit.model.Employee}.
 * <p>
 * Mirrors {@link InstitutionImageServiceApi} for consistency across the pilot domain.
 */
public interface EmployeeImageServiceApi extends IMappedImageApi<Long, EmployeeDto> {
}