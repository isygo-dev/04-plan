package eu.isygoit.mapper;

import eu.isygoit.dto.data.MachineDto;
import eu.isygoit.model.Machine;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(
        nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
        componentModel = "spring",
        uses = SiteMapper.class
)
public interface MachineMapper extends EntityMapper<Machine, MachineDto> {
}
