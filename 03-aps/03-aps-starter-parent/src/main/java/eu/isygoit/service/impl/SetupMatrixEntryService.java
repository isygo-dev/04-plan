package eu.isygoit.service.impl;

import eu.isygoit.dto.data.SetupMatrixEntryDto;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.filter.QueryCriteria;
import eu.isygoit.helper.CriteriaHelper;
import eu.isygoit.model.ProductionLine;
import eu.isygoit.model.SetupMatrixEntry;
import eu.isygoit.repository.ProductionLineRepository;
import eu.isygoit.repository.SetupMatrixEntryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
public class SetupMatrixEntryService {

    private final SetupMatrixEntryRepository entries;
    private final ProductionLineRepository lines;
    private final WorkforceReferenceService workforce;

    public SetupMatrixEntryService(SetupMatrixEntryRepository entries, ProductionLineRepository lines,
                                   WorkforceReferenceService workforce) {
        this.entries = entries;
        this.lines = lines;
        this.workforce = workforce;
    }

    @Transactional(readOnly = true)
    public List<SetupMatrixEntryDto> list(String tenant, Long siteId) {
        if (siteId == null) {
            throw new BadRequestException("A site is required to read the setup matrix.");
        }
        return entries.findByTenantIgnoreCaseAndSiteIdOrderByFromClassAscToClassAsc(tenant, siteId).stream()
                .map(SetupMatrixEntryService::toDto).toList();
    }

    @Transactional(readOnly = true)
    public Page<SetupMatrixEntryDto> findAllFilteredByCriteria(String tenant, Long siteId, String criteria,
                                                                Integer page, Integer size) {
        if (siteId == null) {
            throw new BadRequestException("A site is required to read the setup matrix.");
        }
        int pageNumber = page == null || page < 0 ? 0 : page;
        int pageSize = size == null || size <= 0 ? 20 : Math.min(size, 100);
        List<QueryCriteria> parsedCriteria = CriteriaHelper.convertSqlWhereToCriteria(criteria);
        Specification<SetupMatrixEntry> specification = CriteriaHelper.<SetupMatrixEntry>buildSpecification(
                        tenant, parsedCriteria, SetupMatrixEntry.class)
                .and((root, query, criteriaBuilder) ->
                        criteriaBuilder.equal(root.get("siteId"), siteId));
        PageRequest pageRequest = PageRequest.of(pageNumber, pageSize,
                Sort.by(Sort.Order.asc("fromClass"), Sort.Order.asc("toClass")));
        return entries.findAll(specification, pageRequest).map(SetupMatrixEntryService::toDto);
    }

    public SetupMatrixEntryDto create(String tenant, SetupMatrixEntryDto request) {
        SetupMatrixEntry entry = new SetupMatrixEntry();
        entry.setTenant(tenant);
        apply(tenant, entry, request);
        return toDto(entries.save(entry));
    }

    public SetupMatrixEntryDto update(String tenant, Long id, SetupMatrixEntryDto request) {
        SetupMatrixEntry entry = entries.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Setup matrix entry not found."));
        apply(tenant, entry, request);
        return toDto(entries.save(entry));
    }

    public void delete(String tenant, Long id) {
        SetupMatrixEntry entry = entries.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Setup matrix entry not found."));
        entries.delete(entry);
    }

    private void apply(String tenant, SetupMatrixEntry entry, SetupMatrixEntryDto request) {
        if (request == null || request.getSiteId() == null) {
            throw new BadRequestException("A setup matrix site is required.");
        }
        String from = normalizeClass(request.getFromClass(), "from");
        String to = normalizeClass(request.getToClass(), "to");
        if (request.getSetupMinutes() == null || request.getSetupMinutes() < 0) {
            throw new BadRequestException("Setup time must be zero or greater.");
        }
        SiteDto site = workforce.requireActiveSite(request.getSiteId());
        Set<String> setupClasses = lines.findByTenantIgnoreCaseAndSiteId(tenant, request.getSiteId()).stream()
                .filter(line -> Boolean.TRUE.equals(line.getActive()))
                .map(ProductionLine::getSetupClass)
                .filter(value -> value != null && !value.isBlank())
                .map(value -> value.trim().toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());
        if (!setupClasses.contains(from.toUpperCase(Locale.ROOT))
                || !setupClasses.contains(to.toUpperCase(Locale.ROOT))) {
            throw new BadRequestException("Both setup classes must be used by active production lines on the site.");
        }
        entries.findByTenantIgnoreCaseAndSiteIdAndFromClassIgnoreCaseAndToClassIgnoreCase(
                        tenant, request.getSiteId(), from, to)
                .filter(existing -> !Objects.equals(existing.getId(), entry.getId()))
                .ifPresent(existing -> {
                    throw new BadRequestException("A setup time already exists for this class transition.");
                });
        entry.setSiteId(site.getId());
        entry.setFromClass(from);
        entry.setToClass(to);
        entry.setSetupMinutes(request.getSetupMinutes());
    }

    private static String normalizeClass(String value, String label) {
        if (value == null || value.isBlank() || value.trim().length() > 50) {
            throw new BadRequestException("The " + label + " setup class is required and must be at most 50 characters.");
        }
        return value.trim();
    }

    private static SetupMatrixEntryDto toDto(SetupMatrixEntry entry) {
        return new SetupMatrixEntryDto(entry.getId(), entry.getSiteId(), entry.getFromClass(), entry.getToClass(),
                entry.getSetupMinutes());
    }
}
