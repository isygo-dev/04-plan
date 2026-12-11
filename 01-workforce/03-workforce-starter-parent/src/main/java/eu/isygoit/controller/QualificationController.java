package eu.isygoit.controller;

import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.QualificationServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.QualificationDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.QualificationMapper;
import eu.isygoit.model.Qualification;
import eu.isygoit.service.impl.QualificationService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping(path = "/api/v1/private/qualification")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class,
        mapper = QualificationMapper.class,
        minMapper = QualificationMapper.class,
        service = QualificationService.class)
public class QualificationController
        extends MappedCrudTenantController<Long, Qualification, QualificationDto, QualificationDto,
        QualificationService> implements QualificationServiceApi {
}
