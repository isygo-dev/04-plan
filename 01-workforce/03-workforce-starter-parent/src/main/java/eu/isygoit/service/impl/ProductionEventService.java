package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CrudTenantService;
import eu.isygoit.enums.ProductionEventStatus;
import eu.isygoit.enums.ProductionEventType;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.Employee;
import eu.isygoit.model.Machine;
import eu.isygoit.model.ProductionEvent;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.Team;
import eu.isygoit.repository.EmployeeRepository;
import eu.isygoit.repository.MachineRepository;
import eu.isygoit.repository.ProductionEventRepository;
import eu.isygoit.repository.ScheduleRepository;
import eu.isygoit.repository.TeamRepository;
import eu.isygoit.service.IProductionEventService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.Objects;

@Service
@Transactional
@InjectRepository(value = ProductionEventRepository.class)
public class ProductionEventService extends CrudTenantService<Long, ProductionEvent, ProductionEventRepository>
        implements IProductionEventService {

    private final ProductionEventRepository events;
    private final ScheduleRepository schedules;
    private final EmployeeRepository employees;
    private final MachineRepository machines;
    private final TeamRepository teams;
    private final ProductionModelClient productionModelClient;
    private final ProductionEventApplicationService eventApplicationService;

    public ProductionEventService(ProductionEventRepository events, ScheduleRepository schedules,
                                  EmployeeRepository employees, MachineRepository machines, TeamRepository teams,
                                  ProductionModelClient productionModelClient,
                                  ProductionEventApplicationService eventApplicationService) {
        this.events = events;
        this.schedules = schedules;
        this.employees = employees;
        this.machines = machines;
        this.teams = teams;
        this.productionModelClient = productionModelClient;
        this.eventApplicationService = eventApplicationService;
    }

    @Override
    public ProductionEvent create(String tenant, ProductionEvent event) {
        if (event != null) {
            event.setId(null);
        }
        validate(tenant, event);
        event.setStatus(ProductionEventStatus.REPORTED);
        event.setAppliedAt(null);
        return super.create(tenant, event);
    }

    @Override
    public ProductionEvent update(String tenant, ProductionEvent event) {
        if (event == null || event.getId() == null) {
            throw new BadRequestException("A production event id is required.");
        }
        ProductionEvent existing = events.findByTenantIgnoreCaseAndId(tenant, event.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Production event not found."));
        if (existing.getStatus() != ProductionEventStatus.REPORTED) {
            throw new BadRequestException("Only a reported production event can be updated.");
        }
        validate(tenant, event);
        event.setStatus(ProductionEventStatus.REPORTED);
        event.setAppliedAt(null);
        return super.update(tenant, event);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.List<ProductionEvent> listBySchedule(String tenant, Long scheduleId) {
        schedules.findByTenantIgnoreCaseAndId(tenant, scheduleId)
                .orElseThrow(() -> new ObjectNotFoundException("Schedule not found."));
        return events.findByTenantIgnoreCaseAndScheduleIdOrderByOccurredAtDesc(tenant, scheduleId);
    }

    @Transactional(readOnly = true)
    public Page<ProductionEvent> findByScheduleFiltered(
            String tenant, Long scheduleId, String criteria, int page, int size) {
        schedules.findByTenantIgnoreCaseAndId(tenant, scheduleId)
                .orElseThrow(() -> new ObjectNotFoundException("Schedule not found."));
        org.springframework.data.jpa.domain.Specification<ProductionEvent> specification =
                WorkforceCriteriaSpecification.build(tenant, criteria, ProductionEvent.class)
                .and((root, query, builder) -> builder.equal(root.get("schedule").get("id"), scheduleId));
        return events.findAll(specification,
                PageRequest.of(page, size, Sort.by(Sort.Order.desc("occurredAt"), Sort.Order.desc("id"))));
    }

    @Override
    public ProductionEvent apply(String tenant, Long id) {
        return eventApplicationService.apply(tenant, id);
    }

    private void validate(String tenant, ProductionEvent event) {
        if (event == null || event.getSchedule() == null || event.getSchedule().getId() == null
                || event.getType() == null || event.getOccurredAt() == null) {
            throw new BadRequestException("A schedule, event type and occurrence time are required.");
        }
        Schedule schedule = schedules.findByTenantIgnoreCaseAndId(tenant, event.getSchedule().getId())
                .orElseThrow(() -> new BadRequestException("The selected schedule is unavailable."));
        if (!Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            throw new BadRequestException("Production events require a schedule that includes production.");
        }
        event.setSchedule(schedule);
        ProductionEventType type = event.getType();
        switch (type) {
            case EMPLOYEE_ABSENCE -> {
                requireInterval(event);
                event.setEmployeeId(requireEmployee(tenant, event.getEmployeeId(), schedule).getId());
            }
            case MACHINE_BREAKDOWN, UNEXPECTED_MAINTENANCE -> {
                requireInterval(event);
                event.setMachineId(requireMachine(tenant, event.getMachineId(), schedule).getId());
            }
            case TEAM_UNAVAILABLE -> {
                requireInterval(event);
                event.setTeamId(requireTeam(tenant, event.getTeamId(), schedule).getId());
            }
            case SUPPLIER_DELAY -> {
                requireInterval(event);
                requireProductionLine(event.getLineId(), schedule);
            }
            case URGENT_ORDER -> {
                requireProductionLine(event.getLineId(), schedule);
                if (event.getQuantity() == null || event.getQuantity() < 1 || event.getDueAt() == null
                        || !event.getDueAt().isAfter(event.getOccurredAt())) {
                    throw new BadRequestException("An urgent order requires a positive quantity and a later due time.");
                }
            }
            case QUALITY_DEFECT, TARGET_MISSED -> {
                requireProductionLine(event.getLineId(), schedule);
                if (event.getQuantity() == null || event.getQuantity() < 1) {
                    throw new BadRequestException("A positive quantity is required.");
                }
            }
        }
        if (event.getComment() != null) {
            event.setComment(event.getComment().trim());
        }
    }

    private void requireProductionLine(Long lineId, Schedule schedule) {
        requireId(lineId, "A production line is required.");
        var lines = productionModelClient.snapshot(schedule.getSite().getId()).getLines();
        boolean lineExists = lines != null && lines.stream()
                .anyMatch(line -> Objects.equals(line.getId(), lineId));
        if (!lineExists) {
            throw new BadRequestException("The selected production line is unavailable for this site.");
        }
    }

    private Employee requireEmployee(String tenant, Long id, Schedule schedule) {
        requireId(id, "An employee is required.");
        Employee employee = employees.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new BadRequestException("The selected employee is unavailable."));
        if (employee.getSite() == null || !Objects.equals(employee.getSite().getId(), schedule.getSite().getId())) {
            throw new BadRequestException("The selected employee belongs to a different site.");
        }
        return employee;
    }

    private Machine requireMachine(String tenant, Long id, Schedule schedule) {
        requireId(id, "A machine is required.");
        Machine machine = machines.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new BadRequestException("The selected machine is unavailable."));
        if (machine.getSite() == null || !Objects.equals(machine.getSite().getId(), schedule.getSite().getId())) {
            throw new BadRequestException("The selected machine belongs to a different site.");
        }
        return machine;
    }

    private Team requireTeam(String tenant, Long id, Schedule schedule) {
        requireId(id, "A team is required.");
        Team team = teams.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new BadRequestException("The selected team is unavailable."));
        if (team.getSite() == null || !Objects.equals(team.getSite().getId(), schedule.getSite().getId())) {
            throw new BadRequestException("The selected team belongs to a different site.");
        }
        return team;
    }

    private static void requireInterval(ProductionEvent event) {
        if (event.getStartsAt() == null || event.getEndsAt() == null
                || !event.getEndsAt().isAfter(event.getStartsAt())) {
            throw new BadRequestException("The event requires a valid start and end time.");
        }
    }

    private static void requireId(Long id, String message) {
        if (id == null) {
            throw new BadRequestException(message);
        }
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<ProductionEvent> createBatch(String tenant, java.util.List<ProductionEvent> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<ProductionEvent> updateBatch(String tenant, java.util.List<ProductionEvent> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public void deleteBatch(String tenant, java.util.List<ProductionEvent> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }
}
