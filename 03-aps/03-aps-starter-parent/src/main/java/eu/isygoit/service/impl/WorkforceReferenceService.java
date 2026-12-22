package eu.isygoit.service.impl;

import eu.isygoit.exception.BadRequestException;
import eu.isygoit.remote.workforce.WorkforceMachineFeignService;
import eu.isygoit.remote.workforce.WorkforceMachineRef;
import eu.isygoit.remote.workforce.WorkforceShiftTemplateFeignService;
import eu.isygoit.remote.workforce.WorkforceShiftTemplateRef;
import eu.isygoit.remote.workforce.WorkforceSiteFeignService;
import eu.isygoit.remote.workforce.WorkforceSiteRef;
import eu.isygoit.remote.workforce.WorkforceSkillFeignService;
import eu.isygoit.remote.workforce.WorkforceSkillRef;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Validates the Workforce objects referenced by production data (site, machines, skills, shift templates). A reference
 * is never saved without being validated: when Workforce cannot be reached the caller receives a clear error.
 */
@Slf4j
@Service
public class WorkforceReferenceService {

    private final WorkforceSiteFeignService sites;
    private final WorkforceMachineFeignService machines;
    private final WorkforceSkillFeignService skills;
    private final WorkforceShiftTemplateFeignService shifts;

    public WorkforceReferenceService(WorkforceSiteFeignService sites, WorkforceMachineFeignService machines,
                                     WorkforceSkillFeignService skills, WorkforceShiftTemplateFeignService shifts) {
        this.sites = sites;
        this.machines = machines;
        this.skills = skills;
        this.shifts = shifts;
    }

    /**
     * @param siteId the Workforce site identifier
     * @return the active site
     * @throws BadRequestException when the site does not exist, is inactive, or Workforce cannot be reached
     */
    public WorkforceSiteRef requireActiveSite(Long siteId) {
        if (siteId == null) {
            throw new BadRequestException("A site is required.");
        }
        WorkforceSiteRef site = fetch("site", siteId, () -> sites.findById(siteId));
        if (site == null || site.getId() == null) {
            throw new BadRequestException("The selected site does not exist in Workforce.");
        }
        if (!Boolean.TRUE.equals(site.getActive())) {
            throw new BadRequestException("The selected site is inactive in Workforce.");
        }
        return site;
    }

    /**
     * @param machineId the Workforce machine identifier
     * @param siteId    the site the machine must belong to
     * @return the active machine
     * @throws BadRequestException when the machine is unknown, inactive, of another site, or Workforce is unreachable
     */
    public WorkforceMachineRef requireActiveMachine(Long machineId, Long siteId) {
        if (machineId == null) {
            throw new BadRequestException("A machine is required.");
        }
        WorkforceMachineRef machine = fetch("machine", machineId, () -> machines.findById(machineId));
        if (machine == null || machine.getId() == null) {
            throw new BadRequestException("The machine " + machineId + " does not exist in Workforce.");
        }
        String label = machine.getCode() == null ? String.valueOf(machineId) : machine.getCode();
        if (!Boolean.TRUE.equals(machine.getActive())) {
            throw new BadRequestException("The machine " + label + " is inactive in Workforce.");
        }
        if (machine.getSite() == null || !Objects.equals(machine.getSite().getId(), siteId)) {
            throw new BadRequestException("The machine " + label + " belongs to another site.");
        }
        return machine;
    }

    /**
     * @param skillId the Workforce skill identifier
     * @return the active skill
     * @throws BadRequestException when the skill is unknown, inactive, or Workforce is unreachable
     */
    public WorkforceSkillRef requireActiveSkill(Long skillId) {
        if (skillId == null) {
            throw new BadRequestException("A skill is required.");
        }
        WorkforceSkillRef skill = fetch("skill", skillId, () -> skills.findById(skillId));
        if (skill == null || skill.getId() == null) {
            throw new BadRequestException("The skill " + skillId + " does not exist in Workforce.");
        }
        if (!Boolean.TRUE.equals(skill.getActive())) {
            throw new BadRequestException("The skill " + skill.getName() + " is inactive in Workforce.");
        }
        return skill;
    }

    /**
     * @param shiftTemplateId the Workforce shift template identifier
     * @param siteId          the site the shift template must belong to
     * @return the active shift template
     * @throws BadRequestException when the shift is unknown, inactive, of another site, or Workforce is unreachable
     */
    public WorkforceShiftTemplateRef requireActiveShift(Long shiftTemplateId, Long siteId) {
        if (shiftTemplateId == null) {
            throw new BadRequestException("A shift is required.");
        }
        WorkforceShiftTemplateRef shift = fetch("shift", shiftTemplateId, () -> shifts.findById(shiftTemplateId));
        if (shift == null || shift.getId() == null) {
            throw new BadRequestException("The shift " + shiftTemplateId + " does not exist in Workforce.");
        }
        if (!Boolean.TRUE.equals(shift.getActive())) {
            throw new BadRequestException("The shift " + shift.getName() + " is inactive in Workforce.");
        }
        if (shift.getSite() == null || !Objects.equals(shift.getSite().getId(), siteId)) {
            throw new BadRequestException("The shift " + shift.getName() + " belongs to another site.");
        }
        return shift;
    }

    public WorkforceSiteRef requireActiveSiteCode(String code) {
        return newCodeLookup().requireActiveSiteCode(code);
    }

    public WorkforceMachineRef requireActiveMachineCode(String code, Long siteId) {
        return newCodeLookup().requireActiveMachineCode(code, siteId);
    }

    public WorkforceSkillRef requireActiveSkillCode(String code) {
        return newCodeLookup().requireActiveSkillCode(code);
    }

    public WorkforceShiftTemplateRef requireActiveShiftCode(String code, Long siteId) {
        return newCodeLookup().requireActiveShiftCode(code, siteId);
    }

    public CodeLookup newCodeLookup() {
        return new CodeLookup();
    }

    public final class CodeLookup {
        private final CachedList<WorkforceSiteRef> siteValues = new CachedList<>();
        private final CachedList<WorkforceMachineRef> machineValues = new CachedList<>();
        private final CachedList<WorkforceSkillRef> skillValues = new CachedList<>();
        private final CachedList<WorkforceShiftTemplateRef> shiftValues = new CachedList<>();

        private CodeLookup() {
        }

        public WorkforceSiteRef requireActiveSiteCode(String code) {
            WorkforceSiteRef site = byCode("site", code, values("site", siteValues, sites::findAllList))
                    .orElseThrow(() -> new BadRequestException(
                            "The site code '" + code + "' does not exist in Workforce."));
            if (site.getId() == null) {
                throw new BadRequestException("The site code '" + code + "' has no Workforce identifier.");
            }
            if (!Boolean.TRUE.equals(site.getActive())) {
                throw new BadRequestException("The site code '" + code + "' is inactive in Workforce.");
            }
            return site;
        }

        public WorkforceMachineRef requireActiveMachineCode(String code, Long siteId) {
            WorkforceMachineRef machine = byCode("machine", code,
                    values("machine", machineValues, machines::findAllList))
                    .orElseThrow(() -> new BadRequestException("The machine code '" + code
                            + "' does not exist in Workforce."));
            if (machine.getId() == null) {
                throw new BadRequestException("The machine code '" + code + "' has no Workforce identifier.");
            }
            if (!Boolean.TRUE.equals(machine.getActive())) {
                throw new BadRequestException("The machine code '" + code + "' is inactive in Workforce.");
            }
            if (machine.getSite() == null || !Objects.equals(machine.getSite().getId(), siteId)) {
                throw new BadRequestException("The machine code '" + code + "' belongs to another site.");
            }
            return machine;
        }

        public WorkforceSkillRef requireActiveSkillCode(String code) {
            WorkforceSkillRef skill = byCode("skill", code, values("skill", skillValues, skills::findAllList))
                    .orElseThrow(() -> new BadRequestException("The skill code '" + code
                            + "' does not exist in Workforce."));
            if (skill.getId() == null) {
                throw new BadRequestException("The skill code '" + code + "' has no Workforce identifier.");
            }
            if (!Boolean.TRUE.equals(skill.getActive())) {
                throw new BadRequestException("The skill code '" + code + "' is inactive in Workforce.");
            }
            return skill;
        }

        public WorkforceShiftTemplateRef requireActiveShiftCode(String code, Long siteId) {
            WorkforceShiftTemplateRef shift = byCode("shift", code,
                    values("shift", shiftValues, shifts::findAllList))
                    .orElseThrow(() -> new BadRequestException("The shift code '" + code
                            + "' does not exist in Workforce."));
            if (shift.getId() == null) {
                throw new BadRequestException("The shift code '" + code + "' has no Workforce identifier.");
            }
            if (!Boolean.TRUE.equals(shift.getActive())) {
                throw new BadRequestException("The shift code '" + code + "' is inactive in Workforce.");
            }
            if (shift.getSite() == null || !Objects.equals(shift.getSite().getId(), siteId)) {
                throw new BadRequestException("The shift code '" + code + "' belongs to another site.");
            }
            return shift;
        }
    }

    private <T> List<T> values(String what, CachedList<T> cache,
                               Supplier<ResponseEntity<List<T>>> call) {
        if (!cache.loaded) {
            cache.loaded = true;
            try {
                ResponseEntity<List<T>> response = call.get();
                if (response == null || !response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                    throw new BadRequestException("The " + what + " codes cannot be loaded from Workforce.");
                }
                cache.values = response.getBody();
            } catch (RuntimeException exception) {
                if (exception instanceof BadRequestException) {
                    cache.failure = exception;
                } else {
                    log.error("Workforce {} code list lookup failed", what, exception);
                    cache.failure = new BadRequestException("The " + what
                            + " cannot be validated: the Workforce service is unavailable. Try again later.");
                }
            }
        }
        if (cache.failure != null) {
            throw cache.failure;
        }
        return cache.values;
    }

    private <T> java.util.Optional<T> byCode(String what, String code, List<T> values) {
        if (code == null || code.isBlank()) {
            throw new BadRequestException("A " + what + " code is required.");
        }
        String normalized = code.trim().toLowerCase(Locale.ROOT);
        List<T> matches = values.stream()
                .filter(value -> Objects.equals(codeOf(value), normalized))
                .toList();
        if (matches.size() > 1) {
            throw new BadRequestException("The " + what + " code '" + code + "' is ambiguous in Workforce.");
        }
        return matches.stream().findFirst();
    }

    private String codeOf(Object value) {
        if (value instanceof WorkforceSiteRef site) {
            return site.getCode() == null ? null : site.getCode().trim().toLowerCase(Locale.ROOT);
        }
        if (value instanceof WorkforceMachineRef machine) {
            return machine.getCode() == null ? null : machine.getCode().trim().toLowerCase(Locale.ROOT);
        }
        if (value instanceof WorkforceSkillRef skill) {
            return skill.getCode() == null ? null : skill.getCode().trim().toLowerCase(Locale.ROOT);
        }
        if (value instanceof WorkforceShiftTemplateRef shift) {
            return shift.getCode() == null ? null : shift.getCode().trim().toLowerCase(Locale.ROOT);
        }
        return null;
    }

    private <T> T fetch(String what, Long id, Supplier<ResponseEntity<T>> call) {
        try {
            ResponseEntity<T> response = call.get();
            return response == null ? null : response.getBody();
        } catch (FeignException.NotFound exception) {
            return null;
        } catch (RuntimeException exception) {
            log.error("Workforce {} lookup failed for id {}", what, id, exception);
            throw new BadRequestException("The " + what
                    + " cannot be validated: the Workforce service is unavailable. Try again later.");
        }
    }

    private static final class CachedList<T> {
        private boolean loaded;
        private List<T> values;
        private RuntimeException failure;
    }
}
