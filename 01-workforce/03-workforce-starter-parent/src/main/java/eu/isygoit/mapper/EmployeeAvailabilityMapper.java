package eu.isygoit.mapper;
import eu.isygoit.dto.data.EmployeeAvailabilityDto;
import eu.isygoit.model.EmployeeAvailability;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;
@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS, uses = EmployeeMinMapper.class)
public interface EmployeeAvailabilityMapper extends EntityMapper<EmployeeAvailability, EmployeeAvailabilityDto> {}
