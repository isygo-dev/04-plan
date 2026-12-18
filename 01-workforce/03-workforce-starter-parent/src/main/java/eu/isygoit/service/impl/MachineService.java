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
import eu.isygoit.repository.MachineRepository;
import eu.isygoit.repository.SiteRepository;
import eu.isygoit.service.IMachineService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@Transactional
@InjectCodeGen(value = NextCodeService.class)
@InjectRepository(value = MachineRepository.class)
public class MachineService extends CodeAssignableTenantService<Long, Machine, MachineRepository>
        implements IMachineService {

    private final SiteRepository siteRepository;

    public MachineService(SiteRepository siteRepository) {
        this.siteRepository = siteRepository;
    }

    @Override
    public Machine create(String tenant, Machine machine) {
        prepareReferences(tenant, machine);
        return super.create(tenant, machine);
    }

    @Override
    public Machine update(String tenant, Machine machine) {
        prepareReferences(tenant, machine);
        return super.update(tenant, machine);
    }

    private void prepareReferences(String tenant, Machine machine) {
        if (machine == null || machine.getSite() == null || machine.getSite().getId() == null) {
            throw new BadRequestException("A site is required for the machine.");
        }
        Site site = siteRepository.findByTenantIgnoreCaseAndId(tenant, machine.getSite().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected site is unavailable for this tenant."));
        machine.setSite(site);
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
}
