package eu.isygoit.mapper;
import eu.isygoit.dto.data.EmployeeAvailabilityBlockDto;
import eu.isygoit.model.EmployeeAvailabilityBlock;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;
@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS, uses = EmployeeMinMapper.class)
public interface EmployeeAvailabilityBlockMapper extends EntityMapper<EmployeeAvailabilityBlock, EmployeeAvailabilityBlockDto> {}
