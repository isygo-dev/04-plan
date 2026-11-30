package eu.isygoit.api;

import eu.isygoit.com.rest.api.IMappedImageApi;
import eu.isygoit.dto.data.StudentDto;

/**
 * Image API for {@link eu.isygoit.model.Student}.
 * <p>
 * Mirrors {@link InstitutionImageServiceApi} for consistency across the maintenancesupply domain.
 */
public interface StudentImageServiceApi extends IMappedImageApi<Long, StudentDto> {
}