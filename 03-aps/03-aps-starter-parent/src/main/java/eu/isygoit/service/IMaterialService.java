package eu.isygoit.service;

import eu.isygoit.com.rest.service.tenancy.ICrudTenantServiceOperations;
import eu.isygoit.model.Material;

public interface IMaterialService extends ICrudTenantServiceOperations<Long, Material> {
}
