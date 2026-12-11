package eu.isygoit.mapper;
import eu.isygoit.dto.data.EmployeePreferenceDto;
import eu.isygoit.model.EmployeePreference;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;
@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS, uses = EmployeeMinMapper.class)
public interface EmployeePreferenceMapper extends EntityMapper<EmployeePreference, EmployeePreferenceDto> {}
