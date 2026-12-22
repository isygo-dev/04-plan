package eu.isygoit.service.impl;

import eu.isygoit.dto.data.MachineUnavailabilityDto;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.Machine;
import eu.isygoit.model.MachineUnavailability;
import eu.isygoit.repository.MachineRepository;
import eu.isygoit.repository.MachineUnavailabilityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
@Transactional
public class MachineUnavailabilityService {

    private final MachineUnavailabilityRepository unavailabilities;
    private final MachineRepository machines;

    public MachineUnavailabilityService(MachineUnavailabilityRepository unavailabilities,
                                        MachineRepository machines) {
        this.unavailabilities = unavailabilities;
        this.machines = machines;
    }

    @Transactional(readOnly = true)
    public List<MachineUnavailabilityDto> list(String tenant, Long siteId, Long machineId) {
        return unavailabilities.findByTenantIgnoreCaseOrderByStartsAtAsc(tenant).stream()
                .filter(value -> siteId == null || value.getMachine().getSite() != null
                        && Objects.equals(value.getMachine().getSite().getId(), siteId))
                .filter(value -> machineId == null || Objects.equals(value.getMachine().getId(), machineId))
                .map(MachineUnavailabilityService::toDto).toList();
    }

    public MachineUnavailabilityDto create(String tenant, MachineUnavailabilityDto request) {
        MachineUnavailability value = new MachineUnavailability();
        value.setTenant(tenant);
        apply(tenant, value, request);
        return toDto(unavailabilities.save(value));
    }

    public MachineUnavailabilityDto update(String tenant, Long id, MachineUnavailabilityDto request) {
        MachineUnavailability value = unavailabilities.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Machine unavailability not found."));
        apply(tenant, value, request);
        return toDto(unavailabilities.save(value));
    }

    public void delete(String tenant, Long id) {
        MachineUnavailability value = unavailabilities.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Machine unavailability not found."));
        unavailabilities.delete(value);
    }

    private void apply(String tenant, MachineUnavailability value, MachineUnavailabilityDto request) {
        if (request == null || request.machineId() == null || request.startsAt() == null
                || request.endsAt() == null || request.type() == null) {
            throw new BadRequestException("Machine, start, end and unavailability type are required.");
        }
        if (!request.startsAt().isBefore(request.endsAt())) {
            throw new BadRequestException("Machine unavailability end must be after its start.");
        }
        if (request.comment() != null && request.comment().length() > 500) {
            throw new BadRequestException("Machine unavailability comment cannot exceed 500 characters.");
        }
        Machine machine = machines.findByTenantIgnoreCaseAndId(tenant, request.machineId())
                .filter(candidate -> Boolean.TRUE.equals(candidate.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected machine is unavailable for this tenant."));
        value.setMachine(machine);
        value.setStartsAt(request.startsAt());
        value.setEndsAt(request.endsAt());
        value.setType(request.type());
        value.setComment(request.comment() == null ? null : request.comment().trim());
    }

    private static MachineUnavailabilityDto toDto(MachineUnavailability value) {
        Machine machine = value.getMachine();
        return new MachineUnavailabilityDto(value.getId(), machine.getId(), machine.getCode(), machine.getName(),
                value.getStartsAt(), value.getEndsAt(), value.getType(), value.getComment());
    }
}
