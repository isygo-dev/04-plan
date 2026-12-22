package eu.isygoit.repository;

import eu.isygoit.model.Material;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface MaterialRepository extends JpaPagingAndSortingTenantAndCodeAssignableRepository<Material, Long> {

    Optional<Material> findByTenantIgnoreCaseAndCodeIgnoreCase(String tenant, String code);

    Optional<Material> findByTenantIgnoreCaseAndSiteIdAndNameIgnoreCase(String tenant, Long siteId, String name);

    Optional<Material> findByTenantIgnoreCaseAndId(String tenant, Long id);

    List<Material> findByTenantIgnoreCaseAndSiteId(String tenant, Long siteId);
}
