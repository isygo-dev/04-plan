package eu.isygoit.service.impl;

import eu.isygoit.enums.BreakCoveragePolicy;
import eu.isygoit.enums.BreakLoadMode;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.model.RuleSet;
import eu.isygoit.model.Schedule;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The break settings are configured on the rule set (the planning configuration) and become the defaults of every
 * schedule created with it; the schedule options can still override them.
 */
class RuleSetBreakSettingsTest {

    @Test
    void aNewRuleSetKeepsTheHistoricBehaviourByDefault() {
        RuleSet ruleSet = RuleSet.builder().build();

        assertEquals(BreakLoadMode.IGNORE, ruleSet.getBreakLoadMode());
        assertEquals(BreakCoveragePolicy.MACHINE_STOPS, ruleSet.getBreakCoveragePolicy());
        assertEquals(30, ruleSet.getBreakStaggerWindowMinutes());
        assertEquals(50, ruleSet.getBreakMinPresentPercent());
    }

    @Test
    void missingSettingsAreFilledWithTheDefaults() {
        RuleSet ruleSet = RuleSet.builder().breakLoadMode(null).breakCoveragePolicy(null)
                .breakStaggerWindowMinutes(null).breakMinPresentPercent(null).build();

        RuleSetService.applyBreakDefaults(ruleSet);

        assertEquals(BreakLoadMode.IGNORE, ruleSet.getBreakLoadMode());
        assertEquals(BreakCoveragePolicy.MACHINE_STOPS, ruleSet.getBreakCoveragePolicy());
        assertEquals(30, ruleSet.getBreakStaggerWindowMinutes());
        assertEquals(50, ruleSet.getBreakMinPresentPercent());
    }

    @Test
    void outOfRangeSettingsAreRejected() {
        assertThrows(BadRequestException.class, () -> RuleSetService.validateBreakSettings(
                RuleSet.builder().breakStaggerWindowMinutes(181).build()));
        assertThrows(BadRequestException.class, () -> RuleSetService.validateBreakSettings(
                RuleSet.builder().breakStaggerWindowMinutes(-1).build()));
        assertThrows(BadRequestException.class, () -> RuleSetService.validateBreakSettings(
                RuleSet.builder().breakMinPresentPercent(101).build()));
        RuleSetService.validateBreakSettings(RuleSet.builder().breakStaggerWindowMinutes(180)
                .breakMinPresentPercent(0).build());
    }

    @Test
    void aScheduleStartsWithTheBreakSettingsOfItsRuleSet() {
        RuleSet ruleSet = RuleSet.builder().breakLoadMode(BreakLoadMode.SPLIT_BY_PERIOD)
                .breakCoveragePolicy(BreakCoveragePolicy.STAGGER).breakStaggerWindowMinutes(45)
                .breakMinPresentPercent(75).build();
        Schedule schedule = Schedule.builder().build();

        ScheduleService.applyRuleSetBreakDefaults(schedule, ruleSet);

        assertEquals(BreakLoadMode.SPLIT_BY_PERIOD, schedule.getBreakLoadMode());
        assertEquals(BreakCoveragePolicy.STAGGER, schedule.getBreakCoveragePolicy());
        assertEquals(45, schedule.getBreakStaggerWindowMinutes());
        assertEquals(75, schedule.getBreakMinPresentPercent());
    }

    @Test
    void aRuleSetWithoutSettingsLeavesTheScheduleDefaultsUntouched() {
        RuleSet ruleSet = RuleSet.builder().breakLoadMode(null).breakCoveragePolicy(null)
                .breakStaggerWindowMinutes(null).breakMinPresentPercent(null).build();
        Schedule schedule = Schedule.builder().build();

        ScheduleService.applyRuleSetBreakDefaults(schedule, ruleSet);

        assertEquals(BreakLoadMode.IGNORE, schedule.getBreakLoadMode());
        assertEquals(30, schedule.getBreakStaggerWindowMinutes());
    }
}
