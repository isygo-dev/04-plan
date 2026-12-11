package eu.isygoit.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import eu.isygoit.dto.data.ScheduleAssignmentDto;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.SchedulePublicationDto;
import eu.isygoit.dto.data.SchedulePublishRequest;
import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.RuleSet;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleAssignment;
import eu.isygoit.model.SchedulePublication;
import eu.isygoit.model.SchedulePublicationNotification;
import eu.isygoit.model.Employee;
import eu.isygoit.repository.RuleSetRepository;
import eu.isygoit.repository.EmployeeRepository;
import eu.isygoit.repository.SchedulePublicationNotificationRepository;
import eu.isygoit.repository.ScheduleAssignmentRepository;
import eu.isygoit.repository.SchedulePublicationRepository;
import eu.isygoit.repository.ScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class SchedulePublicationService {

    private static final TypeReference<List<SnapshotAssignment>> SNAPSHOT_TYPE = new TypeReference<>() {
    };

    private final ScheduleRepository schedules;
    private final ScheduleAssignmentRepository assignments;
    private final SchedulePublicationRepository publications;
    private final SchedulePublicationNotificationRepository notifications;
    private final EmployeeRepository employees;
    private final RuleSetRepository ruleSets;
    private final ScheduleService scheduleService;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    public SchedulePublicationDto publish(String tenant, Long scheduleId, SchedulePublishRequest request) {
        ScheduleDto current = scheduleService.get(tenant, scheduleId);
        if (current.status() != ScheduleStatus.GENERATED && current.status() != ScheduleStatus.VALIDATED) {
            throw new BadRequestException("Only a generated schedule can be published.");
        }
        current = scheduleService.validate(tenant, scheduleId);
        if (current.status() != ScheduleStatus.VALIDATED) {
            throw new BadRequestException("A schedule with blocking findings cannot be published.");
        }

        Schedule schedule = schedules.findForUpdate(tenant, scheduleId)
                .orElseThrow(() -> new ObjectNotFoundException("Schedule not found."));
        current = scheduleService.validate(tenant, scheduleId);
        if (schedule.getStatus() != ScheduleStatus.VALIDATED) {
            throw new BadRequestException("The schedule changed while it was being published.");
        }
        List<SnapshotAssignment> snapshot = snapshot(tenant, scheduleId, current);
        SchedulePublication previous = publications
                .findFirstByTenantIgnoreCaseAndScheduleIdOrderByVersionDesc(tenant, scheduleId).orElse(null);
        List<SnapshotAssignment> previousSnapshot = previous == null ? List.of() : readSnapshot(previous);
        Diff diff = compare(previousSnapshot, snapshot);

        SchedulePublication publication = SchedulePublication.builder()
                .tenant(tenant)
                .schedule(schedule)
                .version(previous == null ? 1 : Math.incrementExact(previous.getVersion()))
                .comment(request == null ? null : normalizeComment(request.comment()))
                .publishedAt(Instant.now())
                .ruleSetVersion(schedule.getRuleSet().getVersion())
                .snapshotJson(writeSnapshot(snapshot))
                .build();
        publication = publications.save(publication);
        createNotifications(tenant, publication, previousSnapshot, snapshot);

        RuleSet ruleSet = schedule.getRuleSet();
        ruleSet.setLocked(true);
        ruleSets.save(ruleSet);
        schedule.setStatus(ScheduleStatus.PUBLISHED);
        schedules.save(schedule);
        return toDto(publication, snapshot, diff);
    }

    @Transactional(readOnly = true)
    public List<SchedulePublicationDto> history(String tenant, Long scheduleId) {
        schedules.findByTenantIgnoreCaseAndId(tenant, scheduleId)
                .orElseThrow(() -> new ObjectNotFoundException("Schedule not found."));
        List<SchedulePublication> history = publications
                .findByTenantIgnoreCaseAndScheduleIdOrderByVersionAsc(tenant, scheduleId);
        List<SchedulePublicationDto> result = new java.util.ArrayList<>();
        List<SnapshotAssignment> previous = List.of();
        for (SchedulePublication publication : history) {
            List<SnapshotAssignment> current = readSnapshot(publication);
            result.add(toDto(publication, current, compare(previous, current)));
            previous = current;
        }
        return List.copyOf(result);
    }

    public ScheduleDto reopenForRevision(String tenant, Long scheduleId) {
        Schedule schedule = schedules.findForUpdate(tenant, scheduleId)
                .orElseThrow(() -> new ObjectNotFoundException("Schedule not found."));
        if (schedule.getStatus() != ScheduleStatus.PUBLISHED) {
            throw new BadRequestException("Only a published schedule can be reopened for revision.");
        }
        schedule.setStatus(ScheduleStatus.GENERATED);
        schedules.save(schedule);
        return scheduleService.get(tenant, scheduleId);
    }

    @Transactional(readOnly = true)
    public List<eu.isygoit.dto.data.SchedulePublicationNotificationDto> myNotifications(
            String tenant, String username) {
        Employee employee = employeeForUsername(tenant, username);
        if (employee == null) {
            return List.of();
        }
        return notifications.findByTenantIgnoreCaseAndEmployeeIdOrderByCreatedAtDesc(tenant, employee.getId())
                .stream().map(value -> new eu.isygoit.dto.data.SchedulePublicationNotificationDto(
                        value.getId(), value.getPublication().getSchedule().getId(),
                        value.getPublication().getSchedule().getCode(), value.getPublication().getVersion(),
                        value.getMessage(), value.getCreatedAt(), value.getReadAt()))
                .toList();
    }

    public void markMyNotificationRead(String tenant, String username, Long notificationId) {
        Employee employee = employeeForUsername(tenant, username);
        if (employee == null) {
            throw new ObjectNotFoundException("Employee identity not found.");
        }
        SchedulePublicationNotification notification = notifications
                .findByTenantIgnoreCaseAndEmployeeIdAndId(tenant, employee.getId(), notificationId)
                .orElseThrow(() -> new ObjectNotFoundException("Publication notification not found."));
        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now());
            notifications.save(notification);
        }
    }

    private List<SnapshotAssignment> snapshot(String tenant, Long scheduleId, ScheduleDto schedule) {
        Map<Long, ScheduleAssignmentDto> dtoById = schedule.assignments().stream()
                .filter(value -> value.id() != null)
                .collect(Collectors.toMap(ScheduleAssignmentDto::id, value -> value));
        return assignments.findByTenantIgnoreCaseAndScheduleId(tenant, scheduleId).stream()
                .map(value -> new SnapshotAssignment(value.getSourceTaskId(), dtoById.get(value.getId())))
                .filter(value -> value.assignment() != null)
                .toList();
    }

    private void createNotifications(String tenant, SchedulePublication publication,
                                     List<SnapshotAssignment> previous, List<SnapshotAssignment> current) {
        Map<String, ScheduleAssignmentDto> before = byTask(previous);
        Map<String, ScheduleAssignmentDto> after = byTask(current);
        java.util.Set<Long> changedEmployees = new java.util.HashSet<>();
        java.util.Set<String> taskIds = new java.util.HashSet<>(before.keySet());
        taskIds.addAll(after.keySet());
        int changedAssignmentCount = 0;
        for (String taskId : taskIds) {
            ScheduleAssignmentDto oldAssignment = before.get(taskId);
            ScheduleAssignmentDto newAssignment = after.get(taskId);
            if (!Objects.equals(oldAssignment, newAssignment)) {
                changedAssignmentCount++;
                if (oldAssignment != null) {
                    changedEmployees.add(oldAssignment.employeeId());
                }
                if (newAssignment != null) {
                    changedEmployees.add(newAssignment.employeeId());
                }
            }
        }
        List<Employee> affectedEmployees = employees.findByTenantIgnoreCase(tenant).stream()
                .filter(employee -> changedEmployees.contains(employee.getId()))
                .toList();
        List<SchedulePublicationNotification> messages = (List<SchedulePublicationNotification>) affectedEmployees.stream()
                .map(employee -> SchedulePublicationNotification.builder()
                        .tenant(tenant)
                        .publication(publication)
                        .employee(employee)
                        .message("SCHEDULE_PUBLISHED")
                        .createdAt(publication.getPublishedAt())
                        .build())
                .toList();
        notifications.saveAll(messages);

        List<SchedulePublicationEmailRequestedEvent.Recipient> recipients = affectedEmployees.stream()
                .filter(employee -> employee.getEmail() != null && !employee.getEmail().isBlank())
                .map(employee -> new SchedulePublicationEmailRequestedEvent.Recipient(
                        employee.getEmail(),
                        java.util.stream.Stream.of(employee.getFirstName(), employee.getLastName())
                                .filter(value -> value != null && !value.isBlank())
                                .collect(Collectors.joining(" "))))
                .toList();
        if (!recipients.isEmpty()) {
            Schedule schedule = publication.getSchedule();
            eventPublisher.publishEvent(new SchedulePublicationEmailRequestedEvent(
                    tenant, schedule.getCode(), schedule.getStartDate(), schedule.getEndDate(),
                    publication.getVersion(), changedAssignmentCount, recipients));
        }
    }

    private Employee employeeForUsername(String tenant, String username) {
        if (username == null || username.isBlank() || "anonymousUser".equalsIgnoreCase(username)) {
            throw new BadRequestException("A signed-in employee identity is required.");
        }
        return employees.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> value.getEmail() != null && value.getEmail().equalsIgnoreCase(username.trim()))
                .findFirst().orElse(null);
    }

    private String writeSnapshot(List<SnapshotAssignment> snapshot) {
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize the schedule publication snapshot.", exception);
        }
    }

    private List<SnapshotAssignment> readSnapshot(SchedulePublication publication) {
        try {
            return objectMapper.readValue(publication.getSnapshotJson(), SNAPSHOT_TYPE);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored schedule publication snapshot is invalid.", exception);
        }
    }

    private SchedulePublicationDto toDto(SchedulePublication publication, List<SnapshotAssignment> snapshot,
                                         Diff diff) {
        return new SchedulePublicationDto(publication.getId(), publication.getVersion(), publication.getComment(),
                publication.getPublishedAt(), publication.getRuleSetVersion(), snapshot.size(),
                diff.added(), diff.removed(), diff.changed(),
                snapshot.stream().map(SnapshotAssignment::assignment).toList());
    }

    private Diff compare(List<SnapshotAssignment> previous, List<SnapshotAssignment> current) {
        Map<String, ScheduleAssignmentDto> before = byTask(previous);
        Map<String, ScheduleAssignmentDto> after = byTask(current);
        int added = (int) after.keySet().stream().filter(key -> !before.containsKey(key)).count();
        int removed = (int) before.keySet().stream().filter(key -> !after.containsKey(key)).count();
        int changed = (int) before.keySet().stream().filter(after::containsKey)
                .filter(key -> !Objects.equals(before.get(key), after.get(key))).count();
        return new Diff(added, removed, changed);
    }

    private Map<String, ScheduleAssignmentDto> byTask(List<SnapshotAssignment> assignments) {
        Map<String, ScheduleAssignmentDto> result = new HashMap<>();
        for (SnapshotAssignment assignment : assignments) {
            String key = assignment.taskId() == null
                    ? "assignment-" + assignment.assignment().id() : assignment.taskId();
            result.put(key, assignment.assignment());
        }
        return result;
    }

    private String normalizeComment(String comment) {
        if (comment == null) {
            return null;
        }
        String normalized = comment.trim();
        if (normalized.length() > 1000) {
            throw new BadRequestException("The publication comment cannot exceed 1000 characters.");
        }
        return normalized.isEmpty() ? null : normalized;
    }

    private record SnapshotAssignment(String taskId, ScheduleAssignmentDto assignment) {
    }

    private record Diff(int added, int removed, int changed) {
    }
}
