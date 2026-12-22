package eu.isygoit.api;

import eu.isygoit.com.rest.api.IMappedCrudApi;
import eu.isygoit.dto.data.ProductionLineDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

public interface ProductionLineServiceApi extends IMappedCrudApi<Long, ProductionLineDto, ProductionLineDto> {

    @PutMapping("/{downstreamLineId}/dependencies/{upstreamLineId}/condition")
    ResponseEntity<Void> updateConditionalDependency(@PathVariable("downstreamLineId") Long downstreamLineId,
                                                     @PathVariable("upstreamLineId") Long upstreamLineId,
                                                     @RequestParam("satisfied") boolean satisfied);
}
