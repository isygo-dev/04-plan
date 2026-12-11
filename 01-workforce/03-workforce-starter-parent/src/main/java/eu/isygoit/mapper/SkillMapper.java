package eu.isygoit.mapper;

import eu.isygoit.dto.data.SkillDto;
import eu.isygoit.model.Skill;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS, componentModel = "spring")
public interface SkillMapper extends EntityMapper<Skill, SkillDto> {
}
