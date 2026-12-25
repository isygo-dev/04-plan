package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CrudTenantService;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.repository.AppNextCodeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The type App next code service.
 */
@Service
@Transactional
@InjectRepository(value = AppNextCodeRepository.class)
public class AppNextCodeService extends CrudTenantService<Long, AppNextCode, AppNextCodeRepository> {

    @org.springframework.transaction.annotation.Transactional
    @Override
    public AppNextCode create(String tenant, AppNextCode value) {
        if (value != null) {
            value.setId(null);
        }
        return super.create(tenant, value);
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<AppNextCode> createBatch(String tenant, java.util.List<AppNextCode> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<AppNextCode> updateBatch(String tenant, java.util.List<AppNextCode> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public void deleteBatch(String tenant, java.util.List<AppNextCode> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }
}
