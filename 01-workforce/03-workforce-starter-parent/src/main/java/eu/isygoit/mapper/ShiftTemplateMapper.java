package eu.isygoit.mapper;

import eu.isygoit.dto.data.ShiftTemplateDto;
import eu.isygoit.model.ShiftTemplate;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS, uses = SiteMapper.class)
public interface ShiftTemplateMapper extends EntityMapper<ShiftTemplate, ShiftTemplateDto> {
}
