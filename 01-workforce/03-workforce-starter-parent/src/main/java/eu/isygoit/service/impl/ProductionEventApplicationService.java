package eu.isygoit.service.impl;

import eu.isygoit.enums.AvailabilityKind;
import eu.isygoit.enums.ProductionEventStatus;
import eu.isygoit.enums.ProductionOrderStatus;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.EmployeeAvailabilityBlock;
import eu.isygoit.model.Employee;
import eu.isygoit.model.ProductionEvent;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.Team;
import eu.isygoit.model.TeamMembership;
import eu.isygoit.remote.aps.ApsProductionOrderFeignService;
import eu.isygoit.service.impl.EmployeeAvailabilityBlockService;
import eu.isygoit.repository.ProductionEventRepository;
import eu.isygoit.repository.EmployeeRepository;
import eu.isygoit.repository.ScheduleRepository;
import eu.isygoit.repository.TeamRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.ProjectDto;
import eu.isygoit.dto.data.ProductionModelDto;
import eu.isygoit.dto.data.ProductionOrderDto;
import eu.isygoit.enums.ProductionPriority;

@Slf4j
@Service
@Transactional
public class ProductionEventApplicationService {

    private final ProductionEventRepository events;
    private final ScheduleRepository schedules;
    private final EmployeeRepository employees;
    private final TeamRepository teams;
    private final EmployeeAvailabilityBlockService availabilityBlocks;
    private final ProductionModelClient productionModelClient;
    private final ApsProductionOrderFeignService aps;
    private final ScheduleService scheduleService;

    public ProductionEventApplicationService(ProductionEventRepository events, ScheduleRepository schedules,
                                             EmployeeRepository employees, TeamRepository teams,
                                             EmployeeAvailabilityBlockService availabilityBlocks,
                                             ProductionModelClient productionModelClient,
                                             ApsProductionOrderFeignService aps, ScheduleService scheduleService) {
        this.events = events;
        this.schedules = schedules;
        this.employees = employees;
        this.teams = teams;
        this.availabilityBlocks = availabilityBlocks;
        this.productionModelClient = productionModelClient;
        this.aps = aps;
        this.scheduleService = scheduleService;
    }

    public ProductionEvent apply(String tenant, Long id) {
        ProductionEvent event = events.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Production event not found."));
        if (event.getStatus() == ProductionEventStatus.APPLIED) {
            return event;
        }
        if (event.getStatus() != ProductionEventStatus.REPORTED) {
            throw new BadRequestException("Only a reported production event can be applied.");
        }
        Schedule schedule = schedules.findByTenantIgnoreCaseAndId(tenant, event.getSchedule().getId())
                .orElseThrow(() -> new ObjectNotFoundException("Schedule not found."));
        applyEffect(tenant, schedule, event);
        event.setStatus(ProductionEventStatus.APPLIED);
        event.setAppliedAt(LocalDateTime.now(ZoneId.of(schedule.getSite().getTimezone())));
        events.save(event);
        LocalDate reoptimizationStart = reoptimizationStart(schedule, event);
        scheduleService.reoptimizeFromProductionEvent(tenant, schedule.getId(),
                new eu.isygoit.dto.data.ScheduleReoptimizationRequest(
                        reoptimizationStart, schedule.getEndDate(), null));
        log.info("Applied production event {} to schedule {}", event.getId(), schedule.getId());
        return event;
    }

    private void applyEffect(String tenant, Schedule schedule, ProductionEvent event) {
        switch (event.getType()) {
            case EMPLOYEE_ABSENCE -> createEmployeeBlock(tenant, event, event.getEmployeeId());
            case TEAM_UNAVAILABLE -> createTeamBlocks(tenant, event);
            case URGENT_ORDER -> createApsOrder(schedule, event, "URG-E", event.getDueAt().toLocalDate());
            case QUALITY_DEFECT -> createApsOrder(schedule, event, "QF-E",
                    event.getDueAt() == null ? LocalDate.now(ZoneId.of(schedule.getSite().getTimezone())).plusDays(1)
                            : event.getDueAt().toLocalDate());
            case MACHINE_BREAKDOWN, UNEXPECTED_MAINTENANCE, SUPPLIER_DELAY, TARGET_MISSED -> {
                // Applied event data is consumed by the next production request or by the recorded APS actuals.
            }
        }
    }

    private void createEmployeeBlock(String tenant, ProductionEvent event, Long employeeId) {
        Employee employee = employees.findByTenantIgnoreCaseAndId(tenant, employeeId)
                .orElseThrow(() -> new BadRequestException("The selected employee is unavailable."));
        availabilityBlocks.create(tenant, EmployeeAvailabilityBlock.builder()
                .tenant(tenant).employee(employee).startsAt(event.getStartsAt()).endsAt(event.getEndsAt())
                .kind(AvailabilityKind.UNAVAILABLE).mandatory(true)
                .note("Production event " + event.getId() + ": " + event.getType()).build());
    }

    private void createTeamBlocks(String tenant, ProductionEvent event) {
        Team team = teams.findByTenantIgnoreCaseAndId(tenant, event.getTeamId())
                .orElseThrow(() -> new BadRequestException("The selected team is unavailable."));
        if (team.getMembers() == null || team.getMembers().isEmpty()) {
            throw new BadRequestException("The selected team has no members to block.");
        }
        LocalDate eventStart = event.getStartsAt().toLocalDate();
        LocalDate eventEnd = event.getEndsAt().toLocalDate();
        for (TeamMembership membership : team.getMembers()) {
            if (membership.getEmployee() == null || membership.getStartDate() == null
                    || membership.getStartDate().isAfter(eventEnd)
                    || membership.getEndDate() != null && membership.getEndDate().isBefore(eventStart)) {
                continue;
            }
            createEmployeeBlock(tenant, event, membership.getEmployee().getId());
        }
    }

    private void createApsOrder(Schedule schedule, ProductionEvent event, String referencePrefix, LocalDate dueDate) {
        ProductionModelDto model = productionModelClient.snapshot(schedule.getSite().getId());
        ProductionLineDto line = model.getLines().stream()
                .filter(value -> Objects.equals(value.getId(), event.getLineId()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("The selected production line is unavailable in APS."));
        if (line.getProject() == null || line.getProject().getId() == null) {
            throw new BadRequestException("The selected production line has no active APS project.");
        }
        String reference = referencePrefix + event.getId();
        boolean alreadyCreated = model.getOrders() != null && model.getOrders().stream()
                .anyMatch(order -> reference.equals(order.getReference()));
        if (alreadyCreated) {
            return;
        }
        ProductionOrderDto request = ProductionOrderDto.builder().reference(reference)
                .project(ProjectDto.builder().id(line.getProject().getId()).build())
                .line(ProductionLineDto.builder().id(line.getId()).build())
                .quantity(event.getQuantity()).dueDate(dueDate).priority(ProductionPriority.CRITICAL)
                .splitAllowed(true).minLotSize(1L).status(ProductionOrderStatus.PLANNED).active(true).build();
        ResponseEntity<ProductionOrderDto> response = aps.create(request);
        if (response == null || response.getBody() == null || response.getBody().getId() == null) {
            throw new IllegalStateException("APS accepted no production order for event " + event.getId() + ".");
        }
    }

    private static LocalDate reoptimizationStart(Schedule schedule, ProductionEvent event) {
        LocalDate eventDate = event.getStartsAt() == null
                ? event.getOccurredAt().toLocalDate() : event.getStartsAt().toLocalDate();
        LocalDate start = eventDate.isBefore(schedule.getStartDate()) ? schedule.getStartDate() : eventDate;
        if (start.isAfter(schedule.getEndDate())) {
            throw new BadRequestException("The event occurs after the schedule horizon.");
        }
        return start;
    }
}
