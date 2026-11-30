package eu.isygoit.api;

/**
 * Aggregated API surface for the Parent module.
 * <p>
 * Mirrors {@link InstitutionFacadeServiceApi} for consistency across the maintenancesupply domain.
 */
public interface ParentFacadeServiceApi extends ParentServiceApi,
        ParentMultiFileServiceApi,
        ParentFileServiceApi,
        ParentImageServiceApi {
}