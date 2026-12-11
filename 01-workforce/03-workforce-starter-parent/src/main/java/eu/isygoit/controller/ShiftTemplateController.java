package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.ShiftTemplateServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.ShiftTemplateDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.ShiftTemplateMapper;
import eu.isygoit.model.ShiftTemplate;
import eu.isygoit.service.impl.ShiftTemplateService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/private/shift-template")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class, mapper = ShiftTemplateMapper.class,
        minMapper = ShiftTemplateMapper.class, service = ShiftTemplateService.class)
public class ShiftTemplateController extends MappedCrudTenantController<Long, ShiftTemplate, ShiftTemplateDto,
        ShiftTemplateDto, ShiftTemplateService> implements ShiftTemplateServiceApi {
}
