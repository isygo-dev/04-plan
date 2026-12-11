package eu.isygoit.mapper;

import eu.isygoit.dto.data.TeamDto;
import eu.isygoit.model.Team;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(
        nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
        componentModel = "spring",
        uses = {SiteMapper.class, EmployeeMinMapper.class}
)
public interface TeamMapper extends EntityMapper<Team, TeamDto> {
}
