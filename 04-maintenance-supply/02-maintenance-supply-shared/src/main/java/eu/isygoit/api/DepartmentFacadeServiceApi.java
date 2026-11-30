package eu.isygoit.api;

/**
 * Aggregated API surface for the Department module.
 * <p>Mirrors {@link StudentFacadeServiceApi} for consistency across the maintenancesupply domain.
 */
public interface DepartmentFacadeServiceApi extends DepartmentServiceApi,
        DepartmentMultiFileServiceApi,
        DepartmentFileServiceApi,
        DepartmentImageServiceApi {
}