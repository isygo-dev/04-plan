package eu.isygoit.mapper;

import eu.isygoit.dto.data.MaterialDeliveryDto;
import eu.isygoit.model.MaterialDelivery;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS)
public interface MaterialDeliveryMapper extends EntityMapper<MaterialDelivery, MaterialDeliveryDto> {

    @Override
    @Mapping(target = "material.id", source = "materialId")
    MaterialDelivery dtoToEntity(MaterialDeliveryDto dto);

    @Override
    @Mapping(target = "materialId", source = "material.id")
    @Mapping(target = "materialCode", source = "material.code")
    @Mapping(target = "materialName", source = "material.name")
    @Mapping(target = "siteId", source = "material.siteId")
    MaterialDeliveryDto entityToDto(MaterialDelivery entity);
}
