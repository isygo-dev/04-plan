package eu.isygoit.controller;

import eu.isygoit.com.rest.controller.impl.ControllerUtils;
import eu.isygoit.service.impl.ProductionDemoService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Demonstration data endpoint, available only with the {@code demo} profile:
 * {@code POST /api/v1/private/production-demo/seed?scenario=S1|S2}.
 */
@Validated
@Profile("demo")
@RestController
@RequestMapping("/api/v1/private/production-demo")
public class ProductionDemoController extends ControllerUtils {

    private final ProductionDemoService demo;

    public ProductionDemoController(ProductionDemoService demo) {
        this.demo = demo;
    }

    @PostMapping("/seed")
    public ResponseEntity<ProductionDemoService.SeedReport> seed(@RequestParam("scenario") String scenario) {
        return ResponseEntity.ok(demo.seed(requestContextService().getCurrentContext().getSenderTenant(), scenario));
    }
}
