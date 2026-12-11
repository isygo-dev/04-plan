package eu.isygoit.repository;

import eu.isygoit.model.Skill;
import eu.isygoit.repository.tenancy.JpaPagingAndSortingTenantAndCodeAssignableRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SkillRepository extends JpaPagingAndSortingTenantAndCodeAssignableRepository<Skill, Long> {
    Optional<Skill> findByTenantIgnoreCaseAndId(String tenant, Long id);
}
