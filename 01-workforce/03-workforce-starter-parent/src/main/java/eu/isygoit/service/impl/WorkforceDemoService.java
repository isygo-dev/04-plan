package eu.isygoit.service.impl;

import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.enums.IEnumEmployeeStatus;
import eu.isygoit.enums.ProductionEventType;
import eu.isygoit.enums.ShiftCategory;
import eu.isygoit.enums.WorkforceRuleType;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.model.CoverageSkillNeed;
import eu.isygoit.model.Employee;
import eu.isygoit.model.EmployeeContract;
import eu.isygoit.model.EmployeeSkillAssignment;
import eu.isygoit.model.Machine;
import eu.isygoit.model.MachineShiftRequirement;
import eu.isygoit.model.ProductionEvent;
import eu.isygoit.model.RuleSet;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.ShiftTemplate;
import eu.isygoit.model.Site;
import eu.isygoit.model.Skill;
import eu.isygoit.model.Team;
import eu.isygoit.model.TeamMembership;
import eu.isygoit.model.WorkforceRule;
import eu.isygoit.repository.EmployeeContractRepository;
import eu.isygoit.repository.EmployeeRepository;
import eu.isygoit.repository.MachineRepository;
import eu.isygoit.repository.MachineShiftRequirementRepository;
import eu.isygoit.repository.ProductionEventRepository;
import eu.isygoit.repository.RuleSetRepository;
import eu.isygoit.repository.ScheduleRepository;
import eu.isygoit.repository.ShiftTemplateRepository;
import eu.isygoit.repository.SiteRepository;
import eu.isygoit.repository.SkillRepository;
import eu.isygoit.repository.TeamRepository;
import eu.isygoit.remote.aps.ApsProductionLine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.DayOfWeek;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Demonstration data (profile {@code demo} only) for the production scenarios: the site "Usine Démo", its three shifts,
 * skills, a rule set, the machines of the scenario with their operator needs, the employees with their contracts, and
 * the teams. The APS demonstration data ({@code ProductionDemoService}) finds the site, the shifts and the machines
 * <b>by name</b>, so the names below are part of the contract between the two services.
 * <ul>
 *   <li>S1 (simple factory): machines "S1-A" .. "S1-E", 24 employees in 4 teams;</li>
 *   <li>S2 (complex factory): machines "S2-01" .. "S2-45" ("S2-45" is a shared laboratory of capacity 2),
 *   120 employees in 10 teams.</li>
 * </ul>
 * Every machine needs 2 operators holding the skill "Opérateur" on each of the three shifts, so that the alternative
 * machines of a production line always ask for the same operators. Objects that already exist (same name) are kept, so
 * the call can be repeated and S1 and S2 can both be loaded.
 */
@Slf4j
@Service
@Profile("demo")
public class WorkforceDemoService {

    public static final String SITE_NAME = "Usine Démo";
    public static final String OPERATOR_SKILL = "Opérateur";
    private static final List<String> SPECIALTY_SKILLS = List.of("Préparation", "Usinage", "Bobinage", "Soudure",
            "Assemblage", "Contrôle qualité", "Calibration");
    private static final LocalDate ENTRY_DATE = LocalDate.of(2020, 1, 1);

    private record ShiftSpec(String name, ShiftCategory category, LocalTime start, LocalTime end) {
    }

    private static final List<ShiftSpec> SHIFTS = List.of(
            new ShiftSpec("Matin", ShiftCategory.DAY, LocalTime.of(6, 0), LocalTime.of(14, 0)),
            new ShiftSpec("Après-midi", ShiftCategory.EVENING, LocalTime.of(14, 0), LocalTime.of(22, 0)),
            new ShiftSpec("Nuit", ShiftCategory.NIGHT, LocalTime.of(22, 0), LocalTime.of(6, 0)));

    /**
     * Outcome of a seed call: what was created and what already existed.
     */
    public record SeedReport(String scenario, List<String> created, List<String> kept) {
    }

    private final SiteService siteService;
    private final ShiftTemplateService shiftService;
    private final SkillService skillService;
    private final RuleSetService ruleSetService;
    private final MachineService machineService;
    private final MachineShiftRequirementService requirementService;
    private final EmployeeService employeeService;
    private final EmployeeContractService contractService;
    private final TeamService teamService;
    private final SiteRepository sites;
    private final ShiftTemplateRepository shifts;
    private final SkillRepository skills;
    private final RuleSetRepository ruleSets;
    private final MachineRepository machines;
    private final MachineShiftRequirementRepository requirements;
    private final EmployeeRepository employees;
    private final EmployeeContractRepository contracts;
    private final TeamRepository teams;
    private final ScheduleRepository schedules;
    private final ProductionEventRepository productionEvents;
    private final ProductionEventService productionEventService;
    private final ProductionModelClient productionModelClient;

    public WorkforceDemoService(SiteService siteService, ShiftTemplateService shiftService, SkillService skillService,
                                RuleSetService ruleSetService, MachineService machineService,
                                MachineShiftRequirementService requirementService, EmployeeService employeeService,
                                EmployeeContractService contractService, TeamService teamService,
                                SiteRepository sites, ShiftTemplateRepository shifts, SkillRepository skills,
                                RuleSetRepository ruleSets, MachineRepository machines,
                                MachineShiftRequirementRepository requirements, EmployeeRepository employees,
                                EmployeeContractRepository contracts, TeamRepository teams,
                                ScheduleRepository schedules, ProductionEventRepository productionEvents,
                                ProductionEventService productionEventService,
                                ProductionModelClient productionModelClient) {
        this.siteService = siteService;
        this.shiftService = shiftService;
        this.skillService = skillService;
        this.ruleSetService = ruleSetService;
        this.machineService = machineService;
        this.requirementService = requirementService;
        this.employeeService = employeeService;
        this.contractService = contractService;
        this.teamService = teamService;
        this.sites = sites;
        this.shifts = shifts;
        this.skills = skills;
        this.ruleSets = ruleSets;
        this.machines = machines;
        this.requirements = requirements;
        this.employees = employees;
        this.contracts = contracts;
        this.teams = teams;
        this.schedules = schedules;
        this.productionEvents = productionEvents;
        this.productionEventService = productionEventService;
        this.productionModelClient = productionModelClient;
    }

    public SeedReport seed(String tenant, String scenarioName) {
        String scenario = scenarioName == null ? "" : scenarioName.trim().toUpperCase(Locale.ROOT);
        List<String> machineNames = new ArrayList<>();
        int employeeCount;
        int teamCount;
        switch (scenario) {
            case "S1" -> {
                for (char c = 'A'; c <= 'E'; c++) {
                    machineNames.add("S1-" + c);
                }
                employeeCount = 24;
                teamCount = 4;
            }
            case "S2" -> {
                for (int i = 1; i <= 45; i++) {
                    machineNames.add(String.format(Locale.ROOT, "S2-%02d", i));
                }
                employeeCount = 120;
                teamCount = 10;
            }
            default -> throw new BadRequestException("The scenario must be S1 or S2.");
        }

        List<String> created = new ArrayList<>();
        List<String> kept = new ArrayList<>();
        Site site = ensureSite(tenant, created, kept);
        Map<String, ShiftTemplate> shiftsByName = ensureShifts(tenant, site, created, kept);
        Map<String, Skill> skillsByName = ensureSkills(tenant, created, kept);
        RuleSet ruleSet = ensureRuleSet(tenant, created, kept);
        ensureMachines(tenant, site, machineNames, shiftsByName, skillsByName.get(OPERATOR_SKILL), created, kept);
        List<Employee> staff = ensureEmployees(tenant, site, scenario, employeeCount, skillsByName, created, kept);
        ensureContracts(tenant, staff, ruleSet, created, kept);
        ensureTeams(tenant, site, scenario, teamCount, staff, created, kept);
        log.info("Workforce demonstration {} seeded for tenant {}: {} created, {} kept", scenario, tenant,
                created.size(), kept.size());
        return new SeedReport(scenario, created, kept);
    }

    public SeedReport seedMondayMorning(String tenant, Long scheduleId) {
        Schedule schedule = schedules.findByTenantIgnoreCaseAndId(tenant, scheduleId)
                .orElseThrow(() -> new BadRequestException("The selected production schedule is unavailable."));
        if (!Boolean.TRUE.equals(schedule.getIncludeProduction()) || schedule.getSite() == null) {
            throw new BadRequestException("The Monday stress test requires a production schedule with a site.");
        }
        LocalDate monday = schedule.getStartDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        if (monday.isAfter(schedule.getEndDate())) {
            throw new BadRequestException("The schedule horizon does not contain a Monday for the stress test.");
        }
        Long siteId = schedule.getSite().getId();
        Machine cnc = find(machines.findAll(), tenant, Machine::getTenant,
                value -> value.getSite() != null && Objects.equals(value.getSite().getId(), siteId)
                        && Boolean.TRUE.equals(value.getActive())
                        && "S2-01".equalsIgnoreCase(value.getName()));
        Machine laboratory = find(machines.findAll(), tenant, Machine::getTenant,
                value -> value.getSite() != null && Objects.equals(value.getSite().getId(), siteId)
                        && Boolean.TRUE.equals(value.getActive())
                        && "S2-45".equalsIgnoreCase(value.getName())
                        && value.getCapacity() != null && value.getCapacity() >= 2);
        if (cnc == null || laboratory == null) {
            throw new BadRequestException("Seed the S2 Workforce machines before loading the Monday stress test.");
        }
        List<Employee> staff = employees.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> value.getSite() != null && Objects.equals(value.getSite().getId(), siteId))
                .filter(value -> value.getStatus() == IEnumEmployeeStatus.Types.ACTIVE)
                .toList();
        Employee firstAbsent = staff.stream().filter(value -> "S2-001".equalsIgnoreCase(value.getLastName()))
                .findFirst().orElseThrow(() -> new BadRequestException("Seed the S2 Workforce employees first."));
        Employee secondAbsent = staff.stream().filter(value -> "S2-002".equalsIgnoreCase(value.getLastName()))
                .findFirst().orElseThrow(() -> new BadRequestException("Seed the S2 Workforce employees first."));
        Team engagedTeam = find(teams.findAll(), tenant, Team::getTenant,
                value -> value.getSite() != null && Objects.equals(value.getSite().getId(), siteId)
                        && "S2 Équipe 01".equalsIgnoreCase(value.getName()));
        if (engagedTeam == null) {
            throw new BadRequestException("Seed the S2 Workforce teams before loading the Monday stress test.");
        }
        var productionModel = productionModelClient.snapshot(siteId);
        if (productionModel == null || productionModel.getLines() == null) {
            throw new BadRequestException("APS returned no production lines for the S2 stress test.");
        }
        ApsProductionLine bottleneckLine = productionModel.getLines().stream()
                .filter(value -> Boolean.TRUE.equals(value.getActive()) && value.getId() != null)
                .filter(value -> value.getNeedMachines() != null && value.getNeedMachines().stream()
                        .anyMatch(need -> Objects.equals(need.getMachineId(), laboratory.getId())))
                .findFirst()
                .orElseThrow(() -> new BadRequestException(
                        "The APS model has no active line using the S2 shared laboratory."));

        LocalDateTime startsAt = monday.atTime(6, 0);
        LocalDateTime occurredAt = startsAt.minusMinutes(15);
        LocalDateTime endOfShift = startsAt.plusHours(8);
        List<String> created = new ArrayList<>();
        List<String> kept = new ArrayList<>();
        ensureMondayEvent(tenant, schedule, "cnc", ProductionEventType.MACHINE_BREAKDOWN,
                occurredAt, startsAt, startsAt.plusHours(12), null, cnc.getId(), null, null, null,
                "CNC indisponible pendant 12 h", created, kept);
        ensureMondayEvent(tenant, schedule, "absence-1", ProductionEventType.EMPLOYEE_ABSENCE,
                occurredAt, startsAt, endOfShift, firstAbsent.getId(), null, null, null, null,
                "Premier opérateur absent", created, kept);
        ensureMondayEvent(tenant, schedule, "absence-2", ProductionEventType.EMPLOYEE_ABSENCE,
                occurredAt, startsAt, endOfShift, secondAbsent.getId(), null, null, null, null,
                "Second opérateur absent", created, kept);
        ensureMondayEvent(tenant, schedule, "urgent-order", ProductionEventType.URGENT_ORDER,
                occurredAt, null, null, null, null, null, bottleneckLine.getId(), 100L,
                "Commande urgente à livrer sous 48 h", created, kept, startsAt.plusHours(48));
        ensureMondayEvent(tenant, schedule, "team-engaged", ProductionEventType.TEAM_UNAVAILABLE,
                occurredAt, startsAt, endOfShift, null, null, engagedTeam.getId(), null, null,
                "Équipe engagée sur une intervention prioritaire", created, kept);
        kept.add("laboratoire partagé S2-45 (capacité 2), goulot de la ligne " + bottleneckLine.getCode());
        return new SeedReport("MONDAY", created, kept);
    }

    private void ensureMondayEvent(String tenant, Schedule schedule, String key, ProductionEventType type,
                                   LocalDateTime occurredAt, LocalDateTime startsAt, LocalDateTime endsAt,
                                   Long employeeId, Long machineId, Long teamId, Long lineId, Long quantity,
                                   String description, List<String> created, List<String> kept) {
        ensureMondayEvent(tenant, schedule, key, type, occurredAt, startsAt, endsAt, employeeId, machineId,
                teamId, lineId, quantity, description, created, kept, null);
    }

    private void ensureMondayEvent(String tenant, Schedule schedule, String key, ProductionEventType type,
                                   LocalDateTime occurredAt, LocalDateTime startsAt, LocalDateTime endsAt,
                                   Long employeeId, Long machineId, Long teamId, Long lineId, Long quantity,
                                   String description, List<String> created, List<String> kept,
                                   LocalDateTime dueAt) {
        String marker = "L10-MONDAY:" + key;
        boolean exists = productionEvents.findByTenantIgnoreCaseAndScheduleIdOrderByOccurredAtDesc(
                        tenant, schedule.getId()).stream()
                .anyMatch(value -> value.getComment() != null && value.getComment().startsWith(marker));
        if (exists) {
            kept.add(key);
            return;
        }
        productionEventService.create(tenant, ProductionEvent.builder().tenant(tenant).schedule(schedule)
                .type(type).occurredAt(occurredAt).startsAt(startsAt).endsAt(endsAt).dueAt(dueAt)
                .employeeId(employeeId).machineId(machineId).teamId(teamId).lineId(lineId).quantity(quantity)
                .comment(marker + " — " + description).build());
        created.add(key);
    }

    private Site ensureSite(String tenant, List<String> created, List<String> kept) {
        Site existing = find(sites.findAll(), tenant, Site::getTenant, site -> SITE_NAME.equalsIgnoreCase(site.getName()));
        if (existing != null) {
            kept.add("site " + SITE_NAME);
            return existing;
        }
        created.add("site " + SITE_NAME);
        return siteService.create(tenant, Site.builder().tenant(tenant).name(SITE_NAME).timezone("Europe/Paris")
                .active(true).build());
    }

    private Map<String, ShiftTemplate> ensureShifts(String tenant, Site site, List<String> created,
                                                    List<String> kept) {
        Map<String, ShiftTemplate> byName = new HashMap<>();
        for (ShiftSpec spec : SHIFTS) {
            ShiftTemplate existing = find(shifts.findAll(), tenant, ShiftTemplate::getTenant,
                    shift -> shift.getSite() != null && site.getId().equals(shift.getSite().getId())
                            && spec.name().equalsIgnoreCase(shift.getName()));
            if (existing != null) {
                byName.put(spec.name(), existing);
                kept.add("shift " + spec.name());
                continue;
            }
            byName.put(spec.name(), shiftService.create(tenant, ShiftTemplate.builder().tenant(tenant).site(site)
                    .name(spec.name()).category(spec.category()).startTime(spec.start()).endTime(spec.end())
                    .pauseMinutes(30).active(true).build()));
            created.add("shift " + spec.name());
        }
        return byName;
    }

    private Map<String, Skill> ensureSkills(String tenant, List<String> created, List<String> kept) {
        Map<String, Skill> byName = new HashMap<>();
        List<String> names = new ArrayList<>();
        names.add(OPERATOR_SKILL);
        names.addAll(SPECIALTY_SKILLS);
        for (String name : names) {
            Skill existing = find(skills.findAll(), tenant, Skill::getTenant,
                    skill -> name.equalsIgnoreCase(skill.getName()));
            if (existing != null) {
                byName.put(name, existing);
                kept.add("skill " + name);
                continue;
            }
            byName.put(name, skillService.create(tenant, Skill.builder().tenant(tenant).name(name)
                    .category("Production").active(true).build()));
            created.add("skill " + name);
        }
        return byName;
    }

    private RuleSet ensureRuleSet(String tenant, List<String> created, List<String> kept) {
        String name = "Règles démo production";
        RuleSet existing = find(ruleSets.findAll(), tenant, RuleSet::getTenant,
                rules -> name.equalsIgnoreCase(rules.getName()) && Boolean.TRUE.equals(rules.getActive()));
        if (existing != null) {
            kept.add("rule set " + name);
            return existing;
        }
        List<WorkforceRule> rules = new ArrayList<>();
        rules.add(rule(WorkforceRuleType.H05_MIN_REST_HOURS, 11));
        rules.add(rule(WorkforceRuleType.H06_MAX_DAILY_HOURS, 10));
        rules.add(rule(WorkforceRuleType.H06_MAX_WEEKLY_HOURS, 48));
        rules.add(rule(WorkforceRuleType.H07_MAX_CONSECUTIVE_DAYS, 6));
        created.add("rule set " + name);
        return ruleSetService.create(tenant, RuleSet.builder().tenant(tenant).name(name).rules(rules)
                .active(true).build());
    }

    private static WorkforceRule rule(WorkforceRuleType type, int value) {
        WorkforceRule rule = new WorkforceRule();
        rule.setType(type);
        rule.setValue(value);
        return rule;
    }

    private void ensureMachines(String tenant, Site site, List<String> machineNames,
                                Map<String, ShiftTemplate> shiftsByName, Skill operatorSkill,
                                List<String> created, List<String> kept) {
        Set<String> existingRequirements = new HashSet<>();
        for (MachineShiftRequirement requirement : requirements.findByTenantIgnoreCase(tenant)) {
            if (requirement.getMachine() != null && requirement.getShiftTemplate() != null) {
                existingRequirements.add(requirement.getMachine().getId() + ":" + requirement.getShiftTemplate().getId());
            }
        }
        int machinesCreated = 0;
        int requirementsCreated = 0;
        for (String name : machineNames) {
            Machine machine = find(machines.findAll(), tenant, Machine::getTenant,
                    value -> value.getSite() != null && site.getId().equals(value.getSite().getId())
                            && name.equalsIgnoreCase(value.getName()));
            if (machine == null) {
                int capacity = "S2-45".equals(name) ? 2 : 1;
                machine = machineService.create(tenant, Machine.builder().tenant(tenant).site(site).name(name)
                        .category("S2-45".equals(name) ? "Laboratoire" : "Machine").capacity(capacity)
                        .active(true).build());
                machinesCreated++;
            }
            for (ShiftSpec spec : SHIFTS) {
                ShiftTemplate shift = shiftsByName.get(spec.name());
                if (existingRequirements.contains(machine.getId() + ":" + shift.getId())) {
                    continue;
                }
                requirementService.create(tenant, MachineShiftRequirement.builder().tenant(tenant).machine(machine)
                        .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).operatorCount(2)
                        .skillNeeds(new ArrayList<>(List.of(new CoverageSkillNeed(operatorSkill, 1))))
                        .active(true).build());
                requirementsCreated++;
            }
        }
        created.add(machinesCreated + " machine(s)");
        created.add(requirementsCreated + " operator need(s) per machine and shift");
        if (machinesCreated == 0 && requirementsCreated == 0) {
            kept.add(machineNames.size() + " machine(s) with their operator needs");
        }
    }

    private List<Employee> ensureEmployees(String tenant, Site site, String scenario, int count,
                                           Map<String, Skill> skillsByName, List<String> created,
                                           List<String> kept) {
        Map<String, Employee> existingByName = new HashMap<>();
        for (Employee employee : employees.findAll()) {
            if (tenant.equalsIgnoreCase(employee.getTenant())) {
                existingByName.put(fullName(employee.getFirstName(), employee.getLastName()), employee);
            }
        }
        List<Employee> staff = new ArrayList<>();
        int createdCount = 0;
        for (int i = 1; i <= count; i++) {
            String lastName = String.format(Locale.ROOT, "%s-%03d", scenario, i);
            Employee employee = existingByName.get(fullName("Employé", lastName));
            if (employee == null) {
                List<EmployeeSkillAssignment> skillAssignments = new ArrayList<>();
                skillAssignments.add(new EmployeeSkillAssignment(skillsByName.get(OPERATOR_SKILL), 3, null, null));
                skillAssignments.add(new EmployeeSkillAssignment(
                        skillsByName.get(SPECIALTY_SKILLS.get(i % SPECIALTY_SKILLS.size())), 3, null, null));
                employee = employeeService.create(tenant, Employee.builder().tenant(tenant).firstName("Employé")
                        .lastName(lastName).email(scenario.toLowerCase(Locale.ROOT) + "-" + i + "@demo.local")
                        .status(IEnumEmployeeStatus.Types.ACTIVE).entryDate(ENTRY_DATE).site(site)
                        .skills(skillAssignments).build());
                createdCount++;
            }
            staff.add(employee);
        }
        created.add(createdCount + " employee(s)");
        if (createdCount == 0) {
            kept.add(count + " employee(s)");
        }
        return staff;
    }

    private void ensureContracts(String tenant, List<Employee> staff, RuleSet ruleSet, List<String> created,
                                 List<String> kept) {
        Set<Long> withContract = new HashSet<>();
        for (EmployeeContract contract : contracts.findAll()) {
            if (tenant.equalsIgnoreCase(contract.getTenant()) && contract.getEmployee() != null) {
                withContract.add(contract.getEmployee().getId());
            }
        }
        int createdCount = 0;
        for (Employee employee : staff) {
            if (withContract.contains(employee.getId())) {
                continue;
            }
            contractService.create(tenant, EmployeeContract.builder().tenant(tenant).employee(employee)
                    .ruleSet(ruleSet).contractType("CDI").fte(new BigDecimal("1.000"))
                    .minimumHoursPerWeek(new BigDecimal("24")).maximumHoursPerWeek(new BigDecimal("48"))
                    .startDate(ENTRY_DATE).active(true).build());
            createdCount++;
        }
        created.add(createdCount + " contract(s)");
        if (createdCount == 0) {
            kept.add(staff.size() + " contract(s)");
        }
    }

    private void ensureTeams(String tenant, Site site, String scenario, int teamCount, List<Employee> staff,
                             List<String> created, List<String> kept) {
        Set<String> existingNames = new HashSet<>();
        for (Team team : teams.findAll()) {
            if (tenant.equalsIgnoreCase(team.getTenant()) && team.getName() != null) {
                existingNames.add(team.getName().toLowerCase(Locale.ROOT));
            }
        }
        int createdCount = 0;
        for (int t = 0; t < teamCount; t++) {
            String name = String.format(Locale.ROOT, "%s Équipe %02d", scenario, t + 1);
            if (existingNames.contains(name.toLowerCase(Locale.ROOT))) {
                continue;
            }
            List<TeamMembership> members = new ArrayList<>();
            for (int i = t; i < staff.size(); i += teamCount) {
                members.add(new TeamMembership(staff.get(i), ENTRY_DATE, null));
            }
            teamService.create(tenant, Team.builder().tenant(tenant).site(site).name(name).members(members)
                    .active(true).build());
            createdCount++;
        }
        created.add(createdCount + " team(s)");
        if (createdCount == 0) {
            kept.add(teamCount + " team(s)");
        }
    }

    private static String fullName(String firstName, String lastName) {
        return (firstName + " " + lastName).toLowerCase(Locale.ROOT);
    }

    private static <T> T find(List<T> values, String tenant, Function<T, String> tenantOf, Predicate<T> match) {
        return values.stream()
                .filter(value -> tenant.equalsIgnoreCase(tenantOf.apply(value)))
                .filter(match)
                .findFirst().orElse(null);
    }
}
