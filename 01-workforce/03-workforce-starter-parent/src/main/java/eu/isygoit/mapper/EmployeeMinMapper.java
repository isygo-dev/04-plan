package eu.isygoit.mapper;

import eu.isygoit.dto.data.EmployeeMinDto;
import eu.isygoit.model.Employee;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

/**
 * Mapper for {@link Employee} ↔ {@link EmployeeMinDto}.
 * <p>
 * Used when a lightweight employee reference is needed (e.g. inside
 * enrollment, assignment, or grade DTOs).
 */
@Mapper(nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS, componentModel = "spring", uses = SiteMapper.class)
public interface EmployeeMinMapper extends EntityMapper<Employee, EmployeeMinDto> {
}