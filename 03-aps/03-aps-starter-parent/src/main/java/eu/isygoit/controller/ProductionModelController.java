package eu.isygoit.controller;

import eu.isygoit.api.ApsProductionModelApi;
import eu.isygoit.com.rest.controller.impl.ControllerUtils;
import eu.isygoit.dto.data.LineUsageDto;
import eu.isygoit.dto.data.ProductionModelDto;
import eu.isygoit.dto.data.ProductionModelSummaryDto;
import eu.isygoit.service.impl.ProductionModelService;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/private/production-model")
public class ProductionModelController extends ControllerUtils implements ApsProductionModelApi {

    private final ProductionModelService model;

    public ProductionModelController(ProductionModelService model) {
        this.model = model;
    }

    @Override
    public ResponseEntity<ProductionModelDto> getModel(Long siteId) {
        return ResponseEntity.ok(model.snapshot(tenant(), siteId));
    }

    @Override
    public ResponseEntity<ProductionModelSummaryDto> getSummary(Long siteId) {
        return ResponseEntity.ok(model.summary(tenant(), siteId));
    }

    @Override
    public ResponseEntity<List<LineUsageDto>> getMachineUsage(Long machineId) {
        return ResponseEntity.ok(model.machineUsage(tenant(), machineId));
    }

    private String tenant() {
        return requestContextService().getCurrentContext().getSenderTenant();
    }
}
