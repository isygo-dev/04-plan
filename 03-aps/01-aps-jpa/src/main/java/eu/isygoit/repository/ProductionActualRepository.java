package eu.isygoit.repository;

import eu.isygoit.model.ProductionActual;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAssignableRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductionActualRepository
        extends JpaPagingAndSortingTenantAssignableRepository<ProductionActual, Long> {

    Optional<ProductionActual> findByTenantIgnoreCaseAndId(String tenant, Long id);

    Optional<ProductionActual> findByTenantIgnoreCaseAndLine_IdAndWorkDateAndShiftTemplateId(
            String tenant, Long lineId, LocalDate workDate, Long shiftTemplateId);

    List<ProductionActual> findByTenantIgnoreCaseAndLine_IdOrderByWorkDateDescShiftTemplateIdAsc(
            String tenant, Long lineId);

    List<ProductionActual> findByTenantIgnoreCaseAndLine_SiteIdOrderByWorkDateDesc(
            String tenant, Long siteId);

    List<ProductionActual> findByTenantIgnoreCaseOrderByWorkDateDesc(String tenant);
}
