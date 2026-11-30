package eu.isygoit.api;

/**
 * Aggregated API surface for the Student module.
 * <p>
 * Mirrors {@link InstitutionFacadeServiceApi} for consistency across the maintenancesupply domain.
 */
public interface StudentFacadeServiceApi extends StudentServiceApi,
        StudentMultiFileServiceApi,
        StudentFileServiceApi,
        StudentImageServiceApi {
}