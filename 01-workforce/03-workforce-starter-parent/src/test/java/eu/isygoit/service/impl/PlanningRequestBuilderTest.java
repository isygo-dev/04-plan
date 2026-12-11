package eu.isygoit.service.impl;

import eu.isygoit.enums.CoverageDayType;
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
                        && Integer.valueOf(1200).equals(value.params().get("min"))
                        && Integer.valueOf(2400).equals(value.params().get("max"))));
    }

    private PlanningRequestBuilder.BuildResult build(Schedule schedule, List<Employee> employees,
                                                      List<CoverageRequirement> requirements,
                                                      List<EmployeeContract> contracts) {
        return builder.build(schedule, employees, requirements, List.of(), List.of(), List.of(), contracts,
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
}
