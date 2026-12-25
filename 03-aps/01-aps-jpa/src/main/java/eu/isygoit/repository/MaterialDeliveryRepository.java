package eu.isygoit.repository;

import eu.isygoit.model.MaterialDelivery;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface MaterialDeliveryRepository
        extends JpaPagingAndSortingTenantAssignableRepository<MaterialDelivery, Long> {

    Optional<MaterialDelivery> findByTenantIgnoreCaseAndReferenceIgnoreCase(String tenant, String reference);

    Optional<MaterialDelivery> findByTenantIgnoreCaseAndId(String tenant, Long id);

    boolean existsByTenantIgnoreCaseAndMaterial_Id(String tenant, Long materialId);

    List<MaterialDelivery> findByTenantIgnoreCaseAndMaterial_SiteIdOrderByDeliveryDateAsc(String tenant, Long siteId);
}
