package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.Site;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.repository.SiteRepository;
import eu.isygoit.service.ISiteService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@Transactional
@InjectCodeGen(value = NextCodeService.class)
@InjectRepository(value = SiteRepository.class)
public class SiteService extends CodeAssignableTenantService<Long, Site, SiteRepository>
        implements ISiteService {

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(Site.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("SIT")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    @Override
    @Transactional
    public void delete(String tenant, Long id) {
        Site site = findById(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Site not found with id: " + id));
        if (Boolean.TRUE.equals(site.getActive())) {
            site.setActive(false);
            super.update(tenant, site);
            log.info("Deactivated site {} for tenant {}", id, tenant);
        }
    }

    @Override
    @Transactional
    public void deleteBatch(String tenant, List<Site> sites) {
        for (Site site : sites) {
            delete(tenant, site.getId());
        }
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public Site create(String tenant, Site value) {
        if (value != null) {
            value.setId(null);
        }
        return super.create(tenant, value);
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Site> createBatch(String tenant, java.util.List<Site> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Site> updateBatch(String tenant, java.util.List<Site> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }
}
