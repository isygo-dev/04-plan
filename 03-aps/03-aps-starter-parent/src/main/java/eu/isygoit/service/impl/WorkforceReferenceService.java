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
}
