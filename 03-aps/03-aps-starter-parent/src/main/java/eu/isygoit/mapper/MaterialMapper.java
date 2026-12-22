package eu.isygoit.mapper;

import eu.isygoit.dto.data.MaterialDto;
import eu.isygoit.model.Material;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS)
public interface MaterialMapper extends EntityMapper<Material, MaterialDto> {
}
