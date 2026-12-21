package eu.isygoit.repository;

import eu.isygoit.model.ProductionEvent;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductionEventRepository
        extends JpaPagingAndSortingTenantAssignableRepository<ProductionEvent, Long> {

    Optional<ProductionEvent> findByTenantIgnoreCaseAndId(String tenant, Long id);

    List<ProductionEvent> findByTenantIgnoreCaseAndScheduleIdOrderByOccurredAtDesc(String tenant, Long scheduleId);
}
