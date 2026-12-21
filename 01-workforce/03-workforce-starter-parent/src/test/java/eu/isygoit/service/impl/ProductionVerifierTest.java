package eu.isygoit.service.impl;

import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.model.Machine;
import eu.isygoit.model.MachineShiftRequirement;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleAssignment;
import eu.isygoit.model.ScheduleLineRun;
import eu.isygoit.model.ShiftTemplate;
import eu.isygoit.model.Site;
import eu.isygoit.remote.aps.ApsLineDependency;
import eu.isygoit.remote.aps.ApsLineDependencyType;
import eu.isygoit.remote.aps.ApsLineMachineNeed;
import eu.isygoit.remote.aps.ApsLineNeedMachine;
import eu.isygoit.remote.aps.ApsProductionLine;
import eu.isygoit.remote.aps.ApsProductionModel;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductionVerifierTest {

    private final ProductionVerifier verifier = new ProductionVerifier();

    @Test
    void reportsMissingUpstreamRunForSimultaneousDependency() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        ShiftTemplate shift = shift();
        Schedule schedule = schedule(day);
        ApsProductionLine downstream = line(2L, "press", 1, 60L);
        downstream.setDependencies(List.of(dependency(1L, ApsLineDependencyType.SIMULTANEOUS, null)));

        List<ScheduleLineRun> runs = List.of(run(schedule, 2L, day, shift));
        ApsProductionModel model = model(List.of(line(1L, null, 0, null), downstream));
        List<ScheduleVerifier.Violation> violations = verifyThroughScheduleVerifier(schedule, List.of(), runs,
                model, List.of());

        assertTrue(violations.stream().anyMatch(value ->
                value.code().equals("LINE_DEPENDENCY_VIOLATED") && value.objectId().equals("2")));
    }

    @Test
    void reportsOverlappingRunsBeyondMachineCapacity() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        ShiftTemplate shift = shift();
        Schedule schedule = schedule(day);
        Machine machine = Machine.builder().id(60L).site(Site.builder().id(10L).build())
                .capacity(1).active(true).build();
        MachineShiftRequirement requirement = requirement(machine, shift, 1);
        ApsProductionLine firstLine = line(1L, "press", 1, 60L);
        ApsProductionLine secondLine = line(2L, "press", 1, 60L);
        List<ScheduleLineRun> runs = List.of(run(schedule, 1L, day, shift), run(schedule, 2L, day, shift));
        List<ScheduleAssignment> assignments = List.of(
                operatorAssignment(schedule, 1L, day, shift, machine),
                operatorAssignment(schedule, 2L, day, shift, machine));

        List<ScheduleVerifier.Violation> violations = verifier.verify(schedule, assignments, runs,
                model(List.of(firstLine, secondLine)), List.of(requirement), List.of());

        assertTrue(violations.stream().anyMatch(value -> value.code().equals("MACHINE_CAPACITY_EXCEEDED")
                && value.objectId().equals("60")));
    }

    @Test
    void reportsRunWithMissingOperator() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        ShiftTemplate shift = shift();
        Schedule schedule = schedule(day);
        Machine machine = Machine.builder().id(60L).capacity(1).active(true).build();
        ApsProductionLine line = line(1L, "press", 2, 60L);

        List<ScheduleVerifier.Violation> violations = verifier.verify(schedule, List.of(),
                List.of(run(schedule, 1L, day, shift)), model(List.of(line)),
                List.of(requirement(machine, shift, 1)), List.of());

        assertTrue(violations.stream().anyMatch(value ->
                value.code().equals("RUN_UNDERSTAFFED")
                        && value.objectId().equals(ProductionTaskIds.runId(1L, day, shift.getId()))));
    }

    @Test
    void ignoresClassicCoverageForMachinesManagedByProduction() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        ShiftTemplate shift = shift();
        Schedule schedule = schedule(day);
        Machine machine = Machine.builder().id(60L).site(Site.builder().id(10L).build())
                .capacity(1).active(true).build();

        List<ScheduleVerifier.Violation> violations = verifyThroughScheduleVerifier(schedule, List.of(), List.of(),
                model(List.of()), List.of(requirement(machine, shift, 1)));

        assertFalse(violations.stream().anyMatch(value -> value.code().equals("MACHINE_COVERAGE_NOT_MET")));
    }

    private Schedule schedule(LocalDate day) {
        return Schedule.builder().id(20L).site(Site.builder().id(10L).timezone("UTC").build())
                .startDate(day).endDate(day).includeProduction(true).productionMachineIds(java.util.Set.of(60L))
                .build();
    }

    private ShiftTemplate shift() {
        return ShiftTemplate.builder().id(50L).site(Site.builder().id(10L).build()).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).active(true).build();
    }

    private MachineShiftRequirement requirement(Machine machine, ShiftTemplate shift, int operators) {
        return MachineShiftRequirement.builder().id(70L).machine(machine).shiftTemplate(shift)
                .dayType(CoverageDayType.EVERY_DAY).operatorCount(operators).active(true).build();
    }

    private ApsProductionLine line(Long id, String needLabel, int machineCount, Long machineId) {
        ApsProductionLine line = new ApsProductionLine();
        line.setId(id);
        line.setSiteId(10L);
        line.setActive(true);
        if (needLabel != null) {
            ApsLineMachineNeed need = new ApsLineMachineNeed();
            need.setLabel(needLabel);
            need.setMachineCount(machineCount);
            line.setMachineNeeds(List.of(need));
            ApsLineNeedMachine compatible = new ApsLineNeedMachine();
            compatible.setNeedLabel(needLabel);
            compatible.setMachineId(machineId);
            line.setNeedMachines(List.of(compatible));
        }
        return line;
    }

    private ApsLineDependency dependency(Long upstreamId, ApsLineDependencyType type, Integer offset) {
        ApsLineDependency dependency = new ApsLineDependency();
        dependency.setUpstreamLineId(upstreamId);
        dependency.setType(type);
        dependency.setShiftOffset(offset);
        return dependency;
    }

    private ApsProductionModel model(List<ApsProductionLine> lines) {
        ApsProductionModel model = new ApsProductionModel();
        model.setSiteId(10L);
        model.setLines(lines);
        return model;
    }

    private ScheduleLineRun run(Schedule schedule, Long lineId, LocalDate day, ShiftTemplate shift) {
        return ScheduleLineRun.builder().schedule(schedule).lineId(lineId).workDate(day).shiftTemplate(shift)
                .sourceTaskId(ProductionTaskIds.runId(lineId, day, shift.getId())).build();
    }

    private ScheduleAssignment operatorAssignment(Schedule schedule, Long lineId, LocalDate day,
                                                  ShiftTemplate shift, Machine machine) {
        return ScheduleAssignment.builder().schedule(schedule).machine(machine).workDate(day).shiftTemplate(shift)
                .startAt(Instant.parse(day + "T08:00:00Z")).endAt(Instant.parse(day + "T16:00:00Z"))
                .sourceTaskId(ProductionTaskIds.operatorId(lineId, 1, day, shift.getId(), 0)).build();
    }

    private List<ScheduleVerifier.Violation> verifyThroughScheduleVerifier(
            Schedule schedule, List<ScheduleAssignment> assignments, List<ScheduleLineRun> runs,
            ApsProductionModel model, List<MachineShiftRequirement> requirements) {
        return new ScheduleVerifier().verify(schedule, assignments, List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), requirements, List.of(), model, runs);
    }
}
