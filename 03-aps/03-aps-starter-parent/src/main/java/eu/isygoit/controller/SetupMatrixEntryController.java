package eu.isygoit.controller;

import eu.isygoit.api.SetupMatrixEntryServiceApi;
import eu.isygoit.com.rest.controller.ResponseFactory;
import eu.isygoit.com.rest.controller.impl.ControllerUtils;
import eu.isygoit.dto.common.CriteriaFieldDto;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.SetupMatrixEntryDto;
import eu.isygoit.helper.CriteriaHelper;
import eu.isygoit.model.SetupMatrixEntry;
import eu.isygoit.service.impl.SetupMatrixEntryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/private/setup-matrix-entry")
public class SetupMatrixEntryController extends ControllerUtils implements SetupMatrixEntryServiceApi {

    private final SetupMatrixEntryService service;

    public SetupMatrixEntryController(SetupMatrixEntryService service) {
        this.service = service;
    }

    @Override
    public ResponseEntity<List<SetupMatrixEntryDto>> list(Long siteId) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        return ResponseEntity.ok(service.list(tenant, siteId));
    }

    @Override
    public ResponseEntity<List<CriteriaFieldDto>> getAnnotatedCriteria() {
        return ResponseEntity.ok(CriteriaHelper.getCriteriaData(SetupMatrixEntry.class));
    }

    @Override
    public ResponseEntity<PaginatedResponseDto<SetupMatrixEntryDto>> findAllFilteredByCriteria(
            Long siteId, String criteria, Integer page, Integer size) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        var resultPage = service.findAllFilteredByCriteria(tenant, siteId, criteria, page, size);
        return ResponseFactory.responseOk(PaginatedResponseDto.<SetupMatrixEntryDto>builder()
                .content(resultPage.getContent())
                .totalElements(resultPage.getTotalElements())
                .totalPages(resultPage.getTotalPages())
                .pageNumber(resultPage.getNumber())
                .pageSize(resultPage.getSize())
                .build());
    }

    @Override
    public ResponseEntity<SetupMatrixEntryDto> create(SetupMatrixEntryDto request) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        return ResponseFactory.responseOk(service.create(tenant, request));
    }

    @Override
    public ResponseEntity<SetupMatrixEntryDto> update(Long id, SetupMatrixEntryDto request) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        return ResponseFactory.responseOk(service.update(tenant, id, request));
    }

    @Override
    public ResponseEntity<Void> delete(Long id) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        service.delete(tenant, id);
        return ResponseFactory.responseNoContent();
    }
}
