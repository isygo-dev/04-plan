package eu.isygoit.mapper;

import eu.isygoit.dto.data.EmployeeLinkedFileDto;
import eu.isygoit.model.EmployeeLinkedFile;
import org.mapstruct.Mapper;
import org.mapstruct.NullValueCheckStrategy;

/**
 * Mapper for {@link EmployeeLinkedFile} ↔ {@link EmployeeLinkedFileDto}.
 * <p>
 * Mirrors {@link InstitutionLinkedFileMapper} and {@link StaffLinkedFileMapper}
 * for consistency across the studio domain.
 */
@Mapper(nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS, componentModel = "spring")
public interface EmployeeLinkedFileMapper extends EntityMapper<EmployeeLinkedFile, EmployeeLinkedFileDto> {
}