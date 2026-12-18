package eu.isygoit.service.impl;

import eu.isygoit.model.ShiftBreak;
import eu.isygoit.model.ShiftBreakRules;
import eu.isygoit.model.ShiftTemplate;
import eu.isygoit.enums.ShiftCategory;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ShiftBreakRulesTest {

    private ShiftTemplate shift(String start, String end, int legacyPause, ShiftBreak... breaks) {
        return ShiftTemplate.builder().category(ShiftCategory.DAY).startTime(LocalTime.parse(start))
                .endTime(LocalTime.parse(end)).pauseMinutes(legacyPause).breaks(List.of(breaks)).build();
    }

    private ShiftBreak slot(String start, String end) {
        return new ShiftBreak(LocalTime.parse(start), LocalTime.parse(end));
    }

    @Test
    void pauseIsTheSumOfTheScheduledBreaks() {
        ShiftTemplate shift = shift("06:00", "14:00", 0, slot("10:00", "10:15"), slot("12:00", "12:30"));

        assertEquals(45, ShiftBreakRules.resolvePauseMinutes(shift));
    }

    @Test
    void withoutBreaksTheLegacyPauseDurationIsKept() {
        assertEquals(30, ShiftBreakRules.resolvePauseMinutes(shift("06:00", "14:00", 30)));
    }

    @Test
    void acceptsBreaksAfterMidnightOnAnOvernightShift() {
        ShiftTemplate shift = shift("22:00", "06:00", 0, slot("23:30", "23:45"), slot("01:00", "01:30"));

        assertEquals(45, ShiftBreakRules.resolvePauseMinutes(shift));
    }

    @Test
    void rejectsABreakOutsideTheShift() {
        assertThrows(IllegalArgumentException.class, () -> ShiftBreakRules.resolvePauseMinutes(
                shift("06:00", "14:00", 0, slot("14:00", "14:15"))));
        assertThrows(IllegalArgumentException.class, () -> ShiftBreakRules.resolvePauseMinutes(
                shift("06:00", "14:00", 0, slot("05:30", "06:15"))));
        assertThrows(IllegalArgumentException.class, () -> ShiftBreakRules.resolvePauseMinutes(
                shift("22:00", "06:00", 0, slot("07:00", "07:15"))));
    }

    @Test
    void rejectsEmptyOverlappingOrOverlongBreaks() {
        assertThrows(IllegalArgumentException.class, () -> ShiftBreakRules.resolvePauseMinutes(
                shift("06:00", "14:00", 0, slot("10:00", "10:00"))));
        assertThrows(IllegalArgumentException.class, () -> ShiftBreakRules.resolvePauseMinutes(
                shift("06:00", "14:00", 0, slot("10:00", "10:30"), slot("10:15", "10:45"))));
        assertThrows(IllegalArgumentException.class, () -> ShiftBreakRules.resolvePauseMinutes(
                shift("06:00", "08:00", 0, slot("06:00", "07:00"), slot("07:00", "08:00"))));
    }

    @Test
    void breaksAreReturnedInShiftOrder() {
        ShiftTemplate shift = shift("22:00", "06:00", 0, slot("01:00", "01:30"), slot("23:30", "23:45"));

        assertEquals(List.of(slot("23:30", "23:45"), slot("01:00", "01:30")), ShiftBreakRules.sorted(shift));
    }

    @Test
    void spansGiveTheOffsetFromTheShiftStartAndTheDurationOfEachBreak() {
        ShiftTemplate shift = shift("22:00", "06:00", 0, slot("01:00", "01:30"), slot("23:30", "23:45"));

        assertEquals(List.of(new ShiftBreakRules.Span(90, 15), new ShiftBreakRules.Span(180, 30)),
                ShiftBreakRules.spans(shift));
    }

    @Test
    void effectiveSpansUseTheScheduledBreaksWhenThereAreSome() {
        ShiftTemplate shift = shift("06:00", "14:00", 45, slot("10:00", "10:15"));

        assertEquals(List.of(new ShiftBreakRules.Span(240, 15)), ShiftBreakRules.effectiveSpans(shift));
    }

    @Test
    void aLegacyPauseDurationBecomesOneBreakCentredInTheShift() {
        // 8h shift, 30 min pause: the break starts 225 minutes after the shift start.
        assertEquals(List.of(new ShiftBreakRules.Span(225, 30)),
                ShiftBreakRules.effectiveSpans(shift("06:00", "14:00", 30)));
    }

    @Test
    void aShiftWithoutAnyPauseHasNoEffectiveBreak() {
        assertEquals(List.of(), ShiftBreakRules.effectiveSpans(shift("06:00", "14:00", 0)));
    }
}
