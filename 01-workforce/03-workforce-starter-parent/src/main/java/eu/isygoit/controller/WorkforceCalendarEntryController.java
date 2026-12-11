package eu.isygoit.controller;
import eu.isygoit.annotation.InjectMapperAndService;
import eu.isygoit.api.WorkforceCalendarEntryServiceApi;
import eu.isygoit.com.rest.controller.impl.tenancy.MappedCrudTenantController;
import eu.isygoit.dto.data.WorkforceCalendarEntryDto;
import eu.isygoit.exception.handler.WorkforceExceptionHandler;
import eu.isygoit.mapper.WorkforceCalendarEntryMapper;
import eu.isygoit.model.WorkforceCalendarEntry;
import eu.isygoit.service.impl.WorkforceCalendarEntryService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
@Validated @RestController @RequestMapping("/api/v1/private/workforce-calendar")
@InjectMapperAndService(handler = WorkforceExceptionHandler.class, mapper = WorkforceCalendarEntryMapper.class,
        minMapper = WorkforceCalendarEntryMapper.class, service = WorkforceCalendarEntryService.class)
public class WorkforceCalendarEntryController extends MappedCrudTenantController<Long, WorkforceCalendarEntry, WorkforceCalendarEntryDto, WorkforceCalendarEntryDto, WorkforceCalendarEntryService>
        implements WorkforceCalendarEntryServiceApi {}
