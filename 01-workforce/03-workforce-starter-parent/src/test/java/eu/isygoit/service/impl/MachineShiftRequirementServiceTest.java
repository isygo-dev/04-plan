package eu.isygoit.service.impl;

import eu.isygoit.exception.BadRequestException;
import eu.isygoit.model.Machine;
import eu.isygoit.model.MachineShiftRequirement;
import eu.isygoit.model.ShiftTemplate;
import eu.isygoit.repository.MachineRepository;
import eu.isygoit.repository.MachineShiftRequirementRepository;
import eu.isygoit.repository.QualificationRepository;
import eu.isygoit.repository.ShiftTemplateRepository;
import eu.isygoit.repository.SkillRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class MachineShiftRequirementServiceTest {

    @Test
    void rejectsNonPositiveOperatorCount() {
        MachineShiftRequirementService service = service();
        MachineShiftRequirement requirement = MachineShiftRequirement.builder()
                .machine(Machine.builder().id(1L).build())
                .shiftTemplate(ShiftTemplate.builder().id(2L).build())
                .operatorCount(0).build();

        assertThrows(BadRequestException.class, () -> service.create("tenant-a", requirement));
    }

    @Test
    void rejectsDateRangeWithOnlyOneBoundary() {
        MachineShiftRequirementService service = service();
        MachineShiftRequirement requirement = MachineShiftRequirement.builder()
                .machine(Machine.builder().id(1L).build())
                .shiftTemplate(ShiftTemplate.builder().id(2L).build())
                .operatorCount(2).startDate(java.time.LocalDate.of(2026, 12, 1)).build();

        assertThrows(BadRequestException.class, () -> service.create("tenant-a", requirement));
    }

    private MachineShiftRequirementService service() {
        return new MachineShiftRequirementService(
                mock(MachineShiftRequirementRepository.class),
                mock(MachineRepository.class),
                mock(ShiftTemplateRepository.class),
                mock(SkillRepository.class),
                mock(QualificationRepository.class));
    }
}
