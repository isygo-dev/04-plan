package eu.isygoit.api;

/**
 * Aggregated API surface for the Employee module.
 * <p>
 * Mirrors {@link InstitutionFacadeServiceApi} for consistency across the workforce domain.
 */
public interface EmployeeFacadeServiceApi extends EmployeeServiceApi,
        EmployeeMultiFileServiceApi,
        EmployeeFileServiceApi,
        EmployeeImageServiceApi {
}