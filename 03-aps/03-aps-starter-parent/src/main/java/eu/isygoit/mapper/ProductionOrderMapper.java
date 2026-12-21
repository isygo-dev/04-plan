package eu.isygoit.mapper;

import eu.isygoit.dto.data.ProductionOrderDto;
import eu.isygoit.model.ProductionOrder;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(
        nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
        componentModel = "spring",
        uses = {ProjectMapper.class, ProductionLineMapper.class}
)
public interface ProductionOrderMapper extends EntityMapper<ProductionOrder, ProductionOrderDto> {
}
