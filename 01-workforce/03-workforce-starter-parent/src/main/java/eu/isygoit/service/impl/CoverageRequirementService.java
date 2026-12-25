package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CrudTenantService;
import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.*;
import eu.isygoit.repository.*;
import eu.isygoit.service.ICoverageRequirementService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.*;

@Service
@Transactional
@InjectRepository(value = CoverageRequirementRepository.class)
public class CoverageRequirementService
        extends CrudTenantService<Long, CoverageRequirement, CoverageRequirementRepository>
        implements ICoverageRequirementService {
    private final CoverageRequirementRepository requirements;
    private final SiteRepository sites;
    private final PositionRepository positions;
    private final ShiftTemplateRepository shifts;
    private final SkillRepository skills;
    private final EmployeeRepository employees;

    public CoverageRequirementService(CoverageRequirementRepository requirements, SiteRepository sites,
                                      PositionRepository positions, ShiftTemplateRepository shifts,
                                      SkillRepository skills, EmployeeRepository employees) {
        this.requirements = requirements;
        this.sites = sites;
        this.positions = positions;
        this.shifts = shifts;
        this.skills = skills;
        this.employees = employees;
    }

    @Override
    public CoverageRequirement create(String tenant, CoverageRequirement requirement) {
        if (requirement != null) {
            requirement.setId(null);
        }
        validate(tenant, requirement);
        return super.create(tenant, requirement);
    }

    @Override
    public CoverageRequirement update(String tenant, CoverageRequirement requirement) {
        if (requirement == null || requirement.getId() == null) {
            throw new BadRequestException("A coverage requirement id is required.");
        }
        requirements.findByTenantIgnoreCaseAndId(tenant, requirement.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Coverage requirement not found."));
        validate(tenant, requirement);
        return super.update(tenant, requirement);
    }

    @Override
    public CoverageAssessment assess(String tenant, CoverageRequirement requirement, LocalDate planningDate) {
        validate(tenant, requirement);
        LocalDate date = planningDate != null ? planningDate : assessmentDate(requirement);
        long count = employees.findByTenantIgnoreCase(tenant).stream()
                .filter(employee -> employee.isEligibleForPlanning(date))
                .filter(employee -> employee.getSite() != null
                        && Objects.equals(employee.getSite().getId(), requirement.getSite().getId()))
                .filter(employee -> employeeMeetsSkills(employee, requirement, date))
                .count();
        return new CoverageAssessment((int) Math.min(count, Integer.MAX_VALUE), count < requirement.getMinimum());
    }

    private LocalDate assessmentDate(CoverageRequirement requirement) {
        LocalDate date = requirement.getStartDate() == null ? LocalDate.now() : requirement.getStartDate();
        if (requirement.getDayType() == null || requirement.getDayType() == CoverageDayType.EVERY_DAY) {
            return date;
        }
        for (int offset = 0; offset < 7; offset++) {
            LocalDate candidate;
            try {
                candidate = date.plusDays(offset);
            } catch (DateTimeException ex) {
                break;
            }
            if (requirement.getEndDate() != null && candidate.isAfter(requirement.getEndDate())) {
                break;
            }
            if (matchesDayType(requirement.getDayType(), candidate.getDayOfWeek())) {
                return candidate;
            }
        }
        return date;
    }

    private boolean employeeMeetsSkills(Employee employee, CoverageRequirement requirement, LocalDate date) {
        if (requirement.getPosition().getRequiredSkills() != null) {
            for (Skill skill : requirement.getPosition().getRequiredSkills()) {
                if (!hasSkill(employee, skill.getId(), 1, date)) {
                    return false;
                }
            }
        }
        if (requirement.getSkillNeeds() != null) {
            for (CoverageSkillNeed need : requirement.getSkillNeeds()) {
                if (!hasSkill(employee, need.getSkill().getId(), need.getMinimumLevel(), date)) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean hasSkill(Employee employee, Long skillId, int minimumLevel, LocalDate date) {
        return employee.getSkills() != null && employee.getSkills().stream().anyMatch(assignment ->
                assignment.getSkill() != null && Objects.equals(assignment.getSkill().getId(), skillId)
                        && assignment.getLevel() != null && assignment.getLevel() >= minimumLevel
                        && assignment.getValidFrom() != null && !date.isBefore(assignment.getValidFrom())
                        && (assignment.getValidTo() == null || !date.isAfter(assignment.getValidTo())));
    }

    @Override
    public List<CoverageRequirement> deriveWeek(String tenant, eu.isygoit.dto.data.CoverageWeekDeriveDto request) {
        if (request == null || request.getSourceWeekStart() == null || request.getTargetStart() == null
                || request.getTargetEnd() == null || request.getTargetEnd().isBefore(request.getTargetStart())) {
            throw new BadRequestException("Source week and a valid target date range are required.");
        }
        if (java.time.temporal.ChronoUnit.DAYS.between(request.getTargetStart(), request.getTargetEnd()) > 730) {
            throw new BadRequestException("The target period cannot exceed two years.");
        }
        LocalDate sourceStart = request.getSourceWeekStart();
        LocalDate sourceEnd;
        try {
            sourceEnd = sourceStart.plusDays(6);
        } catch (DateTimeException ex) {
            throw new BadRequestException("The source week is outside the supported date range.");
        }
        List<CoverageRequirement> source = requirements.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .filter(value -> value.getStartDate() == null
                        || (!value.getStartDate().isAfter(sourceEnd)
                        && (value.getEndDate() == null || !value.getEndDate().isBefore(sourceStart))))
                .toList();
        if (source.isEmpty()) {
            throw new BadRequestException("No active requirements overlap the selected source week.");
        }

        List<CoverageRequirement> created = new ArrayList<>();
        LocalDate targetDate = request.getTargetStart();
        while (true) {
            DayOfWeek sourceDay = sourceStart.plusDays(
                    (targetDate.getDayOfWeek().getValue() - sourceStart.getDayOfWeek().getValue() + 7) % 7)
                    .getDayOfWeek();
            for (CoverageRequirement pattern : source) {
                if (!matchesDayType(pattern.getDayType(), sourceDay)) {
                    continue;
                }
                CoverageRequirement copy = copyForDate(pattern, targetDate);
                validate(tenant, copy);
                created.add(super.create(tenant, copy));
            }
            if (targetDate.equals(request.getTargetEnd())) {
                break;
            }
            targetDate = targetDate.plusDays(1);
        }
        return created;
    }

    private boolean matchesDayType(CoverageDayType type, DayOfWeek day) {
        return type == null || type == CoverageDayType.EVERY_DAY
                || (type == CoverageDayType.WEEKDAY && day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY)
                || (type == CoverageDayType.WEEKEND && (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY));
    }

    private CoverageRequirement copyForDate(CoverageRequirement source, LocalDate date) {
        CoverageRequirement copy = CoverageRequirement.builder()
                .site(source.getSite()).position(source.getPosition()).shiftTemplate(source.getShiftTemplate())
                .startDate(date).endDate(date).minimum(source.getMinimum()).target(source.getTarget())
                .maximum(source.getMaximum()).active(true)
                .skillNeeds(source.getSkillNeeds() == null ? new ArrayList<>() : new ArrayList<>(source.getSkillNeeds()))
                .build();
        return copy;
    }

    private void validate(String tenant, CoverageRequirement requirement) {
        if (requirement == null || requirement.getSite() == null || requirement.getSite().getId() == null
                || requirement.getPosition() == null || requirement.getPosition().getId() == null
                || requirement.getShiftTemplate() == null || requirement.getShiftTemplate().getId() == null) {
            throw new BadRequestException("Site, position and shift template are required.");
        }
        try {
            CoverageCountPolicy.validate(requirement.getMinimum(), requirement.getTarget(), requirement.getMaximum());
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(ex.getMessage());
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

        Site site = sites.findByTenantIgnoreCaseAndId(tenant, requirement.getSite().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected site is unavailable for this tenant."));
        Position position = positions.findByTenantIgnoreCaseAndId(tenant, requirement.getPosition().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected position is unavailable for this tenant."));
        ShiftTemplate shift = shifts.findByTenantIgnoreCaseAndId(tenant, requirement.getShiftTemplate().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected shift template is unavailable for this tenant."));
        if (!Objects.equals(position.getSite().getId(), site.getId())
                || !Objects.equals(shift.getSite().getId(), site.getId())) {
            throw new BadRequestException("Position and shift template must belong to the selected site.");
        }
        requirement.setSite(site);
        requirement.setPosition(position);
        requirement.setShiftTemplate(shift);

        List<CoverageSkillNeed> normalizedNeeds = new ArrayList<>();
        Set<Long> selectedSkillIds = new HashSet<>();
        if (requirement.getSkillNeeds() != null) {
            for (CoverageSkillNeed need : requirement.getSkillNeeds()) {
                if (need == null || need.getSkill() == null || need.getSkill().getId() == null
                        || need.getMinimumLevel() == null || need.getMinimumLevel() < 1 || need.getMinimumLevel() > 5
                        || !selectedSkillIds.add(need.getSkill().getId())) {
                    throw new BadRequestException("Each required skill must be unique and have a level from 1 to 5.");
                }
                Skill skill = skills.findByTenantIgnoreCaseAndId(tenant, need.getSkill().getId())
                        .filter(value -> Boolean.TRUE.equals(value.getActive()))
                        .orElseThrow(() -> new BadRequestException("A required skill is unavailable for this tenant."));
                normalizedNeeds.add(new CoverageSkillNeed(skill, need.getMinimumLevel()));
            }
        }
        requirement.setSkillNeeds(normalizedNeeds);
    }

    private boolean containsDayType(CoverageDayType type, LocalDate start, LocalDate end) {
        for (int offset = 0; offset < 7; offset++) {
            LocalDate date;
            try {
                date = start.plusDays(offset);
            } catch (DateTimeException ex) {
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

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<CoverageRequirement> createBatch(String tenant, java.util.List<CoverageRequirement> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<CoverageRequirement> updateBatch(String tenant, java.util.List<CoverageRequirement> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public void deleteBatch(String tenant, java.util.List<CoverageRequirement> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }
}
