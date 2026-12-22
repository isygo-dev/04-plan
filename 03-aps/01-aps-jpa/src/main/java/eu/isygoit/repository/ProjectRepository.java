package eu.isygoit.repository;

import eu.isygoit.model.Project;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectRepository extends JpaPagingAndSortingTenantAndCodeAssignableRepository<Project, Long> {

    Optional<Project> findByTenantIgnoreCaseAndId(String tenant, Long id);

    Optional<Project> findByTenantIgnoreCaseAndCodeIgnoreCase(String tenant, String code);

    Optional<Project> findByTenantIgnoreCaseAndSiteIdAndNameIgnoreCase(String tenant, Long siteId, String name);

    List<Project> findByTenantIgnoreCaseAndSiteId(String tenant, Long siteId);
}
