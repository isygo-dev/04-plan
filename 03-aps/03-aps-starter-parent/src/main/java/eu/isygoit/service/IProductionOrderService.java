package eu.isygoit.service;

import eu.isygoit.com.rest.service.tenancy.ICrudTenantServiceOperations;
import eu.isygoit.model.ProductionOrder;

public interface IProductionOrderService extends ICrudTenantServiceOperations<Long, ProductionOrder> {
}
