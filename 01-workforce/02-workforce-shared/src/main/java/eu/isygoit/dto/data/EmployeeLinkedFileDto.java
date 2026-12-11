package eu.isygoit.dto.data;

import eu.isygoit.dto.common.LinkedFileDto;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.SuperBuilder;

/**
 * Employee additional (multi) linked file — transport DTO.
 * <p>
 * Mirrors {@link eu.isygoit.model.EmployeeLinkedFile}.
 */
@Getter
@SuperBuilder
@AllArgsConstructor
public class EmployeeLinkedFileDto extends LinkedFileDto<Long> {
}