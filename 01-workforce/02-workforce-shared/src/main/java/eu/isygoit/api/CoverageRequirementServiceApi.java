package eu.isygoit.api;

import eu.isygoit.com.rest.api.IMappedCrudApi;
import eu.isygoit.dto.data.CoverageRequirementDto;
import eu.isygoit.dto.data.CoverageWeekDeriveDto;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

public interface CoverageRequirementServiceApi
        extends IMappedCrudApi<Long, CoverageRequirementDto, CoverageRequirementDto> {
    @PostMapping("/assess")
    CoverageRequirementDto assess(@Valid @RequestBody CoverageRequirementDto requirement);

    @PostMapping("/derive-week")
    List<CoverageRequirementDto> deriveWeek(@Valid @RequestBody CoverageWeekDeriveDto request);
}
