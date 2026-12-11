package eu.isygoit.mapper;

import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.model.Site;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

@Mapper(nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS, componentModel = "spring")
public interface SiteMapper extends EntityMapper<Site, SiteDto> {
}
