package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.WorkforceRuleType;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.RuleSet;
import eu.isygoit.model.WorkforceRule;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.repository.RuleSetRepository;
import eu.isygoit.service.IRuleSetService;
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
@InjectRepository(value = RuleSetRepository.class)
public class RuleSetService extends CodeAssignableTenantService<Long, RuleSet, RuleSetRepository>
        implements IRuleSetService {

    private eu.isygoit.config.WorkforcePlanningProperties planning = new eu.isygoit.config.WorkforcePlanningProperties();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setPlanningProperties(eu.isygoit.config.WorkforcePlanningProperties planning) {
        this.planning = planning;
    }

    private final RuleSetRepository ruleSetRepository;

    public RuleSetService(RuleSetRepository ruleSetRepository) {
        this.ruleSetRepository = ruleSetRepository;
    }

    @Override
    public RuleSet create(String tenant, RuleSet ruleSet) {
        if (ruleSet != null) {
            ruleSet.setId(null);
        }
        validateRules(ruleSet);
        validateBreakSettings(ruleSet);
        applyBreakDefaults(ruleSet, planning);
        ruleSet.setVersion(1);
        ruleSet.setLocked(false);
        return super.create(tenant, ruleSet);
    }

    @Override
    public RuleSet update(String tenant, RuleSet ruleSet) {
        if (ruleSet == null || ruleSet.getId() == null) {
            throw new BadRequestException("A rule-set id is required for update.");
        }
        RuleSet current = ruleSetRepository.findByTenantIgnoreCaseAndId(tenant, ruleSet.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Rule set not found with id: " + ruleSet.getId()));
        validateRules(ruleSet);
        validateBreakSettings(ruleSet);
        Boolean active = ruleSet.getActive() == null ? current.getActive() : ruleSet.getActive();
        current.setLocked(true);
        current.setActive(false);
        ruleSetRepository.save(current);

        RuleSet nextVersion = RuleSet.builder()
                .tenant(tenant)
                .name(ruleSet.getName() == null ? current.getName() : ruleSet.getName())
                .version(nextVersion(current.getVersion()))
                .indicative(ruleSet.getIndicative() == null ? current.getIndicative() : ruleSet.getIndicative())
                .locked(false)
                .active(active)
                .breakLoadMode(ruleSet.getBreakLoadMode() == null ? current.getBreakLoadMode()
                        : ruleSet.getBreakLoadMode())
                .breakCoveragePolicy(ruleSet.getBreakCoveragePolicy() == null ? current.getBreakCoveragePolicy()
                        : ruleSet.getBreakCoveragePolicy())
                .breakStaggerWindowMinutes(ruleSet.getBreakStaggerWindowMinutes() == null
                        ? current.getBreakStaggerWindowMinutes() : ruleSet.getBreakStaggerWindowMinutes())
                .breakMinPresentPercent(ruleSet.getBreakMinPresentPercent() == null
                        ? current.getBreakMinPresentPercent() : ruleSet.getBreakMinPresentPercent())
                .rules(ruleSet.getRules().stream().map(rule -> WorkforceRule.builder()
                        .type(rule.getType())
                        .value(rule.getValue())
                        .build()).toList())
                .build();
        return super.create(tenant, nextVersion);
    }

    /** Break settings must stay in their documented ranges (stagger window 0-180 minutes, presence 0-100 %). */
    static void validateBreakSettings(RuleSet ruleSet) {
        Integer window = ruleSet.getBreakStaggerWindowMinutes();
        if (window != null && (window < 0 || window > 180)) {
            throw new BadRequestException("The break stagger window must be between 0 and 180 minutes.");
        }
        Integer percent = ruleSet.getBreakMinPresentPercent();
        if (percent != null && (percent < 0 || percent > 100)) {
            throw new BadRequestException("The share of operators that stay present must be between 0 and 100 percent.");
        }
    }

    /** Fills the settings the caller left empty with the historic behaviour. */
    static void applyBreakDefaults(RuleSet ruleSet) {
        applyBreakDefaults(ruleSet, new eu.isygoit.config.WorkforcePlanningProperties());
    }

    static void applyBreakDefaults(RuleSet ruleSet, eu.isygoit.config.WorkforcePlanningProperties planning) {
        if (ruleSet.getBreakLoadMode() == null) {
            ruleSet.setBreakLoadMode(eu.isygoit.enums.BreakLoadMode.IGNORE);
        }
        if (ruleSet.getBreakCoveragePolicy() == null) {
            ruleSet.setBreakCoveragePolicy(eu.isygoit.enums.BreakCoveragePolicy.MACHINE_STOPS);
        }
        if (ruleSet.getBreakStaggerWindowMinutes() == null) {
            ruleSet.setBreakStaggerWindowMinutes(planning.getDefaultBreakStaggerWindowMinutes());
        }
        if (ruleSet.getBreakMinPresentPercent() == null) {
            ruleSet.setBreakMinPresentPercent(planning.getDefaultBreakMinPresentPercent());
        }
    }

    static int nextVersion(Integer currentVersion) {
        if (currentVersion == null || currentVersion < 1) {
            throw new BadRequestException("The current rule-set version is invalid.");
        }
        try {
            return Math.incrementExact(currentVersion);
        } catch (ArithmeticException exception) {
            throw new BadRequestException("The rule-set version cannot be incremented further.");
        }
    }

    private void validateRules(RuleSet ruleSet) {
        if (ruleSet == null || ruleSet.getRules() == null || ruleSet.getRules().isEmpty()) {
            throw new BadRequestException("A rule set must contain at least one configured rule.");
        }
        Set<WorkforceRuleType> seen = new HashSet<>();
        for (WorkforceRule rule : ruleSet.getRules()) {
            if (rule == null || rule.getType() == null || rule.getValue() == null) {
                throw new BadRequestException("Every rule needs a supported type and a value.");
            }
            if (!seen.add(rule.getType())) {
                throw new BadRequestException("A rule type may only appear once in a rule set.");
            }
            int value = rule.getValue();
            int min = minimum(rule.getType());
            int max = maximum(rule.getType());
            if (value < min || value > max) {
                throw new BadRequestException("Rule " + rule.getType() + " must be between " + min + " and " + max + ".");
            }
        }
        Integer contractMinimum = valueFor(ruleSet, WorkforceRuleType.H09_MIN_CONTRACT_HOURS);
        Integer contractMaximum = valueFor(ruleSet, WorkforceRuleType.H09_MAX_CONTRACT_HOURS);
        if (contractMinimum != null && contractMaximum != null && contractMinimum > contractMaximum) {
            throw new BadRequestException("Minimum contract hours cannot exceed maximum contract hours.");
        }
    }

    private Integer valueFor(RuleSet ruleSet, WorkforceRuleType type) {
        return ruleSet.getRules().stream().filter(rule -> rule.getType() == type)
                .map(WorkforceRule::getValue).findFirst().orElse(null);
    }

    private int minimum(WorkforceRuleType type) {
        return type == WorkforceRuleType.H09_MIN_CONTRACT_HOURS
                || type == WorkforceRuleType.MAX_NIGHT_SHIFTS_PER_WEEK ? 0 : 1;
    }

    private int maximum(WorkforceRuleType type) {
        return switch (type) {
            case H05_MIN_REST_HOURS, H06_MAX_DAILY_HOURS -> 24;
            case H08_MIN_WEEKLY_REST_HOURS -> 168;
            case H06_MAX_WEEKLY_HOURS, H09_MIN_CONTRACT_HOURS, H09_MAX_CONTRACT_HOURS -> 168;
            case H07_MAX_CONSECUTIVE_DAYS -> 14;
            case MAX_NIGHT_SHIFTS_PER_WEEK -> 7;
        };
    }

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(RuleSet.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("RUL")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    @Override
    public void delete(String tenant, Long id) {
        RuleSet ruleSet = ruleSetRepository.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Rule set not found with id: " + id));
        if (Boolean.TRUE.equals(ruleSet.getLocked())) {
            throw new BadRequestException("A rule set used by a schedule cannot be deleted.");
        }
        if (Boolean.TRUE.equals(ruleSet.getActive())) {
            ruleSet.setActive(false);
            super.update(tenant, ruleSet);
        }
    }

    @Override
    public void deleteBatch(String tenant, List<RuleSet> ruleSets) {
        for (RuleSet ruleSet : ruleSets) {
            delete(tenant, ruleSet.getId());
        }
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<RuleSet> createBatch(String tenant, java.util.List<RuleSet> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<RuleSet> updateBatch(String tenant, java.util.List<RuleSet> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }
}
