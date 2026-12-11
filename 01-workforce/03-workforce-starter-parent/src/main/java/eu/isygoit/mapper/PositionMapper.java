package eu.isygoit.mapper;

import eu.isygoit.dto.data.PositionDto;
import eu.isygoit.model.Position;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(
        nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
        componentModel = "spring",
        uses = {SiteMapper.class, SkillMapper.class}
)
public interface PositionMapper extends EntityMapper<Position, PositionDto> {
}
