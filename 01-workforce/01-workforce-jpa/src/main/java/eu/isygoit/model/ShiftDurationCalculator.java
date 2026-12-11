package eu.isygoit.model;

import java.time.Duration;
import java.time.LocalTime;

public final class ShiftDurationCalculator {
    private ShiftDurationCalculator() {
    }

    public static int netMinutes(LocalTime start, LocalTime end, Integer pauseMinutes) {
        if (start == null || end == null) {
            throw new IllegalArgumentException("Shift start and end times are required.");
        }
        int grossMinutes = (int) Duration.between(start, end).toMinutes();
        if (grossMinutes <= 0) {
            grossMinutes += 24 * 60;
        }
        int pause = pauseMinutes == null ? 0 : pauseMinutes;
        if (pause < 0 || pause >= grossMinutes) {
            throw new IllegalArgumentException("Pause must be non-negative and shorter than the shift.");
        }
        return grossMinutes - pause;
    }
}
