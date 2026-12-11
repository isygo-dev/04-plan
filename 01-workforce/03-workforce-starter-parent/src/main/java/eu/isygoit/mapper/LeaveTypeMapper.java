package eu.isygoit.mapper;
import eu.isygoit.dto.data.LeaveTypeDto;
import eu.isygoit.model.LeaveType;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;
@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS)
public interface LeaveTypeMapper extends EntityMapper<LeaveType, LeaveTypeDto> {}
