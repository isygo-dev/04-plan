package eu.isygoit.mapper;

import eu.isygoit.dto.data.ProductionEventDto;
import eu.isygoit.model.ProductionEvent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS)
public interface ProductionEventMapper extends EntityMapper<ProductionEvent, ProductionEventDto> {

    @Override
    @Mapping(target = "schedule.id", source = "scheduleId")
    ProductionEvent dtoToEntity(ProductionEventDto dto);

    @Override
    @Mapping(target = "scheduleId", source = "schedule.id")
    ProductionEventDto entityToDto(ProductionEvent entity);
}
