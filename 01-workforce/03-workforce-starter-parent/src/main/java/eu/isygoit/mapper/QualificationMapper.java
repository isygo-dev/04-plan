package eu.isygoit.mapper;

import eu.isygoit.dto.data.QualificationDto;
import eu.isygoit.model.Qualification;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS, componentModel = "spring")
public interface QualificationMapper extends EntityMapper<Qualification, QualificationDto> {
}
