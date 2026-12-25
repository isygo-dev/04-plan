package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CrudTenantService;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.Material;
import eu.isygoit.model.MaterialDelivery;
import eu.isygoit.repository.MaterialDeliveryRepository;
import eu.isygoit.repository.MaterialRepository;
import eu.isygoit.service.IMaterialDeliveryService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

@Service
@Transactional
@InjectRepository(value = MaterialDeliveryRepository.class)
public class MaterialDeliveryService
        extends CrudTenantService<Long, MaterialDelivery, MaterialDeliveryRepository>
        implements IMaterialDeliveryService {

    private final MaterialDeliveryRepository deliveries;
    private final MaterialRepository materials;
    private final WorkforceReferenceService workforce;

    public MaterialDeliveryService(MaterialDeliveryRepository deliveries, MaterialRepository materials,
                                   WorkforceReferenceService workforce) {
        this.deliveries = deliveries;
        this.materials = materials;
        this.workforce = workforce;
    }

    @Override
    public MaterialDelivery create(String tenant, MaterialDelivery delivery) {
        prepare(tenant, delivery);
        ensureUnique(tenant, delivery);
        delivery.setId(null);
        return super.create(tenant, delivery);
    }

    @Override
    public MaterialDelivery update(String tenant, MaterialDelivery delivery) {
        if (delivery == null || delivery.getId() == null) {
            throw new BadRequestException("A delivery id is required.");
        }
        deliveries.findByTenantIgnoreCaseAndId(tenant, delivery.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Material delivery not found."));
        prepare(tenant, delivery);
        ensureUnique(tenant, delivery);
        return super.update(tenant, delivery);
    }

    private void prepare(String tenant, MaterialDelivery delivery) {
        if (delivery == null || delivery.getReference() == null || delivery.getReference().isBlank()
                || delivery.getMaterial() == null || delivery.getMaterial().getId() == null
                || delivery.getDeliveryDate() == null || delivery.getQuantity() == null
                || delivery.getQuantity().signum() <= 0) {
            throw new BadRequestException("A delivery requires a reference, material, date and positive quantity.");
        }
        Material material = materials.findByTenantIgnoreCaseAndId(tenant, delivery.getMaterial().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected material is unavailable."));
        delivery.setMaterial(material);
        delivery.setReference(delivery.getReference().trim());
        delivery.setQuantity(normalizeQuantity(delivery.getQuantity()));
        if (delivery.getStatus() == null) {
            delivery.setStatus(eu.isygoit.enums.MaterialDeliveryStatus.EXPECTED);
        }
        if (delivery.getDelayHours() == null) {
            delivery.setDelayHours(0);
        }
        if (delivery.getDelayHours() < 0) {
            throw new BadRequestException("Delivery delay cannot be negative.");
        }
        if (delivery.getShiftTemplateId() == null) {
            delivery.setShiftName(null);
        } else {
            var shift = workforce.requireActiveShift(delivery.getShiftTemplateId(), material.getSiteId());
            delivery.setShiftName(shift.getName());
        }
    }

    private static BigDecimal normalizeQuantity(BigDecimal value) {
        if (value.stripTrailingZeros().scale() > 4) {
            throw new BadRequestException("Delivery quantity must fit 4 decimal places.");
        }
        BigDecimal normalized = value.setScale(4);
        if (normalized.precision() > 19) {
            throw new BadRequestException("Delivery quantity must fit 4 decimal places.");
        }
        return normalized;
    }

    private void ensureUnique(String tenant, MaterialDelivery delivery) {
        deliveries.findByTenantIgnoreCaseAndReferenceIgnoreCase(tenant, delivery.getReference())
                .filter(existing -> !Objects.equals(existing.getId(), delivery.getId()))
                .ifPresent(existing -> {
                    throw new BadRequestException("A delivery with reference '" + delivery.getReference()
                            + "' already exists.");
                });
    }

    /**
     * The generic batch operations save directly through the repository: route each item through create/update so
     * that validation and tenant isolation apply.
     */
    @Override
    public List<MaterialDelivery> createBatch(String tenant, List<MaterialDelivery> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @Override
    public List<MaterialDelivery> updateBatch(String tenant, List<MaterialDelivery> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @Override
    public void deleteBatch(String tenant, List<MaterialDelivery> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }
}
