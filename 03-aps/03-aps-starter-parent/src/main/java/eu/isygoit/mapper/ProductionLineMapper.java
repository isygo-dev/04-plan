package eu.isygoit.mapper;

import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.model.ProductionLine;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(
        nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
        componentModel = "spring",
        uses = ProjectMapper.class
)
public interface ProductionLineMapper extends EntityMapper<ProductionLine, ProductionLineDto> {
}
