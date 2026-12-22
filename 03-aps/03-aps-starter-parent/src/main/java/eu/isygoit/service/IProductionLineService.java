package eu.isygoit.service;

import eu.isygoit.com.rest.service.tenancy.ICrudTenantServiceOperations;
import eu.isygoit.model.ProductionLine;

public interface IProductionLineService extends ICrudTenantServiceOperations<Long, ProductionLine> {
    void updateConditionalDependency(String tenant, Long downstreamLineId, Long upstreamLineId, boolean satisfied);
}
