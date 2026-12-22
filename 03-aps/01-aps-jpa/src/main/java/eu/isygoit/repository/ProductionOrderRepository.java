package eu.isygoit.repository;

import eu.isygoit.enums.ProductionOrderStatus;
import eu.isygoit.model.ProductionOrder;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductionOrderRepository
        extends JpaPagingAndSortingTenantAndCodeAssignableRepository<ProductionOrder, Long> {

    Optional<ProductionOrder> findByTenantIgnoreCaseAndId(String tenant, Long id);

    Optional<ProductionOrder> findByTenantIgnoreCaseAndReferenceIgnoreCase(String tenant, String reference);

    Optional<ProductionOrder> findByTenantIgnoreCaseAndSiteIdAndReferenceIgnoreCase(String tenant, Long siteId,
                                                                                      String reference);

    List<ProductionOrder> findByTenantIgnoreCaseAndSiteId(String tenant, Long siteId);

    List<ProductionOrder> findByTenantIgnoreCaseAndProjectIdAndStatusIn(String tenant, Long projectId,
                                                                        Collection<ProductionOrderStatus> statuses);

    List<ProductionOrder> findByTenantIgnoreCaseAndLineIdAndStatusIn(String tenant, Long lineId,
                                                                     Collection<ProductionOrderStatus> statuses);
}
