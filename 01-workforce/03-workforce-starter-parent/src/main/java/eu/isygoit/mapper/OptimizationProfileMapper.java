package eu.isygoit.mapper;

import eu.isygoit.dto.data.OptimizationProfileDto;
import eu.isygoit.model.OptimizationProfile;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS, componentModel = "spring")
public interface OptimizationProfileMapper extends EntityMapper<OptimizationProfile, OptimizationProfileDto> {
}
