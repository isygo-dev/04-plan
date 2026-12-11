package eu.isygoit.api;

import eu.isygoit.com.rest.api.IMappedMultiFileApi;
import eu.isygoit.dto.data.EmployeeLinkedFileDto;

/**
 * Multi-file API for {@link eu.isygoit.model.Employee}.
 * <p>
 * Mirrors {@link InstitutionMultiFileServiceApi} for consistency across the workforce domain.
 */
public interface EmployeeMultiFileServiceApi extends IMappedMultiFileApi<EmployeeLinkedFileDto, Long> {
}