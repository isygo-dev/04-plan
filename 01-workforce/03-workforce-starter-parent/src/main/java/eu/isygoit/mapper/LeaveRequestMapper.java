package eu.isygoit.mapper;
import eu.isygoit.dto.data.LeaveRequestDto;
import eu.isygoit.model.LeaveRequest;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;
@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS,
        uses = {EmployeeMinMapper.class, LeaveTypeMapper.class})
public interface LeaveRequestMapper extends EntityMapper<LeaveRequest, LeaveRequestDto> {}
