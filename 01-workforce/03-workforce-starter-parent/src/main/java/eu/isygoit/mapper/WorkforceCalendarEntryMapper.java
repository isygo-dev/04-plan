package eu.isygoit.mapper;
import eu.isygoit.dto.data.WorkforceCalendarEntryDto;
import eu.isygoit.model.WorkforceCalendarEntry;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;
@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS, uses = SiteMapper.class)
public interface WorkforceCalendarEntryMapper extends EntityMapper<WorkforceCalendarEntry, WorkforceCalendarEntryDto> {}
