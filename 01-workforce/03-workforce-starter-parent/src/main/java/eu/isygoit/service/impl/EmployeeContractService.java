package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.Employee;
import eu.isygoit.model.EmployeeContract;
import eu.isygoit.model.RuleSet;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.repository.EmployeeContractRepository;
import eu.isygoit.repository.EmployeeRepository;
import eu.isygoit.repository.RuleSetRepository;
import eu.isygoit.repository.ScheduleRepository;
import eu.isygoit.service.IEmployeeContractService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@Transactional
@InjectRepository(value = EmployeeContractRepository.class)
@InjectCodeGen(value = NextCodeService.class)
public class EmployeeContractService extends CodeAssignableTenantService<Long, EmployeeContract, EmployeeContractRepository>
        implements IEmployeeContractService {

    private final EmployeeContractRepository contractRepository;
    private final EmployeeRepository employeeRepository;
    private final RuleSetRepository ruleSetRepository;

    public EmployeeContractService(EmployeeContractRepository contractRepository,
                                   EmployeeRepository employeeRepository,
                                   RuleSetRepository ruleSetRepository) {
        this.contractRepository = contractRepository;
        this.employeeRepository = employeeRepository;
        this.ruleSetRepository = ruleSetRepository;
    }

    @Override
    public EmployeeContract create(String tenant, EmployeeContract contract) {
        if (contract != null) {
            contract.setId(null);
        }
        prepare(tenant, contract);
        ensureNoOverlap(tenant, contract);
        return super.create(tenant, contract);
    }

    @Override
    public EmployeeContract update(String tenant, EmployeeContract contract) {
        if (contract == null || contract.getId() == null) {
            throw new BadRequestException("A contract id is required for update.");
        }
        contractRepository.findByTenantIgnoreCaseAndId(tenant, contract.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Contract not found with id: " + contract.getId()));
        prepare(tenant, contract);
        ensureNoOverlap(tenant, contract);
        return super.update(tenant, contract);
    }

    private void prepare(String tenant, EmployeeContract contract) {
        if (contract == null || contract.getEmployee() == null || contract.getEmployee().getId() == null
                || contract.getRuleSet() == null || contract.getRuleSet().getId() == null
                || contract.getStartDate() == null || contract.getFte() == null) {
            throw new BadRequestException("Employee, rule set, start date, and FTE are required.");
        }
        if (contract.getEndDate() != null && contract.getEndDate().isBefore(contract.getStartDate())) {
            throw new BadRequestException("Contract end date cannot be before its start date.");
        }
        if (contract.getFte().compareTo(new BigDecimal("0.001")) < 0
                || contract.getFte().compareTo(BigDecimal.ONE) > 0) {
            throw new BadRequestException("FTE must be greater than 0 and no greater than 1.");
        }
        validateHours(contract.getMinimumHoursPerWeek(), "Minimum");
        validateHours(contract.getMaximumHoursPerWeek(), "Maximum");
        if (contract.getMinimumHoursPerWeek() != null && contract.getMaximumHoursPerWeek() != null
                && contract.getMinimumHoursPerWeek().compareTo(contract.getMaximumHoursPerWeek()) > 0) {
            throw new BadRequestException("Minimum weekly hours cannot exceed maximum weekly hours.");
        }
        if (contract.getHourlyRate() != null && contract.getHourlyRate().signum() < 0) {
            throw new BadRequestException("Hourly rate cannot be negative.");
        }
        Employee employee = employeeRepository.findByTenantIgnoreCaseAndId(tenant, contract.getEmployee().getId())
                .orElseThrow(() -> new BadRequestException("The selected employee is unavailable for this tenant."));
        RuleSet ruleSet = ruleSetRepository.findByTenantIgnoreCaseAndId(tenant, contract.getRuleSet().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected rule set is unavailable for this tenant."));
        contract.setEmployee(employee);
        contract.setRuleSet(ruleSet);
    }

    private void validateHours(BigDecimal hours, String field) {
        if (hours != null && (hours.signum() < 0 || hours.compareTo(new BigDecimal("168")) > 0)) {
            throw new BadRequestException(field + " weekly hours must be between 0 and 168.");
        }
    }

    private void ensureNoOverlap(String tenant, EmployeeContract requested) {
        if (!Boolean.TRUE.equals(requested.getActive())) {
            return;
        }
        List<EmployeeContract> contracts = contractRepository.findByTenantIgnoreCase(tenant);
        boolean overlaps = contracts.stream()
                .filter(existing -> Boolean.TRUE.equals(existing.getActive()))
                .filter(existing -> Objects.equals(existing.getEmployee().getId(), requested.getEmployee().getId()))
                .filter(existing -> !Objects.equals(existing.getId(), requested.getId()))
                .anyMatch(existing -> ContractPeriodOverlap.overlaps(
                        requested.getStartDate(), requested.getEndDate(),
                        existing.getStartDate(), existing.getEndDate()));
        if (overlaps) {
            throw new BadRequestException("This employee already has an active contract during the selected period.");
        }
    }

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(EmployeeContract.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("CON")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    @Override
    public void delete(String tenant, Long id) {
        EmployeeContract contract = contractRepository.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Contract not found with id: " + id));
        contract.setActive(false);
        super.update(tenant, contract);
    }

    @Override
    public void deleteBatch(String tenant, List<EmployeeContract> contracts) {
        for (EmployeeContract contract : contracts) {
            delete(tenant, contract.getId());
        }
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<EmployeeContract> createBatch(String tenant, java.util.List<EmployeeContract> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<EmployeeContract> updateBatch(String tenant, java.util.List<EmployeeContract> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }
}
