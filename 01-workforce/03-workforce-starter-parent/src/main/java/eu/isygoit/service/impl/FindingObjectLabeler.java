package eu.isygoit.service.impl;

import java.util.Map;

/**
 * Builds the readable "id – name" label of the object a schedule finding refers to. Identifiers may carry a
 * date suffix ({@code 70:2026-09-07}, emitted by the planning-input warnings); the date is kept after the name.
 */
final class FindingObjectLabeler {

    record Catalog(Map<Long, String> machineRequirements, Map<Long, String> coverageRequirements,
                   Map<Long, String> employees, Map<Long, String> machines, Map<Long, String> contracts,
                   Map<Long, String> assignments, Map<Long, String> schedules,
                   Map<Long, String> productionLines, Map<Long, String> productionOrders) {
        Catalog(Map<Long, String> machineRequirements, Map<Long, String> coverageRequirements,
                Map<Long, String> employees, Map<Long, String> machines, Map<Long, String> contracts,
                Map<Long, String> assignments, Map<Long, String> schedules) {
            this(machineRequirements, coverageRequirements, employees, machines, contracts, assignments, schedules,
                    Map.of(), Map.of());
        }
    }

    private FindingObjectLabeler() {
    }

    static String label(String objectType, String objectId, Catalog catalog) {
        if (objectId == null) {
            return null;
        }
        String[] parts = objectId.split(":", 2);
        Long id = parseId(parts[0]);
        String name = id == null || objectType == null ? null : names(objectType, catalog).get(id);
        if (name == null || name.isBlank()) {
            return objectId;
        }
        return parts[0] + " – " + name + (parts.length > 1 && !parts[1].isBlank() ? " (" + parts[1] + ")" : "");
    }

    private static Map<Long, String> names(String objectType, Catalog catalog) {
        return switch (objectType) {
            case "MachineShiftRequirement" -> catalog.machineRequirements();
            case "CoverageRequirement" -> catalog.coverageRequirements();
            case "Employee" -> catalog.employees();
            case "Machine" -> catalog.machines();
            case "EmployeeContract" -> catalog.contracts();
            case "ScheduleAssignment" -> catalog.assignments();
            case "Schedule" -> catalog.schedules();
            case "ProductionLine" -> catalog.productionLines();
            case "ProductionOrder" -> catalog.productionOrders();
            default -> Map.of();
        };
    }

    private static Long parseId(String text) {
        try {
            return Long.valueOf(text.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
