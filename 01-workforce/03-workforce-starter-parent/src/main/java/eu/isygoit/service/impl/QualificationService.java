package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.Qualification;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.repository.QualificationRepository;
import eu.isygoit.repository.ScheduleRepository;
import eu.isygoit.service.IQualificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@Transactional
@InjectRepository(value = QualificationRepository.class)
@InjectCodeGen(value = NextCodeService.class)
public class QualificationService
        extends CodeAssignableTenantService<Long, Qualification, QualificationRepository>
        implements IQualificationService {

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(Qualification.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("QLF")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    @Override
    public void delete(String tenant, Long id) {
        Qualification qualification = findById(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Qualification not found with id: " + id));
        if (Boolean.TRUE.equals(qualification.getActive())) {
            qualification.setActive(false);
            super.update(tenant, qualification);
            log.info("Deactivated qualification {} for tenant {}", id, tenant);
        }
    }

    @Override
    public void deleteBatch(String tenant, List<Qualification> qualifications) {
        for (Qualification qualification : qualifications) {
            delete(tenant, qualification.getId());
        }
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public Qualification create(String tenant, Qualification value) {
        if (value != null) {
            value.setId(null);
        }
        return super.create(tenant, value);
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Qualification> createBatch(String tenant, java.util.List<Qualification> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Qualification> updateBatch(String tenant, java.util.List<Qualification> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }
}
