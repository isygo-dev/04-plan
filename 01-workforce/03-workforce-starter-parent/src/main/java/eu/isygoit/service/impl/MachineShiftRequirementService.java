package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CrudTenantService;
import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.CoverageSkillNeed;
import eu.isygoit.model.Machine;
import eu.isygoit.model.MachineQualificationNeed;
import eu.isygoit.model.MachineShiftRequirement;
import eu.isygoit.model.Qualification;
import eu.isygoit.model.ShiftTemplate;
import eu.isygoit.model.Skill;
import eu.isygoit.repository.MachineRepository;
import eu.isygoit.repository.MachineShiftRequirementRepository;
import eu.isygoit.repository.QualificationRepository;
import eu.isygoit.repository.ShiftTemplateRepository;
import eu.isygoit.repository.SkillRepository;
import eu.isygoit.service.IMachineShiftRequirementService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@Transactional
@InjectRepository(value = MachineShiftRequirementRepository.class)
public class MachineShiftRequirementService
        extends CrudTenantService<Long, MachineShiftRequirement, MachineShiftRequirementRepository>
        implements IMachineShiftRequirementService {

    private final MachineShiftRequirementRepository requirements;
    private final MachineRepository machines;
    private final ShiftTemplateRepository shifts;
    private final SkillRepository skills;
    private final QualificationRepository qualifications;

    public MachineShiftRequirementService(MachineShiftRequirementRepository requirements,
                                          MachineRepository machines, ShiftTemplateRepository shifts,
                                          SkillRepository skills, QualificationRepository qualifications) {
        this.requirements = requirements;
        this.machines = machines;
        this.shifts = shifts;
        this.skills = skills;
        this.qualifications = qualifications;
    }

    @Override
    public MachineShiftRequirement create(String tenant, MachineShiftRequirement requirement) {
        if (requirement != null) {
            requirement.setId(null);
        }
        validate(tenant, requirement);
        return super.create(tenant, requirement);
    }

    @Override
    public MachineShiftRequirement update(String tenant, MachineShiftRequirement requirement) {
        if (requirement == null || requirement.getId() == null) {
            throw new BadRequestException("A machine shift requirement id is required.");
        }
        requirements.findByTenantIgnoreCaseAndId(tenant, requirement.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Machine shift requirement not found."));
        validate(tenant, requirement);
        return super.update(tenant, requirement);
    }

    private void validate(String tenant, MachineShiftRequirement requirement) {
        if (requirement == null || requirement.getMachine() == null || requirement.getMachine().getId() == null
                || requirement.getShiftTemplate() == null || requirement.getShiftTemplate().getId() == null) {
            throw new BadRequestException("Machine and shift template are required.");
        }
        if (requirement.getOperatorCount() == null || requirement.getOperatorCount() < 1) {
            throw new BadRequestException("The operator count must be at least one.");
        }
        if ((requirement.getStartDate() == null) != (requirement.getEndDate() == null)
                || (requirement.getStartDate() == null && requirement.getDayType() == null)
                || (requirement.getStartDate() != null
                && requirement.getEndDate().isBefore(requirement.getStartDate()))) {
            throw new BadRequestException("Choose a day type and/or a complete, ordered date period.");
        }
        if (requirement.getDayType() != null && requirement.getStartDate() != null
                && !containsDayType(requirement.getDayType(), requirement.getStartDate(), requirement.getEndDate())) {
            throw new BadRequestException("The selected date period contains no day matching its day type.");
        }

        Machine machine = machines.findByTenantIgnoreCaseAndId(tenant, requirement.getMachine().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected machine is unavailable for this tenant."));
        ShiftTemplate shift = shifts.findByTenantIgnoreCaseAndId(tenant, requirement.getShiftTemplate().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected shift template is unavailable for this tenant."));
        if (machine.getSite() == null || shift.getSite() == null
                || !Objects.equals(machine.getSite().getId(), shift.getSite().getId())) {
            throw new BadRequestException("Machine and shift template must belong to the same site.");
        }
        requirement.setMachine(machine);
        requirement.setShiftTemplate(shift);
        normalizeSkillNeeds(tenant, requirement);
        normalizeQualificationNeeds(tenant, requirement);
    }

    private void normalizeSkillNeeds(String tenant, MachineShiftRequirement requirement) {
        List<CoverageSkillNeed> normalized = new ArrayList<>();
        Set<Long> selectedIds = new HashSet<>();
        if (requirement.getSkillNeeds() != null) {
            for (CoverageSkillNeed need : requirement.getSkillNeeds()) {
                if (need == null || need.getSkill() == null || need.getSkill().getId() == null
                        || need.getMinimumLevel() == null || need.getMinimumLevel() < 1
                        || need.getMinimumLevel() > 5 || !selectedIds.add(need.getSkill().getId())) {
                    throw new BadRequestException("Each required skill must be unique and have a level from 1 to 5.");
                }
                Skill skill = skills.findByTenantIgnoreCaseAndId(tenant, need.getSkill().getId())
                        .filter(value -> Boolean.TRUE.equals(value.getActive()))
                        .orElseThrow(() -> new BadRequestException(
                                "A required skill is unavailable for this tenant."));
                normalized.add(new CoverageSkillNeed(skill, need.getMinimumLevel()));
            }
        }
        requirement.setSkillNeeds(normalized);
    }

    private void normalizeQualificationNeeds(String tenant, MachineShiftRequirement requirement) {
        List<MachineQualificationNeed> normalized = new ArrayList<>();
        Set<Long> selectedIds = new HashSet<>();
        if (requirement.getQualificationNeeds() != null) {
            for (MachineQualificationNeed need : requirement.getQualificationNeeds()) {
                if (need == null || need.getQualification() == null || need.getQualification().getId() == null
                        || !selectedIds.add(need.getQualification().getId())) {
                    throw new BadRequestException("Each required qualification must be unique and have an id.");
                }
                Qualification qualification = qualifications
                        .findByTenantIgnoreCaseAndId(tenant, need.getQualification().getId())
                        .filter(value -> Boolean.TRUE.equals(value.getActive()))
                        .orElseThrow(() -> new BadRequestException(
                                "A required qualification is unavailable for this tenant."));
                normalized.add(new MachineQualificationNeed(qualification));
            }
        }
        requirement.setQualificationNeeds(normalized);
    }

    private boolean containsDayType(CoverageDayType type, LocalDate start, LocalDate end) {
        for (int offset = 0; offset < 7; offset++) {
            LocalDate date;
            try {
                date = start.plusDays(offset);
            } catch (DateTimeException exception) {
                break;
            }
            if (date.isAfter(end)) {
                break;
            }
            if (matchesDayType(type, date.getDayOfWeek())) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesDayType(CoverageDayType type, DayOfWeek day) {
        return type == CoverageDayType.EVERY_DAY
                || (type == CoverageDayType.WEEKDAY && day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY)
                || (type == CoverageDayType.WEEKEND && (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY));
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<MachineShiftRequirement> createBatch(String tenant, java.util.List<MachineShiftRequirement> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<MachineShiftRequirement> updateBatch(String tenant, java.util.List<MachineShiftRequirement> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public void deleteBatch(String tenant, java.util.List<MachineShiftRequirement> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }
}
