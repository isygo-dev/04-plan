package eu.isygoit.repository;

import eu.isygoit.model.SetupMatrixEntry;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SetupMatrixEntryRepository
        extends JpaPagingAndSortingTenantAssignableRepository<SetupMatrixEntry, Long> {

    List<SetupMatrixEntry> findByTenantIgnoreCaseAndSiteIdOrderByFromClassAscToClassAsc(
            String tenant, Long siteId);

    Optional<SetupMatrixEntry> findByTenantIgnoreCaseAndId(String tenant, Long id);

    Optional<SetupMatrixEntry> findByTenantIgnoreCaseAndSiteIdAndFromClassIgnoreCaseAndToClassIgnoreCase(
            String tenant, Long siteId, String fromClass, String toClass);
}
