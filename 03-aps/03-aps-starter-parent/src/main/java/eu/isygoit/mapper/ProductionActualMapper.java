package eu.isygoit.mapper;

import eu.isygoit.dto.data.ProductionActualDto;
import eu.isygoit.model.ProductionActual;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS)
public interface ProductionActualMapper extends EntityMapper<ProductionActual, ProductionActualDto> {

    @Override
    @Mapping(target = "line.id", source = "lineId")
    ProductionActual dtoToEntity(ProductionActualDto dto);

    @Override
    @Mapping(target = "lineId", source = "line.id")
    @Mapping(target = "lineCode", source = "line.code")
    @Mapping(target = "lineName", source = "line.name")
    ProductionActualDto entityToDto(ProductionActual entity);
}
