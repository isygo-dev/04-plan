package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.Machine;
import eu.isygoit.model.Site;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.remote.aps.ApsUnavailableException;
import eu.isygoit.repository.MachineRepository;
import eu.isygoit.repository.SiteRepository;
import eu.isygoit.service.IMachineService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;
import eu.isygoit.dto.data.LineUsageDto;

@Slf4j
@Service
@Transactional
@InjectCodeGen(value = NextCodeService.class)
@InjectRepository(value = MachineRepository.class)
public class MachineService extends CodeAssignableTenantService<Long, Machine, MachineRepository>
        implements IMachineService {

    private final SiteRepository siteRepository;
    private final ProductionModelClient production;

    /**
     * Without the production client (unit tests): no production check is made on deactivation.
     */
    public MachineService(SiteRepository siteRepository) {
        this(siteRepository, null);
    }

    @Autowired
    public MachineService(SiteRepository siteRepository, ProductionModelClient production) {
        this.siteRepository = siteRepository;
        this.production = production;
    }

    @Override
    public Machine create(String tenant, Machine machine) {
        if (machine != null) {
            machine.setId(null);
        }
        prepareReferences(tenant, machine);
        return super.create(tenant, machine);
    }

    @Override
    public Machine update(String tenant, Machine machine) {
        prepareReferences(tenant, machine);
        if (Boolean.FALSE.equals(machine.getActive()) && machine.getId() != null
                && findById(tenant, machine.getId()).map(Machine::getActive).filter(Boolean.TRUE::equals).isPresent()) {
            ensureNotUsedByProduction(machine);
        }
        return super.update(tenant, machine);
    }

    /**
     * A machine used by active production lines (APS) cannot be deactivated: the lines would lose a machine silently.
     * When APS cannot be reached the deactivation proceeds and a warning is logged.
     */
    private void ensureNotUsedByProduction(Machine machine) {
        if (production == null || machine.getId() == null) {
            return;
        }
        List<LineUsageDto> usage;
        try {
            usage = production.machineUsage(machine.getId());
        } catch (ApsUnavailableException exception) {
            log.warn("Production use of machine {} could not be checked before its deactivation: {}",
                    machine.getId(), exception.getMessage());
            return;
        }
        if (!usage.isEmpty()) {
            String lines = usage.stream().map(LineUsageDto::getLineName).sorted().collect(Collectors.joining(", "));
            throw new BadRequestException("The machine " + machine.getName()
                    + " is used by active production lines (" + lines
                    + "). Remove it from these lines before deactivating it.");
        }
    }

    private void prepareReferences(String tenant, Machine machine) {
        if (machine == null || machine.getSite() == null || machine.getSite().getId() == null) {
            throw new BadRequestException("A site is required for the machine.");
        }
        Site site = siteRepository.findByTenantIgnoreCaseAndId(tenant, machine.getSite().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected site is unavailable for this tenant."));
        machine.setSite(site);
        if (machine.getCapacity() == null) {
            machine.setCapacity(1);
        }
        if (machine.getCapacity() < 1) {
            throw new BadRequestException("The machine capacity must be at least 1.");
        }
        if (machine.getHourlyRate() != null && machine.getHourlyRate().compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("The machine hourly rate cannot be negative.");
        }
    }

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(Machine.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("MAC")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    @Override
    public void delete(String tenant, Long id) {
        Machine machine = findById(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Machine not found with id: " + id));
        if (Boolean.TRUE.equals(machine.getActive())) {
            ensureNotUsedByProduction(machine);
            machine.setActive(false);
            super.update(tenant, machine);
            log.info("Deactivated machine {} for tenant {}", id, tenant);
        }
    }

    @Override
    public void deleteBatch(String tenant, List<Machine> machines) {
        for (Machine machine : machines) {
            delete(tenant, machine.getId());
        }
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Machine> createBatch(String tenant, java.util.List<Machine> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Machine> updateBatch(String tenant, java.util.List<Machine> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }
}
