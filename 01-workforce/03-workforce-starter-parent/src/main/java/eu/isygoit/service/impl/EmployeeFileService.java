package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectCodeGenKms;
import eu.isygoit.annotation.InjectDmsLinkedFileService;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.FileTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.Employee;
import eu.isygoit.model.EmployeeFile;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.remote.dms.DmsLinkedFileFeignService;
import eu.isygoit.remote.kms.KmsIncrementalKeyFeignService;
import eu.isygoit.repository.EmployeeRepository;
import eu.isygoit.service.IEmployeeFileService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Single-file service implementation for {@link Employee}.
 * <p>
 * Mirrors {@link InstitutionFileService} for consistency across the workforce domain.
 */
@Slf4j
@Service
@Transactional
@InjectCodeGen(value = NextCodeService.class)
@InjectCodeGenKms(value = KmsIncrementalKeyFeignService.class)
@InjectDmsLinkedFileService(value = DmsLinkedFileFeignService.class)
@InjectRepository(value = EmployeeRepository.class)
public class EmployeeFileService
        extends FileTenantService<Long, Employee, EmployeeRepository>
        implements IEmployeeFileService {

    @Override
    protected String getUploadDirectory() {
        return "/Employee/file";
    }

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.DEFAULT_TENANT_NAME)
                .entity(EmployeeFile.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("EMF")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public Employee create(String tenant, Employee value) {
        if (value != null) {
            value.setId(null);
        }
        return super.create(tenant, value);
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Employee> createBatch(String tenant, java.util.List<Employee> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<Employee> updateBatch(String tenant, java.util.List<Employee> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public void deleteBatch(String tenant, java.util.List<Employee> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }
}
