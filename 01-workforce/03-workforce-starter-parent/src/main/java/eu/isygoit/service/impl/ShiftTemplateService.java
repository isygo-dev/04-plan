package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CrudTenantService;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.ShiftBreakRules;
import eu.isygoit.model.ShiftTemplate;
import eu.isygoit.model.Site;
import eu.isygoit.repository.ShiftTemplateRepository;
import eu.isygoit.repository.SiteRepository;
import eu.isygoit.service.IShiftTemplateService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@InjectRepository(value = ShiftTemplateRepository.class)
public class ShiftTemplateService extends CrudTenantService<Long, ShiftTemplate, ShiftTemplateRepository>
        implements IShiftTemplateService {
    private final ShiftTemplateRepository shifts;
    private final SiteRepository sites;

    public ShiftTemplateService(ShiftTemplateRepository shifts, SiteRepository sites) {
        this.shifts = shifts;
        this.sites = sites;
    }

    @Override
    public ShiftTemplate create(String tenant, ShiftTemplate shift) {
        if (shift != null) {
            shift.setId(null);
        }
        validate(tenant, shift);
        return super.create(tenant, shift);
    }

    @Override
    public ShiftTemplate update(String tenant, ShiftTemplate shift) {
        if (shift == null || shift.getId() == null) {
            throw new BadRequestException("A shift template id is required.");
        }
        shifts.findByTenantIgnoreCaseAndId(tenant, shift.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Shift template not found."));
        validate(tenant, shift);
        return super.update(tenant, shift);
    }

    private void validate(String tenant, ShiftTemplate shift) {
        if (shift == null || shift.getSite() == null || shift.getSite().getId() == null
                || shift.getName() == null || shift.getName().isBlank() || shift.getCategory() == null) {
            throw new BadRequestException("Site, name and shift category are required.");
        }
        Site site = sites.findByTenantIgnoreCaseAndId(tenant, shift.getSite().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected site is unavailable for this tenant."));
        shift.setSite(site);
        try {
            shift.setPauseMinutes(ShiftBreakRules.resolvePauseMinutes(shift));
            if (shift.getBreaks() != null && !shift.getBreaks().isEmpty()) {
                shift.setBreaks(new java.util.ArrayList<>(ShiftBreakRules.sorted(shift)));
            }
            shift.getNetDurationMinutes();
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(ex.getMessage());
        }
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<ShiftTemplate> createBatch(String tenant, java.util.List<ShiftTemplate> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<ShiftTemplate> updateBatch(String tenant, java.util.List<ShiftTemplate> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public void deleteBatch(String tenant, java.util.List<ShiftTemplate> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }
}
