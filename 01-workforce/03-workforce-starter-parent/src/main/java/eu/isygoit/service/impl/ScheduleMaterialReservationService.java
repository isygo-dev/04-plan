package eu.isygoit.service.impl;

import eu.isygoit.dto.data.ScheduleMaterialReservationDto;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleMaterialReservation;
import eu.isygoit.remote.aps.ApsMaterial;
import eu.isygoit.remote.aps.ApsProject;
import eu.isygoit.repository.ScheduleMaterialReservationRepository;
import eu.isygoit.repository.ScheduleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

@Service
@Transactional
public class ScheduleMaterialReservationService {

    private final ScheduleMaterialReservationRepository reservations;
    private final ScheduleRepository schedules;
    private final ProductionModelClient production;

    public ScheduleMaterialReservationService(ScheduleMaterialReservationRepository reservations,
                                              ScheduleRepository schedules,
                                              ProductionModelClient production) {
        this.reservations = reservations;
        this.schedules = schedules;
        this.production = production;
    }

    @Transactional(readOnly = true)
    public List<ScheduleMaterialReservationDto> list(String tenant, Long scheduleId) {
        requireSchedule(tenant, scheduleId);
        return reservations.findByTenantIgnoreCaseAndScheduleIdOrderByReservationDateAsc(tenant, scheduleId)
                .stream().map(ScheduleMaterialReservationService::toDto).toList();
    }

    public ScheduleMaterialReservationDto create(String tenant, Long scheduleId,
                                                 ScheduleMaterialReservationDto dto) {
        Schedule schedule = requireSchedule(tenant, scheduleId);
        ScheduleMaterialReservation value = new ScheduleMaterialReservation();
        value.setTenant(tenant);
        value.setSchedule(schedule);
        apply(tenant, schedule, value, dto, null);
        return toDto(reservations.save(value));
    }

    public ScheduleMaterialReservationDto update(String tenant, Long scheduleId, Long reservationId,
                                                 ScheduleMaterialReservationDto dto) {
        Schedule schedule = requireSchedule(tenant, scheduleId);
        ScheduleMaterialReservation value = reservations.findByTenantIgnoreCaseAndId(tenant, reservationId)
                .filter(existing -> Objects.equals(existing.getSchedule().getId(), scheduleId))
                .orElseThrow(() -> new ObjectNotFoundException("Material reservation not found."));
        apply(tenant, schedule, value, dto, reservationId);
        return toDto(reservations.save(value));
    }

    public void delete(String tenant, Long scheduleId, Long reservationId) {
        requireSchedule(tenant, scheduleId);
        ScheduleMaterialReservation value = reservations.findByTenantIgnoreCaseAndId(tenant, reservationId)
                .filter(existing -> Objects.equals(existing.getSchedule().getId(), scheduleId))
                .orElseThrow(() -> new ObjectNotFoundException("Material reservation not found."));
        reservations.delete(value);
    }

    private void apply(String tenant, Schedule schedule, ScheduleMaterialReservation value,
                       ScheduleMaterialReservationDto dto, Long currentId) {
        if (dto == null || dto.getProjectId() == null || dto.getMaterialId() == null
                || dto.getReservationDate() == null || dto.getQuantity() == null) {
            throw new BadRequestException("Project, material, reservation date and quantity are required.");
        }
        if (dto.getReservationDate().isBefore(schedule.getStartDate())
                || dto.getReservationDate().isAfter(schedule.getEndDate())) {
            throw new BadRequestException("The reservation date must be within the schedule horizon.");
        }
        BigDecimal quantity = dto.getQuantity();
        if (quantity.signum() <= 0 || quantity.stripTrailingZeros().scale() > 4
                || quantity.setScale(4).precision() > 19) {
            throw new BadRequestException("Reservation quantity must be positive and fit 4 decimal places.");
        }
        reservations.findByTenantIgnoreCaseAndScheduleIdAndProjectIdAndMaterialIdAndReservationDate(
                        tenant, schedule.getId(), dto.getProjectId(), dto.getMaterialId(), dto.getReservationDate())
                .filter(existing -> !Objects.equals(existing.getId(), currentId))
                .ifPresent(existing -> {
                    throw new BadRequestException(
                            "A reservation already exists for this project, material and date.");
                });

        var model = production.snapshot(schedule.getSite().getId());
        ApsProject project = model.getProjects() == null ? null : model.getProjects().stream()
                .filter(Objects::nonNull).filter(candidate -> Objects.equals(candidate.getId(), dto.getProjectId()))
                .filter(candidate -> Boolean.TRUE.equals(candidate.getActive())
                        && Objects.equals(candidate.getSiteId(), schedule.getSite().getId()))
                .findFirst().orElse(null);
        ApsMaterial material = model.getMaterials() == null ? null : model.getMaterials().stream()
                .filter(Objects::nonNull).filter(candidate -> Objects.equals(candidate.getId(), dto.getMaterialId()))
                .filter(candidate -> Boolean.TRUE.equals(candidate.getActive())
                        && Objects.equals(candidate.getSiteId(), schedule.getSite().getId()))
                .findFirst().orElse(null);
        if (project == null || material == null) {
            throw new BadRequestException("The selected project or material is unavailable for this schedule site.");
        }

        value.setSchedule(schedule);
        value.setProjectId(project.getId());
        value.setProjectName(project.getName());
        value.setMaterialId(material.getId());
        value.setMaterialName(material.getName());
        value.setUnit(material.getUnit());
        value.setReservationDate(dto.getReservationDate());
        value.setQuantity(quantity.setScale(4));
    }

    private Schedule requireSchedule(String tenant, Long scheduleId) {
        return schedules.findByTenantIgnoreCaseAndId(tenant, scheduleId)
                .orElseThrow(() -> new ObjectNotFoundException("Schedule not found."));
    }

    private static ScheduleMaterialReservationDto toDto(ScheduleMaterialReservation value) {
        return ScheduleMaterialReservationDto.builder()
                .id(value.getId())
                .projectId(value.getProjectId())
                .projectName(value.getProjectName())
                .materialId(value.getMaterialId())
                .materialName(value.getMaterialName())
                .unit(value.getUnit())
                .reservationDate(value.getReservationDate())
                .quantity(value.getQuantity())
                .build();
    }
}
