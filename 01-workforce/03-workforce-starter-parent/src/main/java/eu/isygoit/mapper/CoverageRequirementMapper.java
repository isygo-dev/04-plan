package eu.isygoit.mapper;

import eu.isygoit.dto.data.CoverageRequirementDto;
import eu.isygoit.model.CoverageRequirement;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
        uses = {SiteMapper.class, PositionMapper.class, ShiftTemplateMapper.class, SkillMapper.class})
public interface CoverageRequirementMapper extends EntityMapper<CoverageRequirement, CoverageRequirementDto> {
}
