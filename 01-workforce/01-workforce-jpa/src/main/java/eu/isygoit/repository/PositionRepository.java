package eu.isygoit.repository;

import eu.isygoit.model.Position;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PositionRepository extends JpaPagingAndSortingTenantAndCodeAssignableRepository<Position, Long> {
    Optional<Position> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
