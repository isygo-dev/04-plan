package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CrudTenantService;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.WorkforceCalendarEntry;
import eu.isygoit.repository.SiteRepository;
import eu.isygoit.repository.WorkforceCalendarEntryRepository;
import eu.isygoit.service.IWorkforceCalendarEntryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @Transactional
@InjectRepository(value = WorkforceCalendarEntryRepository.class)
public class WorkforceCalendarEntryService extends CrudTenantService<Long, WorkforceCalendarEntry, WorkforceCalendarEntryRepository>
        implements IWorkforceCalendarEntryService {
    private final WorkforceCalendarEntryRepository entries;
    private final SiteRepository sites;
    public WorkforceCalendarEntryService(WorkforceCalendarEntryRepository entries, SiteRepository sites) {
        this.entries = entries; this.sites = sites;
    }
    @Override public WorkforceCalendarEntry create(String tenant, WorkforceCalendarEntry value) {
        if (value != null) {
            value.setId(null);
        }
        validate(tenant, value); return super.create(tenant, value);
    }
    @Override public WorkforceCalendarEntry update(String tenant, WorkforceCalendarEntry value) {
        if (value == null || value.getId() == null) throw new BadRequestException("Calendar entry id is required.");
        entries.findByTenantIgnoreCaseAndId(tenant, value.getId()).orElseThrow(() -> new ObjectNotFoundException("Calendar entry not found."));
        validate(tenant, value); return super.update(tenant, value);
    }
    private void validate(String tenant, WorkforceCalendarEntry value) {
        if (value == null || value.getName() == null || value.getName().isBlank() || value.getType() == null)
            throw new BadRequestException("Calendar entry name and type are required.");
        AvailabilityDateRules.validateRange(value.getStartDate(), value.getEndDate(), "Calendar entry");
        if (value.getExcludeFromPlanning() == null) value.setExcludeFromPlanning(true);
        if (value.getSite() != null) {
            if (value.getSite().getId() == null) throw new BadRequestException("Calendar site id is required.");
            value.setSite(sites.findByTenantIgnoreCaseAndId(tenant, value.getSite().getId())
                    .orElseThrow(() -> new BadRequestException("The selected site is unavailable for this tenant.")));
        }
        if (value.getDemandMultiplier() != null && (value.getDemandMultiplier().signum() < 0
                || value.getDemandMultiplier().compareTo(new java.math.BigDecimal("10.00")) > 0))
            throw new BadRequestException("Demand multiplier must be between 0 and 10.");
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<WorkforceCalendarEntry> createBatch(String tenant, java.util.List<WorkforceCalendarEntry> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<WorkforceCalendarEntry> updateBatch(String tenant, java.util.List<WorkforceCalendarEntry> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public void deleteBatch(String tenant, java.util.List<WorkforceCalendarEntry> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }
}
