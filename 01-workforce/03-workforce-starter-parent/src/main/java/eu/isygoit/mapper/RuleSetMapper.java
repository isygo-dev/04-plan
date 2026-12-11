package eu.isygoit.mapper;

import eu.isygoit.dto.data.RuleSetDto;
import eu.isygoit.model.RuleSet;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS, componentModel = "spring")
public interface RuleSetMapper extends EntityMapper<RuleSet, RuleSetDto> {
}
