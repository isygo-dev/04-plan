package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.Position;
import eu.isygoit.model.Site;
import eu.isygoit.model.Skill;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.repository.PositionRepository;
import eu.isygoit.repository.SiteRepository;
import eu.isygoit.repository.SkillRepository;
import eu.isygoit.service.IPositionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@Transactional
@InjectCodeGen(value = NextCodeService.class)
@InjectRepository(value = PositionRepository.class)
public class PositionService extends CodeAssignableTenantService<Long, Position, PositionRepository>
        implements IPositionService {

    private final SiteRepository siteRepository;
    private final SkillRepository skillRepository;

    public PositionService(SiteRepository siteRepository, SkillRepository skillRepository) {
        this.siteRepository = siteRepository;
        this.skillRepository = skillRepository;
    }

    @Override
    public Position create(String tenant, Position position) {
        if (position != null) {
            position.setId(null);
        }
        prepareReferences(tenant, position);
        return super.create(tenant, position);
    }

    @Override
    public Position update(String tenant, Position position) {
        prepareReferences(tenant, position);
        return super.update(tenant, position);
    }

    private void prepareReferences(String tenant, Position position) {
        if (position == null || position.getSite() == null || position.getSite().getId() == null) {
            throw new BadRequestException("A site is required for the position.");
        }
        Site site = siteRepository.findByTenantIgnoreCaseAndId(tenant, position.getSite().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected site is unavailable for this tenant."));
        position.setSite(site);

        Set<Skill> skills = new HashSet<>();
        if (position.getRequiredSkills() != null) {
            for (Skill requestedSkill : position.getRequiredSkills()) {
                if (requestedSkill == null || requestedSkill.getId() == null) {
                    throw new BadRequestException("Every required skill must have an id.");
                }
                Skill skill = skillRepository.findByTenantIgnoreCaseAndId(tenant, requestedSkill.getId())
                        .filter(value -> Boolean.TRUE.equals(value.getActive()))
                        .orElseThrow(() -> new BadRequestException(
                                "A selected skill is unavailable for this tenant."));
                skills.add(skill);
            }
        }
        position.setRequiredSkills(skills);
    }

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(Position.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("POS")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    @Override
    public void delete(String tenant, Long id) {
        Position position = findById(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Position not found with id: " + id));
        if (Boolean.TRUE.equals(position.getActive())) {
            position.setActive(false);
            super.update(tenant, position);
            log.info("Deactivated position {} for tenant {}", id, tenant);
        }
    }

    @Override
    public void deleteBatch(String tenant, List<Position> positions) {
        for (Position position : positions) {
            delete(tenant, position.getId());
        }
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Position> createBatch(String tenant, java.util.List<Position> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Position> updateBatch(String tenant, java.util.List<Position> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }
}
