package eu.isygoit.api;

/**
 * Aggregated API surface for the Department module.
 * <p>Mirrors {@link StudentFacadeServiceApi} for consistency across the aps domain.
 */
public interface DepartmentFacadeServiceApi extends DepartmentServiceApi,
        DepartmentMultiFileServiceApi,
        DepartmentFileServiceApi,
        DepartmentImageServiceApi {
}