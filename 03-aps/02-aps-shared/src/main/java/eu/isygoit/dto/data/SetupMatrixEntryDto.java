package eu.isygoit.dto.data;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SetupMatrixEntryDto {
    private Long id;
    private Long siteId;
    private String fromClass;
    private String toClass;
    private Integer setupMinutes;
}
