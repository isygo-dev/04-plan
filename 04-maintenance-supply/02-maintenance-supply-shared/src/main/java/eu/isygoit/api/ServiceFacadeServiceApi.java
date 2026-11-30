package eu.isygoit.api;

/**
 * Aggregated API surface for the Service module.
 * <p>Mirrors {@link StudentFacadeServiceApi} for consistency across the maintenancesupply domain.
 */
public interface ServiceFacadeServiceApi extends ServiceServiceApi,
        ServiceMultiFileServiceApi,
        ServiceFileServiceApi,
        ServiceImageServiceApi {
}