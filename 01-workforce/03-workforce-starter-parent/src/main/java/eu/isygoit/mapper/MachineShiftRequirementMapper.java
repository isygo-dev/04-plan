package eu.isygoit.mapper;

import eu.isygoit.dto.data.MachineShiftRequirementDto;
import eu.isygoit.model.MachineShiftRequirement;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
        uses = {MachineMapper.class, ShiftTemplateMapper.class, SkillMapper.class, QualificationMapper.class})
public interface MachineShiftRequirementMapper
        extends EntityMapper<MachineShiftRequirement, MachineShiftRequirementDto> {
}
