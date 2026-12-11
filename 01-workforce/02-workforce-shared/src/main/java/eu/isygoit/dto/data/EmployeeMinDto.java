package eu.isygoit.dto.data;

import eu.isygoit.dto.IFileUploadDto;
import eu.isygoit.dto.IImageUploadDto;
import eu.isygoit.dto.common.FileEntityDto;
import eu.isygoit.enums.IEnumEmployeeStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class EmployeeMinDto extends FileEntityDto<Long>
        implements IImageUploadDto, IFileUploadDto {

    private Long id;
    private String code;
    private String title;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private IEnumEmployeeStatus.Types status;
    private LocalDate entryDate;
    private LocalDate exitDate;
    private SiteDto site;
    private String imagePath;

    public String getFullName() {
        return ((firstName == null ? "" : firstName) + " "
                + (lastName == null ? "" : lastName)).trim();
    }
}
