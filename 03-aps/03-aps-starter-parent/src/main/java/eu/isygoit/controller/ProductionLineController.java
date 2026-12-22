package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.ProductionLineServiceApi;
import eu.isygoit.com.rest.controller.ResponseFactory;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.exception.handler.ApsExceptionHandler;
import eu.isygoit.mapper.ProductionLineMapper;
import eu.isygoit.model.ProductionLine;
import eu.isygoit.service.impl.ProductionLineService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/production-line")
@InjectMapperAndService(handler = ApsExceptionHandler.class,
        mapper = ProductionLineMapper.class,
        minMapper = ProductionLineMapper.class,
        service = ProductionLineService.class)
public class ProductionLineController
        extends MappedCrudTenantController<Long, ProductionLine, ProductionLineDto, ProductionLineDto,
        ProductionLineService>
        implements ProductionLineServiceApi {

    @Autowired
    private ProductionLineService productionLineService;

    @Override
    public ResponseEntity<Void> updateConditionalDependency(Long downstreamLineId, Long upstreamLineId,
                                                            boolean satisfied) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        productionLineService.updateConditionalDependency(tenant, downstreamLineId, upstreamLineId, satisfied);
        return ResponseFactory.responseNoContent();
    }
}
