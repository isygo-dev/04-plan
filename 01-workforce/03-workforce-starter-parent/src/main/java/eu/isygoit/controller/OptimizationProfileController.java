package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.OptimizationProfileServiceApi;
import eu.isygoit.com.rest.controller.ResponseFactory;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.OptimizationProfileDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.OptimizationProfileMapper;
import eu.isygoit.model.OptimizationProfile;
import eu.isygoit.service.impl.OptimizationProfileService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Validated
@Slf4j
@RestController
@RequestMapping(path = "/api/v1/private/workforce/optimization-profiles")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class,
        mapper = OptimizationProfileMapper.class,
        minMapper = OptimizationProfileMapper.class,
        service = OptimizationProfileService.class)
public class OptimizationProfileController
        extends MappedCrudTenantController<Long, OptimizationProfile, OptimizationProfileDto,
        OptimizationProfileDto, OptimizationProfileService>
        implements OptimizationProfileServiceApi {

    @Autowired
    private OptimizationProfileService optimizationProfiles;

    @Autowired
    private OptimizationProfileMapper optimizationProfileMapper;

    @Override
    public ResponseEntity<List<OptimizationProfileDto>> presets() {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        log.debug("Ensuring optimization profile presets for tenant={}", senderTenant);
        try {
            List<OptimizationProfileDto> result = optimizationProfileMapper.listEntityToDto(
                    optimizationProfiles.presets(senderTenant));
            log.info("Successfully ensured {} optimization profile presets for tenant={}", result.size(), senderTenant);
            return ResponseFactory.responseOk(result);
        } catch (Exception e) {
            log.error("Failed to ensure optimization profile presets for tenant={}", senderTenant, e);
            return getBackExceptionResponse(e);
        }
    }
}
