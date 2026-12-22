package eu.isygoit.repository;

import eu.isygoit.model.ProductionLine;
import eu.isygoit.enums.LineMaterialDirection;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductionLineRepository
        extends JpaPagingAndSortingTenantAndCodeAssignableRepository<ProductionLine, Long> {

    Optional<ProductionLine> findByTenantIgnoreCaseAndId(String tenant, Long id);

    Optional<ProductionLine> findByTenantIgnoreCaseAndCodeIgnoreCase(String tenant, String code);

    Optional<ProductionLine> findByTenantIgnoreCaseAndSiteIdAndNameIgnoreCase(String tenant, Long siteId, String name);

    List<ProductionLine> findByTenantIgnoreCaseAndProjectId(String tenant, Long projectId);

    List<ProductionLine> findByTenantIgnoreCaseAndSiteId(String tenant, Long siteId);

    @Query("select distinct l from ProductionLine l join l.materialFlows f "
            + "where lower(l.tenant) = lower(:tenant) and l.active = true "
            + "and f.materialId = :materialId and f.direction = :direction")
    List<ProductionLine> findActiveByMaterialFlow(@Param("tenant") String tenant,
                                                  @Param("materialId") Long materialId,
                                                  @Param("direction") LineMaterialDirection direction);

    @Query("select distinct l from ProductionLine l join l.materialFlows f "
            + "where lower(l.tenant) = lower(:tenant) and f.materialId = :materialId")
    List<ProductionLine> findByMaterialFlow(@Param("tenant") String tenant,
                                            @Param("materialId") Long materialId);

    /**
     * The lines that declare a dependency on the given upstream line.
     */
    @Query("select distinct l from ProductionLine l join l.dependencies d "
            + "where lower(l.tenant) = lower(:tenant) and d.upstreamLineId = :upstreamId")
    List<ProductionLine> findDependents(@Param("tenant") String tenant, @Param("upstreamId") Long upstreamId);

    /**
     * The active lines that use the given Workforce machine in one of their machine needs.
     */
    @Query("select distinct l from ProductionLine l join l.needMachines m "
            + "where lower(l.tenant) = lower(:tenant) and l.active = true and m.machineId = :machineId")
    List<ProductionLine> findActiveByMachine(@Param("tenant") String tenant, @Param("machineId") Long machineId);
}
