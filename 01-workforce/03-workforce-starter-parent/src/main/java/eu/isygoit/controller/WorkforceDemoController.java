package eu.isygoit.controller;

import eu.isygoit.com.rest.controller.impl.ControllerUtils;
import eu.isygoit.service.impl.WorkforceDemoService;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Demonstration data endpoint, available only with the {@code demo} profile:
 * {@code POST /api/v1/private/workforce-demo/seed?scenario=S1|S2}. Call it before the APS demonstration endpoint, which
 * looks for the objects created here. The Monday stress test is loaded separately with
 * {@code POST /api/v1/private/workforce-demo/seed/monday?scheduleId=...} after S2 and a production schedule exist.
 */
@Validated
@Profile("demo")
@RestController
@RequestMapping("/api/v1/private/workforce-demo")
public class WorkforceDemoController extends ControllerUtils {

    private final WorkforceDemoService demo;

    public WorkforceDemoController(WorkforceDemoService demo) {
        this.demo = demo;
    }

    @PostMapping("/seed")
    public ResponseEntity<WorkforceDemoService.SeedReport> seed(@RequestParam("scenario") String scenario) {
        return ResponseEntity.ok(demo.seed(requestContextService().getCurrentContext().getSenderTenant(), scenario));
    }

    @PostMapping("/seed/monday")
    public ResponseEntity<WorkforceDemoService.SeedReport> seedMondayMorning(
            @RequestParam("scheduleId") Long scheduleId) {
        return ResponseEntity.ok(demo.seedMondayMorning(
                requestContextService().getCurrentContext().getSenderTenant(), scheduleId));
    }
}
