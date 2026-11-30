package eu.isygoit.api;

import eu.isygoit.com.rest.api.IMappedImageApi;
import eu.isygoit.dto.data.ServiceDto;

/**
 * Image API for {@link eu.isygoit.model.Service}.
 * <p>Mirrors {@link StudentImageServiceApi} for consistency across the maintenancesupply domain.
 */
public interface ServiceImageServiceApi extends IMappedImageApi<Long, ServiceDto> {
}