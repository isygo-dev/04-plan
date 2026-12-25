package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CrudTenantService;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.Annex;
import eu.isygoit.repository.AnnexRepository;
import eu.isygoit.service.IAnnexService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * The type Annex service.
 */
@Service
@Transactional
@InjectRepository(value = AnnexRepository.class)
public class AnnexService extends CrudTenantService<Long, Annex, AnnexRepository> implements IAnnexService {

    @Override
    public List<Annex> findAnnexByTableCode(String code) {
        return repository().findByTableCode(code);
    }

    @Override
    public List<Annex> findAnnexByTableCodeAndRef(String code, String reference) {
        List<Annex> annexes = repository().findByTableCodeAndReference(code, reference);
        if (!annexes.isEmpty()) {
            return annexes;
        } else {
            throw new ObjectNotFoundException("Annex not found with code and reference: " + code + " " + reference);
        }
    }

    @Override
    public List<String> findDistinctTableCodes() {
        return repository().findDistinctTableCodes();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public Annex create(String tenant, Annex value) {
        if (value != null) {
            value.setId(null);
        }
        return super.create(tenant, value);
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Annex> createBatch(String tenant, java.util.List<Annex> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Annex> updateBatch(String tenant, java.util.List<Annex> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public void deleteBatch(String tenant, java.util.List<Annex> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }
}
