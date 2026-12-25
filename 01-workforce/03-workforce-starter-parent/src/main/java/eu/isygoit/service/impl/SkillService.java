package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.Skill;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.repository.ScheduleRepository;
import eu.isygoit.repository.SkillRepository;
import eu.isygoit.service.ISkillService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@Transactional
@InjectRepository(value = SkillRepository.class)
@InjectCodeGen(value = NextCodeService.class)
public class SkillService extends CodeAssignableTenantService<Long, Skill, SkillRepository>
        implements ISkillService {

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(Skill.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("SKL")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    @Override
    public void delete(String tenant, Long id) {
        Skill skill = findById(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Skill not found with id: " + id));
        if (Boolean.TRUE.equals(skill.getActive())) {
            skill.setActive(false);
            super.update(tenant, skill);
            log.info("Deactivated skill {} for tenant {}", id, tenant);
        }
    }

    @Override
    public void deleteBatch(String tenant, List<Skill> skills) {
        for (Skill skill : skills) {
            delete(tenant, skill.getId());
        }
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public Skill create(String tenant, Skill value) {
        if (value != null) {
            value.setId(null);
        }
        return super.create(tenant, value);
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Skill> createBatch(String tenant, java.util.List<Skill> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Skill> updateBatch(String tenant, java.util.List<Skill> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }
}
