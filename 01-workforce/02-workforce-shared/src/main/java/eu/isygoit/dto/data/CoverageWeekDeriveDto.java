package eu.isygoit.dto.data;

import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDate;

@Data @NoArgsConstructor @AllArgsConstructor
public class CoverageWeekDeriveDto {
    @NotNull private LocalDate sourceWeekStart;
    @NotNull private LocalDate targetStart;
    @NotNull private LocalDate targetEnd;
}
