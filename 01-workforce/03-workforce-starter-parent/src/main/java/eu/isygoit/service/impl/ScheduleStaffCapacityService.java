package eu.isygoit.service.impl;

import eu.isygoit.dto.data.ScheduleSkillCapacityWeekDto;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.CoverageSkillNeed;
import eu.isygoit.model.Employee;
import eu.isygoit.model.EmployeeContract;
import eu.isygoit.model.EmployeeSkillAssignment;
import eu.isygoit.model.MachineShiftRequirement;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleAssignment;
import eu.isygoit.model.Skill;
import eu.isygoit.repository.EmployeeContractRepository;
import eu.isygoit.repository.MachineShiftRequirementRepository;
import eu.isygoit.repository.ScheduleAssignmentRepository;
import eu.isygoit.repository.ScheduleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Staff load vs capacity by skill and week (G2-S1), computed after resolution and read-only.
 *
 * <p>Rules (product decisions):
 * <ul>
 *   <li>Load: the paid hours of each machine assignment are attributed to the skills required by the active machine
 *       shift requirement of that machine and shift that covers the work date; several skills share the hours
 *       equally. Assignments without a machine or without a required skill are not attributed.</li>
 *   <li>Capacity: for each week, the weekly contract hours of the employees of the schedule's site whose contract
 *       covers the week and who hold the skill (valid that week) at the highest level any requirement asks for.
 *       Weekly hours = maximum hours, else minimum hours, else 35 x FTE.</li>
 *   <li>Only skills that carry a load appear. The most loaded skill of each week is flagged.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class ScheduleStaffCapacityService {

    private eu.isygoit.config.WorkforcePlanningProperties planning = new eu.isygoit.config.WorkforcePlanningProperties();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setPlanningProperties(eu.isygoit.config.WorkforcePlanningProperties planning) {
        this.planning = planning;
    }


    private record MachineShiftKey(Long machineId, Long shiftId) {
    }

    private record WeekSkillKey(LocalDate weekStart, Long skillId) {
    }

    private final ScheduleRepository schedules;
    private final ScheduleAssignmentRepository assignments;
    private final EmployeeContractRepository contracts;
    private final MachineShiftRequirementRepository requirements;

    public ScheduleStaffCapacityService(ScheduleRepository schedules, ScheduleAssignmentRepository assignments,
                                        EmployeeContractRepository contracts,
                                        MachineShiftRequirementRepository requirements) {
        this.schedules = schedules;
        this.assignments = assignments;
        this.contracts = contracts;
        this.requirements = requirements;
    }

    public List<ScheduleSkillCapacityWeekDto> skillCapacityWeeks(String tenant, Long scheduleId) {
        Schedule schedule = schedules.findByTenantIgnoreCaseAndId(tenant, scheduleId)
                .orElseThrow(() -> new ObjectNotFoundException("Schedule not found."));
        Map<MachineShiftKey, List<MachineShiftRequirement>> requirementIndex = requirementIndex(tenant);
        Map<Long, Skill> skills = new HashMap<>();
        Map<Long, Integer> requiredLevel = new HashMap<>();
        Map<WeekSkillKey, Double> load = load(tenant, scheduleId, requirementIndex, skills, requiredLevel);
        if (load.isEmpty()) {
            return List.of();
        }
        Map<WeekSkillKey, Double> capacity = capacity(tenant, schedule, load.keySet(), requiredLevel);
        Map<LocalDate, Double> peakByWeek = new HashMap<>();
        List<ScheduleSkillCapacityWeekDto> rows = new ArrayList<>();
        load.forEach((key, hours) -> {
            double available = capacity.getOrDefault(key, 0.0);
            double utilization = available <= 0 ? (hours > 0 ? 100.0 : 0.0) : hours * 100.0 / available;
            peakByWeek.merge(key.weekStart(), utilization, Math::max);
            Skill skill = skills.get(key.skillId());
            rows.add(new ScheduleSkillCapacityWeekDto(key.skillId(), skill == null ? null : skill.getCode(),
                    skill == null ? null : skill.getName(), key.weekStart(), round(hours), round(available),
                    round(utilization), false));
        });
        return rows.stream()
                .map(row -> new ScheduleSkillCapacityWeekDto(row.skillId(), row.skillCode(), row.skillName(),
                        row.weekStart(), row.loadHours(), row.capacityHours(), row.utilizationPercent(),
                        row.utilizationPercent() > 0
                                && Double.compare(row.utilizationPercent(), round(peakByWeek.get(row.weekStart()))) == 0))
                .sorted(Comparator.comparing(ScheduleSkillCapacityWeekDto::weekStart)
                        .thenComparing(ScheduleSkillCapacityWeekDto::utilizationPercent, Comparator.reverseOrder())
                        .thenComparing(ScheduleSkillCapacityWeekDto::skillName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
    }

    private Map<MachineShiftKey, List<MachineShiftRequirement>> requirementIndex(String tenant) {
        Map<MachineShiftKey, List<MachineShiftRequirement>> index = new HashMap<>();
        for (MachineShiftRequirement requirement : requirements.findByTenantIgnoreCase(tenant)) {
            if (Boolean.TRUE.equals(requirement.getActive()) && requirement.getMachine() != null
                    && requirement.getShiftTemplate() != null && requirement.getSkillNeeds() != null
                    && !requirement.getSkillNeeds().isEmpty()) {
                index.computeIfAbsent(new MachineShiftKey(requirement.getMachine().getId(),
                        requirement.getShiftTemplate().getId()), ignored -> new ArrayList<>()).add(requirement);
            }
        }
        return index;
    }

    private Map<WeekSkillKey, Double> load(String tenant, Long scheduleId,
                                           Map<MachineShiftKey, List<MachineShiftRequirement>> requirementIndex,
                                           Map<Long, Skill> skills, Map<Long, Integer> requiredLevel) {
        Map<WeekSkillKey, Double> load = new HashMap<>();
        for (ScheduleAssignment assignment : assignments.findByTenantIgnoreCaseAndScheduleId(tenant, scheduleId)) {
            if (assignment.getMachine() == null || assignment.getShiftTemplate() == null
                    || assignment.getWorkDate() == null) {
                continue;
            }
            List<MachineShiftRequirement> candidates = requirementIndex.get(new MachineShiftKey(
                    assignment.getMachine().getId(), assignment.getShiftTemplate().getId()));
            if (candidates == null) {
                continue;
            }
            Set<Long> skillIds = new TreeSet<>();
            for (MachineShiftRequirement requirement : candidates) {
                if (!covers(requirement, assignment.getWorkDate())) {
                    continue;
                }
                for (CoverageSkillNeed need : requirement.getSkillNeeds()) {
                    if (need.getSkill() != null && need.getSkill().getId() != null) {
                        skillIds.add(need.getSkill().getId());
                        skills.putIfAbsent(need.getSkill().getId(), need.getSkill());
                        requiredLevel.merge(need.getSkill().getId(),
                                Objects.requireNonNullElse(need.getMinimumLevel(), 0), Math::max);
                    }
                }
            }
            if (skillIds.isEmpty()) {
                continue;
            }
            double share = ScheduleProductionAnalyticsService.paidMinutes(assignment) / 60.0 / skillIds.size();
            LocalDate week = weekStart(assignment.getWorkDate());
            skillIds.forEach(skillId -> load.merge(new WeekSkillKey(week, skillId), share, Double::sum));
        }
        return load;
    }

    private Map<WeekSkillKey, Double> capacity(String tenant, Schedule schedule, Set<WeekSkillKey> wanted,
                                               Map<Long, Integer> requiredLevel) {
        Map<WeekSkillKey, Double> capacity = new HashMap<>();
        Set<LocalDate> weeks = new TreeSet<>();
        wanted.forEach(key -> weeks.add(key.weekStart()));
        for (EmployeeContract contract : contracts.findByTenantIgnoreCase(tenant)) {
            Employee employee = contract.getEmployee();
            if (employee == null || employee.getSite() == null || schedule.getSite() == null
                    || !Objects.equals(employee.getSite().getId(), schedule.getSite().getId())
                    || employee.getSkills() == null) {
                continue;
            }
            double hours = weeklyHours(contract);
            for (LocalDate week : weeks) {
                if (!contractCoversWeek(contract, week)) {
                    continue;
                }
                for (EmployeeSkillAssignment held : employee.getSkills()) {
                    if (held.getSkill() == null || !holdsAt(held, week,
                            requiredLevel.getOrDefault(held.getSkill().getId(), 0))) {
                        continue;
                    }
                    WeekSkillKey key = new WeekSkillKey(week, held.getSkill().getId());
                    if (wanted.contains(key)) {
                        capacity.merge(key, hours, Double::sum);
                    }
                }
            }
        }
        return capacity;
    }

    private static boolean covers(MachineShiftRequirement requirement, LocalDate date) {
        return (requirement.getStartDate() == null || !date.isBefore(requirement.getStartDate()))
                && (requirement.getEndDate() == null || !date.isAfter(requirement.getEndDate()));
    }

    private static boolean contractCoversWeek(EmployeeContract contract, LocalDate weekStart) {
        return (contract.getStartDate() == null || !contract.getStartDate().isAfter(weekStart.plusDays(6)))
                && (contract.getEndDate() == null || !contract.getEndDate().isBefore(weekStart));
    }

    private static boolean holdsAt(EmployeeSkillAssignment held, LocalDate weekStart, int minimumLevel) {
        return (held.getValidFrom() == null || !held.getValidFrom().isAfter(weekStart.plusDays(6)))
                && (held.getValidTo() == null || !held.getValidTo().isBefore(weekStart))
                && Objects.requireNonNullElse(held.getLevel(), 0) >= minimumLevel;
    }

    private double weeklyHours(EmployeeContract contract) {
        BigDecimal hours = contract.getMaximumHoursPerWeek() != null ? contract.getMaximumHoursPerWeek()
                : contract.getMinimumHoursPerWeek();
        if (hours != null) {
            return hours.doubleValue();
        }
        return planning.getFullTimeWeeklyHours() * (contract.getFte() == null ? 1.0 : contract.getFte().doubleValue());
    }

    private static LocalDate weekStart(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
