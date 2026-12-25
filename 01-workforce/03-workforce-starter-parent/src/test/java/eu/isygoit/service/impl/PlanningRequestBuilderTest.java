package eu.isygoit.service.impl;

import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.enums.AvailabilityKind;
import eu.isygoit.enums.IEnumEmployeeStatus;
import eu.isygoit.enums.WorkforceRuleType;
import eu.isygoit.model.*;
import eu.isygoit.dto.request.PlanningRequest;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Duration;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PlanningRequestBuilderTest {
    private final PlanningRequestBuilder builder = new PlanningRequestBuilder();

    @Test
    void buildsDeterministicPiiFreeRequestFromEligibleEmployeesAndZonedHorizon() {
        LocalDate start = LocalDate.of(2026, 3, 29);
        Site site = Site.builder().id(10L).name("Test site").timezone("Europe/Paris").active(true).build();
        Schedule schedule = schedule(site, start, start.plusDays(1));
        Skill skill = Skill.builder().id(2L).code("CARE").build();
        Position position = Position.builder().id(3L).site(site).requiredSkills(Set.of(skill)).build();
        ShiftTemplate shift = ShiftTemplate.builder().id(4L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        CoverageRequirement requirement = CoverageRequirement.builder().id(5L).site(site).position(position)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).minimum(1).target(1).maximum(1)
                .active(true).build();
        Employee eligible = employee(1L, site, IEnumEmployeeStatus.Types.ACTIVE, "PII_FIRST", start);
        eligible.setSkills(List.of(new EmployeeSkillAssignment(skill, 3, start, null)));
        Employee inactive = employee(2L, site, IEnumEmployeeStatus.Types.INACTIVE, "INACTIVE_NAME", start);
        Employee withoutContract = employee(3L, site, IEnumEmployeeStatus.Types.ACTIVE, "NO_CONTRACT_NAME", start);
        EmployeeContract contract = EmployeeContract.builder().employee(eligible).active(true).startDate(start).build();

        PlanningRequest first = build(schedule, List.of(eligible, inactive, withoutContract),
                List.of(requirement), List.of(contract)).request();
        PlanningRequest second = build(schedule, List.of(withoutContract, inactive, eligible),
                List.of(requirement), List.of(contract)).request();

        assertEquals(first, second);
        assertEquals(1, first.resources().size());
        assertNull(first.resources().get(0).name());
        assertTrue(first.resources().get(0).id().startsWith("wfr-"));
        assertNotEquals("employee-1", first.resources().get(0).id());
        assertEquals(2, first.tasks().size());
        assertTrue(first.tasks().stream().allMatch(task ->
                task.effectiveRequirements().get(0).selector().resourceIds()
                        .equals(List.of(first.resources().get(0).id()))));
        assertFalse(first.toString().contains("PII_FIRST"));
        assertFalse(first.toString().contains("INACTIVE_NAME"));
        assertFalse(first.toString().contains("NO_CONTRACT_NAME"));
        assertEquals(Duration.ofHours(47),
                Duration.between(first.horizon().start(), first.horizon().end()));
    }

    @Test
    void doesNotBroadenCandidateSelectorWhenNoEmployeeIsQualified() {
        LocalDate start = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Test site").timezone("UTC").active(true).build();
        Schedule schedule = schedule(site, start, start);
        Skill requiredSkill = Skill.builder().id(2L).code("CARE").build();
        Position position = Position.builder().id(3L).site(site).requiredSkills(Set.of(requiredSkill)).build();
        ShiftTemplate shift = ShiftTemplate.builder().id(4L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        CoverageRequirement requirement = CoverageRequirement.builder().id(5L).site(site).position(position)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).minimum(1).target(1).maximum(1)
                .active(true).build();
        Employee unqualified = employee(1L, site, IEnumEmployeeStatus.Types.ACTIVE, "PRIVATE", start);
        EmployeeContract contract = EmployeeContract.builder().employee(unqualified).active(true).startDate(start).build();

        PlanningRequestBuilder.BuildResult result = build(schedule, List.of(unqualified),
                List.of(requirement), List.of(contract));

        assertTrue(result.request().tasks().isEmpty());
        assertTrue(result.warnings().contains("NO_QUALIFIED_EMPLOYEE:5:2026-09-07"));
        assertFalse(result.request().toString().contains("PRIVATE"));
    }

    @Test
    void mandatoryPositiveAvailabilityRestrictsShiftCandidates() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Test site").timezone("UTC").active(true).build();
        Schedule schedule = schedule(site, day, day);
        ShiftTemplate shift = ShiftTemplate.builder().id(4L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        Position position = Position.builder().id(3L).site(site).build();
        CoverageRequirement requirement = CoverageRequirement.builder().id(5L).site(site).position(position)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).minimum(1).target(1).maximum(1)
                .active(true).build();
        Employee employee = employee(1L, site, IEnumEmployeeStatus.Types.ACTIVE, "PRIVATE", day);
        EmployeeContract contract = EmployeeContract.builder().employee(employee).active(true).startDate(day).build();
        EmployeeAvailability availability = EmployeeAvailability.builder().employee(employee)
                .dayOfWeek(day.getDayOfWeek().getValue()).startTime(LocalTime.of(9, 0))
                .endTime(LocalTime.of(17, 0)).kind(AvailabilityKind.AVAILABLE).mandatory(true).build();

        PlanningRequestBuilder.BuildResult result = build(schedule, List.of(employee), List.of(requirement),
                List.of(contract), List.of(availability));

        assertTrue(result.request().tasks().isEmpty());
        assertTrue(result.warnings().contains("NO_AVAILABLE_EMPLOYEE:5:2026-09-07"));
    }

    @Test
    void buildsMachineOperationWithExactOperatorsAndTeamRole() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Test site").timezone("UTC").active(true).build();
        Schedule schedule = schedule(site, day, day);
        ShiftTemplate shift = ShiftTemplate.builder().id(4L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        Machine machine = Machine.builder().id(6L).site(site).active(true).build();
        MachineShiftRequirement requirement = MachineShiftRequirement.builder().id(8L).machine(machine)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).operatorCount(2).active(true).build();
        Employee first = employee(1L, site, IEnumEmployeeStatus.Types.ACTIVE, "FIRST", day);
        Employee second = employee(2L, site, IEnumEmployeeStatus.Types.ACTIVE, "SECOND", day);
        Team team = Team.builder().id(9L).site(site).active(true).members(List.of(
                new TeamMembership(first, day, null), new TeamMembership(second, day, null))).build();
        List<EmployeeContract> contracts = List.of(
                EmployeeContract.builder().employee(first).active(true).startDate(day).build(),
                EmployeeContract.builder().employee(second).active(true).startDate(day).build());
        EmployeePreference avoidPreference = EmployeePreference.builder().employee(first)
                .dayOfWeek(day.getDayOfWeek().getValue()).shiftCode("Day").avoid(true).weight(4).active(true).build();

        PlanningRequestBuilder.BuildResult result = builder.build(schedule, List.of(first, second), List.of(),
                List.of(requirement), List.of(team), List.of(), List.of(), List.of(), contracts,
                List.of(), List.of(avoidPreference), List.of());

        assertEquals(2, result.request().tasks().size());
        assertEquals(4, result.request().resources().size());
        assertEquals(3, result.request().tasks().get(0).effectiveRequirements().size());
        assertEquals(1, result.request().tasks().get(0).effectiveRequirements().get(0).count());
        assertEquals(List.of("employee", "machine", "team"),
                result.request().tasks().get(0).effectiveRequirements().stream()
                        .map(eu.isygoit.dto.request.ResourceRequirement::role).toList());
        assertFalse(result.request().constraints().stream().anyMatch(value ->
                "same_resource".equals(value.type()) && "team".equals(value.params().get("role"))));
        assertTrue(result.request().tasks().get(0).preferences().stream().anyMatch(value ->
                value.kind() == eu.isygoit.dto.request.Preference.Kind.AVOID_RESOURCE));
    }

    @Test
    void allowsMachineOperatorsFromDifferentTeamsOnTheSameShift() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Test site").timezone("UTC").active(true).build();
        Schedule schedule = schedule(site, day, day);
        ShiftTemplate shift = ShiftTemplate.builder().id(4L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        Machine machine = Machine.builder().id(6L).site(site).active(true).build();
        MachineShiftRequirement requirement = MachineShiftRequirement.builder().id(8L).machine(machine)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).operatorCount(2).active(true).build();
        Employee first = employee(1L, site, IEnumEmployeeStatus.Types.ACTIVE, "FIRST", day);
        Employee second = employee(2L, site, IEnumEmployeeStatus.Types.ACTIVE, "SECOND", day);
        Team firstTeam = Team.builder().id(9L).site(site).active(true)
                .members(List.of(new TeamMembership(first, day, null))).build();
        Team secondTeam = Team.builder().id(10L).site(site).active(true)
                .members(List.of(new TeamMembership(second, day, null))).build();
        List<EmployeeContract> contracts = List.of(
                EmployeeContract.builder().employee(first).active(true).startDate(day).build(),
                EmployeeContract.builder().employee(second).active(true).startDate(day).build());

        PlanningRequest request = builder.build(schedule, List.of(first, second), List.of(),
                List.of(requirement), List.of(firstTeam, secondTeam), List.of(), List.of(), List.of(),
                contracts, List.of(), List.of(), List.of()).request();

        assertEquals(2, request.tasks().size());
        assertEquals(2, request.resources().stream().filter(value -> "team".equals(value.typeId())).count());
        assertTrue(request.tasks().stream().allMatch(task -> task.effectiveRequirements().stream()
                .filter(value -> "team".equals(value.role()))
                .allMatch(value -> value.selector().resourceIds().size() == 2)));
        assertFalse(request.constraints().stream().anyMatch(value ->
                "same_resource".equals(value.type()) && "team".equals(value.params().get("role"))));
    }

    @Test
    void mapsSoftAvailabilityWindowsToAssignmentPreferences() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Test site").timezone("UTC").active(true).build();
        Schedule schedule = schedule(site, day, day);
        ShiftTemplate shift = ShiftTemplate.builder().id(4L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        Position position = Position.builder().id(3L).site(site).build();
        CoverageRequirement requirement = CoverageRequirement.builder().id(5L).site(site).position(position)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).minimum(1).target(1).maximum(1)
                .active(true).build();
        Employee employee = employee(1L, site, IEnumEmployeeStatus.Types.ACTIVE, "PRIVATE", day);
        EmployeeContract contract = EmployeeContract.builder().employee(employee).active(true).startDate(day).build();
        List<EmployeeAvailability> availability = List.of(
                EmployeeAvailability.builder().employee(employee)
                        .dayOfWeek(day.getDayOfWeek().getValue()).startTime(LocalTime.of(8, 0))
                        .endTime(LocalTime.of(16, 0)).kind(AvailabilityKind.AVAILABLE).mandatory(false).build(),
                EmployeeAvailability.builder().employee(employee)
                        .dayOfWeek(day.getDayOfWeek().getValue()).startTime(LocalTime.of(8, 0))
                        .endTime(LocalTime.of(16, 0)).kind(AvailabilityKind.UNAVAILABLE).mandatory(false).build());

        PlanningRequest request = builder.build(schedule, List.of(employee), List.of(requirement),
                List.of(), List.of(), availability, List.of(), List.of(), List.of(contract),
                List.of(), List.of(), List.of()).request();

        assertEquals(2, request.tasks().size());
        assertTrue(request.tasks().stream().allMatch(task -> task.preferences().stream().anyMatch(value ->
                value.kind() == eu.isygoit.dto.request.Preference.Kind.RESOURCE)
                && task.preferences().stream().anyMatch(value ->
                value.kind() == eu.isygoit.dto.request.Preference.Kind.AVOID_RESOURCE)));
    }

    @Test
    void mapsAvoidPreferencesAndEmployeeLoadBalancingObjectives() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Test site").timezone("UTC").active(true).build();
        Schedule schedule = schedule(site, day, day);
        ShiftTemplate shift = ShiftTemplate.builder().id(4L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        Position position = Position.builder().id(3L).site(site).build();
        CoverageRequirement requirement = CoverageRequirement.builder().id(5L).site(site).position(position)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).minimum(1).target(1).maximum(1)
                .active(true).build();
        Employee employee = employee(1L, site, IEnumEmployeeStatus.Types.ACTIVE, "PRIVATE", day);
        EmployeeContract contract = EmployeeContract.builder().employee(employee).active(true).startDate(day).build();
        EmployeePreference preference = EmployeePreference.builder().employee(employee)
                .dayOfWeek(day.getDayOfWeek().getValue()).shiftCode("Day").avoid(true).weight(5).active(true).build();

        PlanningRequest result = builder.build(schedule, List.of(employee), List.of(requirement), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(contract), List.of(), List.of(preference),
                List.of()).request();

        assertEquals(eu.isygoit.dto.request.Preference.Kind.AVOID_RESOURCE,
                result.tasks().get(0).preferences().get(0).kind());
        assertTrue(result.objectives().stream().anyMatch(value ->
                "minimize_preference_penalty".equals(value.type())));
        assertTrue(result.objectives().stream().anyMatch(value ->
                "minimize_max_normalized_load".equals(value.type())
                        && "resourceType".equals(value.scope().kind())
                        && "employee".equals(value.scope().value())));
    }

    @Test
    void includesEveryMachineTaskRoleInLockedInitialAssignments() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Test site").timezone("UTC").active(true).build();
        Schedule schedule = schedule(site, day, day);
        ShiftTemplate shift = ShiftTemplate.builder().id(4L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        Machine machine = Machine.builder().id(6L).site(site).active(true).build();
        MachineShiftRequirement requirement = MachineShiftRequirement.builder().id(8L).machine(machine)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).operatorCount(1).active(true).build();
        Employee employee = employee(1L, site, IEnumEmployeeStatus.Types.ACTIVE, "PRIVATE", day);
        Team team = Team.builder().id(9L).site(site).active(true).members(List.of(
                new TeamMembership(employee, day, null))).build();
        EmployeeContract contract = EmployeeContract.builder().employee(employee).active(true).startDate(day).build();
        String taskId = PlanningRequestBuilder.machineTaskId(requirement.getId(), day, 0);
        ScheduleAssignment locked = ScheduleAssignment.builder().employee(employee).machine(machine).team(team)
                .sourceTaskId(taskId).workDate(day)
                .startAt(day.atTime(8, 0).atZone(java.time.ZoneId.of("UTC")).toInstant())
                .locked(true).build();

        PlanningRequest result = builder.build(schedule, List.of(employee), List.of(), List.of(requirement),
                List.of(team), List.of(), List.of(), List.of(), List.of(contract), List.of(), List.of(),
                List.of(locked)).request();

        assertEquals(List.of(PlanningRequestBuilder.resourceId(schedule.getId(), employee.getId()),
                        PlanningRequestBuilder.machineResourceId(schedule.getId(), machine.getId()),
                        PlanningRequestBuilder.teamResourceId(schedule.getId(), team.getId(), day)),
                result.initialSolution().assignments().get(0).resourceIds());
    }

    @Test
    void mapsRuleSetAndContractWeeklyHourBoundsToCoreLoadConstraints() {
        LocalDate start = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Test site").timezone("UTC").active(true).build();
        Schedule schedule = schedule(site, start, start.plusDays(6));
        schedule.setRuleSet(RuleSet.builder().rules(List.of(
                new WorkforceRule(WorkforceRuleType.H09_MIN_CONTRACT_HOURS, 32),
                new WorkforceRule(WorkforceRuleType.H09_MAX_CONTRACT_HOURS, 40))).build());
        Employee employee = employee(1L, site, IEnumEmployeeStatus.Types.ACTIVE, "PRIVATE", start);
        EmployeeContract contract = EmployeeContract.builder().employee(employee).active(true)
                .startDate(start).minimumHoursPerWeek(new java.math.BigDecimal("20.00"))
                .maximumHoursPerWeek(new java.math.BigDecimal("40.00")).build();

        PlanningRequest request = build(schedule, List.of(employee), List.of(), List.of(contract)).request();

        assertTrue(request.constraints().stream().anyMatch(value ->
                "workforce-h09_min_contract_hours".equals(value.id())
                        && Integer.valueOf(1920).equals(value.params().get("min"))));
        assertTrue(request.constraints().stream().anyMatch(value ->
                "workforce-h09_max_contract_hours".equals(value.id())
                        && Integer.valueOf(2400).equals(value.params().get("max"))));
        assertTrue(request.constraints().stream().anyMatch(value ->
                "contract-hours-week-1".equals(value.id())
                        && !value.params().containsKey("min")
                        && Integer.valueOf(2400).equals(value.params().get("max"))));
        assertTrue(request.constraints().stream().anyMatch(value ->
                "contract-minimum-week-1".equals(value.id())
                        && value.enforcement() == eu.isygoit.enums.IEnumEnforcement.Types.SOFT
                        && Integer.valueOf(1200).equals(value.params().get("min"))));
        assertTrue(request.constraints().stream().anyMatch(value ->
                "contract-overtime-week-1".equals(value.id())
                        && value.enforcement() == eu.isygoit.enums.IEnumEnforcement.Types.SOFT
                        && Integer.valueOf(1200).equals(value.params().get("max"))
                        && value.weight() == 1));
    }

    @Test
    void mapsMinimumWeeklyRestRuleToCoreConstraint() {
        LocalDate start = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Test site").timezone("UTC").active(true).build();
        Schedule schedule = schedule(site, start, start.plusDays(6));
        schedule.setRuleSet(RuleSet.builder().rules(List.of(
                new WorkforceRule(WorkforceRuleType.H08_MIN_WEEKLY_REST_HOURS, 35))).build());

        PlanningRequest request = build(schedule, List.of(), List.of(), List.of()).request();

        assertTrue(request.constraints().stream().anyMatch(value ->
                "workforce-h08_min_weekly_rest_hours".equals(value.id())
                        && "min_weekly_rest".equals(value.type())
                        && Integer.valueOf(2100).equals(value.params().get("minRestTicks"))));
    }

    @Test
    void mapsMaximumNightShiftsToWeeklyEmployeeTaskLoad() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Test site").timezone("UTC").active(true).build();
        Schedule schedule = schedule(site, day, day.plusDays(6));
        schedule.setRuleSet(RuleSet.builder().rules(List.of(
                new WorkforceRule(WorkforceRuleType.MAX_NIGHT_SHIFTS_PER_WEEK, 2))).build());
        ShiftTemplate night = ShiftTemplate.builder().id(4L).site(site).name("Night")
                .startTime(LocalTime.of(22, 0)).endTime(LocalTime.of(6, 0))
                .category(eu.isygoit.enums.ShiftCategory.NIGHT).pauseMinutes(0).build();
        Position position = Position.builder().id(3L).site(site).build();
        CoverageRequirement requirement = CoverageRequirement.builder().id(5L).site(site).position(position)
                .shiftTemplate(night).dayType(CoverageDayType.EVERY_DAY).minimum(1).target(1).maximum(1)
                .active(true).build();
        Employee employee = employee(1L, site, IEnumEmployeeStatus.Types.ACTIVE, "PRIVATE", day);
        EmployeeContract contract = EmployeeContract.builder().employee(employee).active(true).startDate(day).build();

        PlanningRequest request = build(schedule, List.of(employee), List.of(requirement), List.of(contract)).request();

        assertTrue(request.tasks().stream().allMatch(task -> task.tags().contains("workforce-night")));
        assertTrue(request.constraints().stream().anyMatch(value ->
                "workforce-max_night_shifts_per_week".equals(value.id())
                        && "max_load_per_period".equals(value.type())
                        && "resourceType".equals(value.scope().kind())
                        && "employee".equals(value.scope().value())
                        && "COUNT".equals(value.params().get("metric"))
                        && Integer.valueOf(2).equals(value.params().get("max"))
                        && new eu.isygoit.dto.request.ConstraintScope("tag", "workforce-night")
                        .equals(value.params().get("taskScope"))));
    }

    @Test
    void excludesCoverageEmployeeWhoseSkillExpiresDuringOvernightShift() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Test site").timezone("UTC").active(true).build();
        Schedule schedule = schedule(site, day, day);
        Skill skill = Skill.builder().id(2L).code("CARE").build();
        Position position = Position.builder().id(3L).site(site).build();
        ShiftTemplate night = ShiftTemplate.builder().id(4L).site(site).name("Night")
                .startTime(LocalTime.of(22, 0)).endTime(LocalTime.of(6, 0))
                .category(eu.isygoit.enums.ShiftCategory.NIGHT).pauseMinutes(0).build();
        CoverageRequirement requirement = CoverageRequirement.builder().id(5L).site(site).position(position)
                .shiftTemplate(night).dayType(CoverageDayType.EVERY_DAY).minimum(1).target(1).maximum(1)
                .skillNeeds(List.of(new CoverageSkillNeed(skill, 1))).active(true).build();
        Employee employee = employee(1L, site, IEnumEmployeeStatus.Types.ACTIVE, "PRIVATE", day);
        employee.setSkills(List.of(new EmployeeSkillAssignment(skill, 1, day, day)));
        EmployeeContract contract = EmployeeContract.builder().employee(employee).active(true).startDate(day).build();

        PlanningRequestBuilder.BuildResult result = build(schedule, List.of(employee), List.of(requirement),
                List.of(contract));

        assertTrue(result.request().tasks().isEmpty());
        assertTrue(result.warnings().contains("NO_QUALIFIED_EMPLOYEE:5:2026-09-07"));
    }

    private PlanningRequestBuilder.BuildResult build(Schedule schedule, List<Employee> employees,
                                                      List<CoverageRequirement> requirements,
                                                      List<EmployeeContract> contracts) {
        return builder.build(schedule, employees, requirements, List.of(), List.of(), List.of(), contracts,
                List.of(), List.of(), List.of());
    }

    private PlanningRequestBuilder.BuildResult build(Schedule schedule, List<Employee> employees,
                                                      List<CoverageRequirement> requirements,
                                                      List<EmployeeContract> contracts,
                                                      List<EmployeeAvailability> availabilities) {
        return builder.build(schedule, employees, requirements, availabilities, List.of(), List.of(), contracts,
                List.of(), List.of(), List.of());
    }

    private Schedule schedule(Site site, LocalDate start, LocalDate end) {
        return Schedule.builder().id(80L).site(site).ruleSet(RuleSet.builder().rules(List.of()).build())
                .startDate(start).endDate(end).engine("cp_sat").maxTimeSeconds(30).seed(0L).build();
    }

    private Employee employee(Long id, Site site, IEnumEmployeeStatus.Types status, String firstName,
                              LocalDate entryDate) {
        return Employee.builder().id(id).site(site).status(status).firstName(firstName).lastName("Private")
                .entryDate(entryDate).build();
    }

    @Test
    void reportsUncoveredNeedWhenFewerCandidatesThanRequiredMinimum() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Test site").timezone("UTC").active(true).build();
        Schedule schedule = schedule(site, day, day);
        ShiftTemplate shift = ShiftTemplate.builder().id(4L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        Position position = Position.builder().id(3L).site(site).build();
        CoverageRequirement requirement = CoverageRequirement.builder().id(5L).site(site).position(position)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).minimum(2).target(2).maximum(2)
                .active(true).build();
        Employee employee = employee(1L, site, IEnumEmployeeStatus.Types.ACTIVE, "PRIVATE", day);
        EmployeeContract contract = EmployeeContract.builder().employee(employee).active(true).startDate(day).build();

        PlanningRequestBuilder.BuildResult result = build(schedule, List.of(employee), List.of(requirement),
                List.of(contract), List.of());

        assertTrue(result.request().tasks().isEmpty());
        assertTrue(result.warnings().stream().anyMatch(value ->
                value.startsWith("NO_AVAILABLE_EMPLOYEE:5:2026-09-07")
                        || value.startsWith("NO_QUALIFIED_EMPLOYEE:5:2026-09-07")));
    }

    @Test
    void workforceRulesOnlyTargetEmployeeResourcesWhenMachinesAndTeamsAreResources() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Test site").timezone("UTC").active(true).build();
        List<WorkforceRule> rules = new java.util.ArrayList<>();
        for (WorkforceRuleType type : WorkforceRuleType.values()) {
            rules.add(WorkforceRule.builder().type(type).value(8).build());
        }
        Schedule schedule = Schedule.builder().id(80L).site(site).ruleSet(RuleSet.builder().rules(rules).build())
                .startDate(day).endDate(day).engine("cp_sat").maxTimeSeconds(30).seed(0L).build();
        ShiftTemplate shift = ShiftTemplate.builder().id(4L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        Machine machine = Machine.builder().id(6L).site(site).active(true).build();
        MachineShiftRequirement requirement = MachineShiftRequirement.builder().id(8L).machine(machine)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).operatorCount(2).active(true).build();
        Employee first = employee(1L, site, IEnumEmployeeStatus.Types.ACTIVE, "FIRST", day);
        Employee second = employee(2L, site, IEnumEmployeeStatus.Types.ACTIVE, "SECOND", day);
        Team team = Team.builder().id(9L).site(site).active(true).members(List.of(
                new TeamMembership(first, day, null), new TeamMembership(second, day, null))).build();
        List<EmployeeContract> contracts = List.of(
                EmployeeContract.builder().employee(first).active(true).startDate(day).build(),
                EmployeeContract.builder().employee(second).active(true).startDate(day).build());

        PlanningRequest request = builder.build(schedule, List.of(first, second), List.of(),
                List.of(requirement), List.of(team), List.of(), List.of(), List.of(), contracts,
                List.of(), List.of(), List.of()).request();

        List<eu.isygoit.dto.request.Constraint> ruleConstraints = request.constraints().stream()
                .filter(value -> value.id().startsWith("workforce-")
                        && !value.id().equals("workforce-team-membership")
                        && !value.id().equals("workforce-machine-exclusivity")).toList();
        assertFalse(ruleConstraints.isEmpty());
        assertTrue(ruleConstraints.stream().allMatch(value ->
                        "resourceType".equals(value.scope().kind()) && "employee".equals(value.scope().value())),
                "every rule must be scoped to employees, found: " + ruleConstraints.stream()
                        .map(value -> value.id() + "=" + value.scope()).toList());
    }

    // ---------------------------------------------------------------- shift breaks and load metric modes

    private PlanningRequestBuilder.BuildResult buildWithBreakMode(eu.isygoit.enums.BreakLoadMode mode,
                                                                   int legacyPause, ShiftBreak... breaks) {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Test site").timezone("UTC").active(true).build();
        RuleSet ruleSet = RuleSet.builder().rules(List.of(
                WorkforceRule.builder().type(WorkforceRuleType.H06_MAX_WEEKLY_HOURS).value(40).build())).build();
        Schedule schedule = Schedule.builder().id(80L).site(site).ruleSet(ruleSet).startDate(day).endDate(day)
                .engine("cp_sat").maxTimeSeconds(30).seed(0L).breakLoadMode(mode).build();
        ShiftTemplate shift = ShiftTemplate.builder().id(4L).site(site).name("Day")
                .startTime(LocalTime.of(6, 0)).endTime(LocalTime.of(14, 0)).pauseMinutes(legacyPause)
                .breaks(List.of(breaks)).active(true).build();
        Position position = Position.builder().id(3L).site(site).build();
        CoverageRequirement requirement = CoverageRequirement.builder().id(5L).site(site).position(position)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).minimum(1).target(1).maximum(1)
                .active(true).build();
        Employee employee = employee(1L, site, IEnumEmployeeStatus.Types.ACTIVE, "FIRST", day);
        EmployeeContract contract = EmployeeContract.builder().employee(employee).active(true).startDate(day).build();
        return build(schedule, List.of(employee), List.of(requirement), List.of(contract));
    }

    private String weeklyMetric(PlanningRequestBuilder.BuildResult result) {
        return result.request().constraints().stream()
                .filter(value -> value.id().equals("workforce-h06_max_weekly_hours")).findFirst().orElseThrow()
                .params().get("metric").toString();
    }

    private ShiftBreak slot(int hour, int minute, int toHour, int toMinute) {
        return new ShiftBreak(LocalTime.of(hour, minute), LocalTime.of(toHour, toMinute));
    }

    @Test
    void ignoreModeKeepsTheHistoricRequestAndWarnsThatPausesAreNotModelled() {
        PlanningRequestBuilder.BuildResult result = buildWithBreakMode(eu.isygoit.enums.BreakLoadMode.IGNORE, 30);

        assertTrue(result.request().tasks().get(0).breaks().isEmpty());
        assertEquals("TICKS", weeklyMetric(result));
        assertTrue(result.warnings().stream().anyMatch(value -> value.startsWith("SHIFT_PAUSE_NOT_MODELED")));
    }

    @Test
    void netDurationModeSendsTheScheduledBreaksAndUsesTheNetTicksMetric() {
        PlanningRequestBuilder.BuildResult result = buildWithBreakMode(eu.isygoit.enums.BreakLoadMode.NET_DURATION,
                30, slot(10, 0, 10, 15), slot(12, 0, 12, 15));

        assertEquals(List.of(new eu.isygoit.dto.request.TaskBreak(240, 15),
                new eu.isygoit.dto.request.TaskBreak(360, 15)), result.request().tasks().get(0).breaks());
        assertEquals("NET_TICKS", weeklyMetric(result));
        assertTrue(result.warnings().stream().noneMatch(value -> value.startsWith("SHIFT_PAUSE_NOT_MODELED")));
    }

    @Test
    void splitModeUsesTheSplitMetric() {
        PlanningRequestBuilder.BuildResult result = buildWithBreakMode(
                eu.isygoit.enums.BreakLoadMode.SPLIT_BY_PERIOD, 30, slot(10, 0, 10, 30));

        assertEquals("NET_TICKS_SPLIT", weeklyMetric(result));
        assertEquals(1, result.request().tasks().get(0).breaks().size());
    }

    @Test
    void aLegacyPauseDurationIsModelledAsOneCentredBreakWhenBreaksAreModelled() {
        PlanningRequestBuilder.BuildResult result = buildWithBreakMode(eu.isygoit.enums.BreakLoadMode.NET_DURATION, 30);

        assertEquals(List.of(new eu.isygoit.dto.request.TaskBreak(225, 30)),
                result.request().tasks().get(0).breaks());
    }
}
