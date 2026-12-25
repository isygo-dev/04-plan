package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectCodeGenKms;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.IEnumEmployeeStatus;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.Employee;
import eu.isygoit.model.EmployeeProfileChange;
import eu.isygoit.model.EmployeeQualificationAssignment;
import eu.isygoit.model.EmployeeSkillAssignment;
import eu.isygoit.model.EmployeeTeamMembership;
import eu.isygoit.model.Machine;
import eu.isygoit.model.Qualification;
import eu.isygoit.model.Site;
import eu.isygoit.model.Skill;
import eu.isygoit.model.Team;
import eu.isygoit.model.TeamMembership;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.remote.kms.KmsIncrementalKeyFeignService;
import eu.isygoit.repository.EmployeeRepository;
import eu.isygoit.repository.MachineRepository;
import eu.isygoit.repository.QualificationRepository;
import eu.isygoit.repository.SiteRepository;
import eu.isygoit.repository.SkillRepository;
import eu.isygoit.repository.TeamRepository;
import eu.isygoit.service.IEmployeeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
/**
 * CRUD service implementation for {@link Employee}.
 * <p>
 * Mirrors {@link InstitutionService} for consistency across the workforce domain.
 */
@Slf4j
@Service
@Transactional
@InjectCodeGen(value = NextCodeService.class)
@InjectCodeGenKms(value = KmsIncrementalKeyFeignService.class)
@InjectRepository(value = EmployeeRepository.class)
public class EmployeeService
        extends CodeAssignableTenantService<Long, Employee, EmployeeRepository>
        implements IEmployeeService {

    private final EmployeeRepository employeeRepository;
    private final SiteRepository siteRepository;
    private final SkillRepository skillRepository;
    private final QualificationRepository qualificationRepository;
    private final TeamRepository teamRepository;
    private final MachineRepository machineRepository;

    public EmployeeService(EmployeeRepository employeeRepository,
                           SiteRepository siteRepository,
                           SkillRepository skillRepository,
                           QualificationRepository qualificationRepository,
                           TeamRepository teamRepository,
                           MachineRepository machineRepository) {
        this.employeeRepository = employeeRepository;
        this.siteRepository = siteRepository;
        this.skillRepository = skillRepository;
        this.qualificationRepository = qualificationRepository;
        this.teamRepository = teamRepository;
        this.machineRepository = machineRepository;
    }

    @Override
    @Transactional
    public Employee create(String tenant, Employee employee) {
        if (employee != null) {
            employee.setId(null);
        }
        validateEmployeeDates(employee);
        prepareAssignments(tenant, employee, null);
        employee.setProfileHistory(new ArrayList<>(List.of(historyEntry("profile_created"))));
        List<EmployeeTeamMembership> requestedTeamMemberships = copyTeamMemberships(employee.getTeamMemberships());
        Employee saved = super.create(tenant, employee);
        syncTeamMemberships(tenant, saved, requestedTeamMemberships);
        saved.setTeamMemberships(requestedTeamMemberships);
        return saved;
    }

    @Override
    @Transactional
    public Employee update(String tenant, Employee employee) {
        if (employee == null || employee.getId() == null) {
            throw new BadRequestException("An employee id is required for update.");
        }
        Employee existing = employeeRepository.findByTenantIgnoreCaseAndId(tenant, employee.getId())
                .orElseThrow(() -> new BadRequestException("The selected employee is unavailable for this tenant."));
        existing.setTeamMemberships(findTeamMemberships(tenant, employee.getId()));
        validateEmployeeDates(employee);
        prepareAssignments(tenant, employee, existing);

        List<String> changedFields = changedFields(existing, employee);
        List<EmployeeProfileChange> history = existing.getProfileHistory() == null
                ? new ArrayList<>()
                : new ArrayList<>(existing.getProfileHistory());
        if (!changedFields.isEmpty()) {
            history.add(historyEntry(String.join(",", changedFields)));
        }
        employee.setProfileHistory(history);
        List<EmployeeTeamMembership> requestedTeamMemberships = copyTeamMemberships(employee.getTeamMemberships());
        Employee saved = super.update(tenant, employee);
        syncTeamMemberships(tenant, saved, requestedTeamMemberships);
        saved.setTeamMemberships(requestedTeamMemberships);
        return saved;
    }

    private void validateEmployeeDates(Employee employee) {
        if (employee == null) {
            throw new BadRequestException("An employee profile is required.");
        }
        if (employee.getEntryDate() != null && employee.getExitDate() != null
                && employee.getExitDate().isBefore(employee.getEntryDate())) {
            throw new BadRequestException("The exit date cannot be before the entry date.");
        }
    }

    private void prepareAssignments(String tenant, Employee employee, Employee existing) {
        if (employee.getSite() != null) {
            if (employee.getSite().getId() == null) {
                throw new BadRequestException("The selected site must include an id.");
            }
            Site site = siteRepository.findByTenantIgnoreCaseAndId(tenant, employee.getSite().getId())
                    .filter(value -> Boolean.TRUE.equals(value.getActive())
                            || Objects.equals(siteId(existing), value.getId()))
                    .orElseThrow(() -> new BadRequestException("The selected site is unavailable for this tenant."));
            employee.setSite(site);
        }

        Set<Long> forbiddenMachineIds = new HashSet<>();
        List<Long> validatedForbiddenMachineIds = new ArrayList<>();
        if (employee.getForbiddenMachineIds() != null) {
            for (Long machineId : employee.getForbiddenMachineIds()) {
                if (machineId == null || !forbiddenMachineIds.add(machineId) || employee.getSite() == null) {
                    throw new BadRequestException("Each forbidden machine must be unique and belong to the employee's site.");
                }
                Machine machine = machineRepository.findByTenantIgnoreCaseAndId(tenant, machineId)
                        .filter(value -> value.getSite() != null
                                && Objects.equals(value.getSite().getId(), employee.getSite().getId()))
                        .filter(value -> Boolean.TRUE.equals(value.getActive())
                                || existing != null && existing.getForbiddenMachineIds() != null
                                && existing.getForbiddenMachineIds().contains(machineId))
                        .orElseThrow(() -> new BadRequestException(
                                "A selected forbidden machine is unavailable for this tenant or site."));
                validatedForbiddenMachineIds.add(machine.getId());
            }
        }
        employee.setForbiddenMachineIds(validatedForbiddenMachineIds);

        Set<String> skillAssignments = new HashSet<>();
        List<EmployeeSkillAssignment> skills = new ArrayList<>();
        if (employee.getSkills() != null) {
            for (EmployeeSkillAssignment assignment : employee.getSkills()) {
                if (assignment == null || assignment.getSkill() == null || assignment.getSkill().getId() == null
                        || assignment.getLevel() == null || assignment.getLevel() < 1 || assignment.getLevel() > 5
                        || assignment.getValidFrom() == null
                        || (assignment.getValidTo() != null
                        && assignment.getValidTo().isBefore(assignment.getValidFrom()))) {
                    throw new BadRequestException("Each skill needs a level from 1 to 5 and a valid date range.");
                }
                String key = assignment.getSkill().getId() + ":" + assignment.getValidFrom();
                if (!skillAssignments.add(key)) {
                    throw new BadRequestException("A skill cannot have duplicate assignments with the same start date.");
                }
                Skill skill = skillRepository.findByTenantIgnoreCaseAndId(tenant, assignment.getSkill().getId())
                        .filter(value -> Boolean.TRUE.equals(value.getActive())
                                || containsSkill(existing, value.getId(), assignment.getValidFrom()))
                        .orElseThrow(() -> new BadRequestException("A selected skill is unavailable for this tenant."));
                assignment.setSkill(skill);
                skills.add(assignment);
            }
        }
        employee.setSkills(skills);

        Set<String> qualificationAssignments = new HashSet<>();
        List<EmployeeQualificationAssignment> qualifications = new ArrayList<>();
        if (employee.getQualifications() != null) {
            for (EmployeeQualificationAssignment assignment : employee.getQualifications()) {
                if (assignment == null || assignment.getQualification() == null
                        || assignment.getQualification().getId() == null || assignment.getObtainedOn() == null) {
                    throw new BadRequestException("Each qualification needs a catalog entry and obtained date.");
                }
                Qualification qualification = qualificationRepository
                        .findByTenantIgnoreCaseAndId(tenant, assignment.getQualification().getId())
                        .filter(value -> Boolean.TRUE.equals(value.getActive())
                                || containsQualification(existing, value.getId(), assignment.getObtainedOn()))
                        .orElseThrow(() -> new BadRequestException(
                                "A selected qualification is unavailable for this tenant."));
                if (qualification.getValidityDays() != null) {
                    assignment.setExpiresOn(assignment.getObtainedOn().plusDays(qualification.getValidityDays()));
                }
                if (Boolean.TRUE.equals(qualification.getRegulated()) && assignment.getExpiresOn() == null) {
                    throw new BadRequestException("A regulated qualification requires an expiry date.");
                }
                if (assignment.getExpiresOn() != null && assignment.getExpiresOn().isBefore(assignment.getObtainedOn())) {
                    throw new BadRequestException("A qualification cannot expire before it was obtained.");
                }
                if (!qualificationAssignments.add(qualification.getId() + ":" + assignment.getObtainedOn())) {
                    throw new BadRequestException(
                            "A qualification cannot have duplicate assignments with the same obtained date.");
                }
                assignment.setQualification(qualification);
                qualifications.add(assignment);
            }
        }
        employee.setQualifications(qualifications);
    }

    private List<EmployeeTeamMembership> copyTeamMemberships(List<EmployeeTeamMembership> memberships) {
        return memberships == null ? List.of() : new ArrayList<>(memberships);
    }

    private void syncTeamMemberships(String tenant, Employee employee,
                                    List<EmployeeTeamMembership> requestedMemberships) {
        List<Team> teams = teamRepository.findByTenantIgnoreCase(tenant);
        Map<Long, Team> teamsById = teams.stream().collect(Collectors.toMap(Team::getId, team -> team));
        Map<String, EmployeeTeamMembership> requestedByKey = new HashMap<>();
        for (EmployeeTeamMembership requested : requestedMemberships) {
            if (requested == null || requested.getTeam() == null || requested.getTeam().getId() == null
                    || requested.getStartDate() == null
                    || (requested.getEndDate() != null && requested.getEndDate().isBefore(requested.getStartDate()))) {
                throw new BadRequestException("Each team membership needs a team and a valid date range.");
            }
            Team team = teamsById.get(requested.getTeam().getId());
            boolean existingMembership = team != null && team.getMembers() != null
                    && team.getMembers().stream().anyMatch(member -> member.getEmployee() != null
                    && Objects.equals(member.getEmployee().getId(), employee.getId()));
            if (team == null || (!Boolean.TRUE.equals(team.getActive()) && !existingMembership)) {
                throw new BadRequestException("A selected team is unavailable for this tenant.");
            }
            String key = team.getId() + ":" + requested.getStartDate();
            if (requestedByKey.putIfAbsent(key, requested) != null) {
                throw new BadRequestException("A team cannot have duplicate memberships with the same start date.");
            }
            requested.setTeam(team);
        }

        LocalDate today = LocalDate.now();
        for (Team team : teams) {
            List<TeamMembership> members = team.getMembers() == null
                    ? new ArrayList<>()
                    : new ArrayList<>(team.getMembers());
            boolean changed = false;
            Set<String> existingKeys = new HashSet<>();
            for (java.util.Iterator<TeamMembership> iterator = members.iterator(); iterator.hasNext();) {
                TeamMembership member = iterator.next();
                if (member.getEmployee() == null || !Objects.equals(member.getEmployee().getId(), employee.getId())) {
                    continue;
                }
                String key = team.getId() + ":" + member.getStartDate();
                existingKeys.add(key);
                EmployeeTeamMembership requested = requestedByKey.get(key);
                if (requested != null && !Objects.equals(member.getEndDate(), requested.getEndDate())) {
                    member.setEndDate(requested.getEndDate());
                    changed = true;
                } else if (requested == null) {
                    if (member.getStartDate().isAfter(today)) {
                        iterator.remove();
                        changed = true;
                    } else if (member.getEndDate() == null || !member.getEndDate().isBefore(today)) {
                        member.setEndDate(today);
                        changed = true;
                    }
                }
            }
            for (EmployeeTeamMembership requested : requestedMemberships) {
                if (!Objects.equals(requested.getTeam().getId(), team.getId())) {
                    continue;
                }
                String key = team.getId() + ":" + requested.getStartDate();
                if (!existingKeys.contains(key)) {
                    members.add(TeamMembership.builder()
                            .employee(employee)
                            .startDate(requested.getStartDate())
                            .endDate(requested.getEndDate())
                            .build());
                    changed = true;
                }
            }
            if (changed) {
                team.setMembers(members);
                teamRepository.save(team);
            }
        }
    }

    public List<EmployeeTeamMembership> findTeamMemberships(String tenant, Long employeeId) {
        List<EmployeeTeamMembership> result = new ArrayList<>();
        for (Team team : teamRepository.findByTenantIgnoreCase(tenant)) {
            if (team.getMembers() == null) {
                continue;
            }
            for (TeamMembership member : team.getMembers()) {
                if (member.getEmployee() != null && Objects.equals(member.getEmployee().getId(), employeeId)) {
                    result.add(EmployeeTeamMembership.builder()
                            .team(team)
                            .startDate(member.getStartDate())
                            .endDate(member.getEndDate())
                            .build());
                }
            }
        }
        return result;
    }

    private EmployeeProfileChange historyEntry(String fields) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String actor = authentication == null || !authentication.isAuthenticated()
                ? "system"
                : authentication.getName();
        return EmployeeProfileChange.builder()
                .changedAt(LocalDateTime.now())
                .changedBy(actor)
                .changedFields(fields)
                .build();
    }

    private List<String> changedFields(Employee before, Employee after) {
        List<String> changed = new ArrayList<>();
        addChanged(changed, "identity", Objects.equals(before.getTitle(), after.getTitle())
                && Objects.equals(before.getFirstName(), after.getFirstName())
                && Objects.equals(before.getLastName(), after.getLastName()));
        addChanged(changed, "contact", Objects.equals(before.getEmail(), after.getEmail())
                && Objects.equals(before.getPhone(), after.getPhone()));
        addChanged(changed, "employment", Objects.equals(before.getStatus(), after.getStatus())
                && Objects.equals(before.getEntryDate(), after.getEntryDate())
                && Objects.equals(before.getExitDate(), after.getExitDate()));
        addChanged(changed, "site", Objects.equals(siteId(before), siteId(after)));
        addChanged(changed, "skills", sameSkillAssignments(before.getSkills(), after.getSkills()));
        addChanged(changed, "qualifications",
                sameQualificationAssignments(before.getQualifications(), after.getQualifications()));
        addChanged(changed, "teams", sameTeamMemberships(before.getTeamMemberships(), after.getTeamMemberships()));
        return changed;
    }

    private boolean sameTeamMemberships(List<EmployeeTeamMembership> left, List<EmployeeTeamMembership> right) {
        if (left == null || right == null) {
            return (left == null || left.isEmpty()) && (right == null || right.isEmpty());
        }
        if (left.size() != right.size()) {
            return false;
        }
        List<String> leftKeys = left.stream().map(this::teamMembershipKey).sorted().toList();
        List<String> rightKeys = right.stream().map(this::teamMembershipKey).sorted().toList();
        return leftKeys.equals(rightKeys);
    }

    private boolean sameSkillAssignments(List<EmployeeSkillAssignment> left, List<EmployeeSkillAssignment> right) {
        return assignmentKeys(left, value -> {
            Long id = value.getSkill() == null ? null : value.getSkill().getId();
            return id + ":" + value.getLevel() + ":" + value.getValidFrom() + ":" + value.getValidTo();
        }).equals(assignmentKeys(right, value -> {
            Long id = value.getSkill() == null ? null : value.getSkill().getId();
            return id + ":" + value.getLevel() + ":" + value.getValidFrom() + ":" + value.getValidTo();
        }));
    }

    private boolean sameQualificationAssignments(List<EmployeeQualificationAssignment> left,
                                                 List<EmployeeQualificationAssignment> right) {
        return assignmentKeys(left, value -> {
            Long id = value.getQualification() == null ? null : value.getQualification().getId();
            return id + ":" + value.getObtainedOn() + ":" + value.getExpiresOn() + ":" + value.getJustification();
        }).equals(assignmentKeys(right, value -> {
            Long id = value.getQualification() == null ? null : value.getQualification().getId();
            return id + ":" + value.getObtainedOn() + ":" + value.getExpiresOn() + ":" + value.getJustification();
        }));
    }

    private <T> List<String> assignmentKeys(List<T> values, java.util.function.Function<T, String> keyMapper) {
        return values == null ? List.of() : values.stream().map(keyMapper).sorted().toList();
    }

    private String teamMembershipKey(EmployeeTeamMembership membership) {
        Long teamId = membership.getTeam() == null ? null : membership.getTeam().getId();
        return teamId + ":" + membership.getStartDate() + ":" + membership.getEndDate();
    }

    private Long siteId(Employee employee) {
        return employee.getSite() == null ? null : employee.getSite().getId();
    }

    private boolean containsSkill(Employee existing, Long skillId, LocalDate validFrom) {
        return existing != null && existing.getSkills() != null && existing.getSkills().stream()
                .anyMatch(value -> value.getSkill() != null && Objects.equals(value.getSkill().getId(), skillId)
                        && Objects.equals(value.getValidFrom(), validFrom));
    }

    private boolean containsQualification(Employee existing, Long qualificationId, LocalDate obtainedOn) {
        return existing != null && existing.getQualifications() != null && existing.getQualifications().stream()
                .anyMatch(value -> value.getQualification() != null
                        && Objects.equals(value.getQualification().getId(), qualificationId)
                        && Objects.equals(value.getObtainedOn(), obtainedOn));
    }

    private void addChanged(List<String> fields, String label, boolean unchanged) {
        if (!unchanged) {
            fields.add(label);
        }
    }

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(Employee.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("EMP")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Employee> createBatch(String tenant, java.util.List<Employee> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Employee> updateBatch(String tenant, java.util.List<Employee> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public void deleteBatch(String tenant, java.util.List<Employee> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }
}
