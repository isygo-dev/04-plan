package eu.isygoit.ui.plan.workforce.views.schedules;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class ScheduleProductionFilterState {

    record Filters(Long projectId, Long lineId, Long machineId, LocalDate fromDate, LocalDate toDate) {
        boolean includes(LocalDate date) {
            return date != null && (fromDate == null || !date.isBefore(fromDate))
                    && (toDate == null || !date.isAfter(toDate));
        }
    }

    private final List<Consumer<Filters>> listeners = new ArrayList<>();
    private Filters filters;

    ScheduleProductionFilterState(Filters initial) {
        filters = initial == null ? new Filters(null, null, null, null, null) : initial;
    }

    Filters get() {
        return filters;
    }

    void set(Filters value) {
        filters = value == null ? new Filters(null, null, null, null, null) : value;
        listeners.forEach(listener -> listener.accept(filters));
    }

    void addListener(Consumer<Filters> listener) {
        listeners.add(listener);
    }
}
