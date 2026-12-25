package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.OptimizationProfile;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.repository.OptimizationProfileRepository;
import eu.isygoit.repository.ScheduleRepository;
import eu.isygoit.service.IOptimizationProfileService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@Transactional
@InjectCodeGen(value = NextCodeService.class)
@InjectRepository(value = OptimizationProfileRepository.class)
public class OptimizationProfileService
        extends CodeAssignableTenantService<Long, OptimizationProfile, OptimizationProfileRepository>
        implements IOptimizationProfileService {

    private static final String BALANCED = "BALANCED";
    private static final String DEADLINES_FIRST = "DEADLINES_FIRST";
    private static final String COSTS_FIRST = "COSTS_FIRST";

    private final OptimizationProfileRepository optimizationProfileRepository;
    private final ScheduleRepository scheduleRepository;

    public OptimizationProfileService(OptimizationProfileRepository optimizationProfileRepository,
                                      ScheduleRepository scheduleRepository) {
        this.optimizationProfileRepository = optimizationProfileRepository;
        this.scheduleRepository = scheduleRepository;
    }

    @Override
    public OptimizationProfile create(String tenant, OptimizationProfile profile) {
        if (profile != null) {
            profile.setId(null);
        }
        validate(profile);
        if (Boolean.TRUE.equals(profile.getDefaultProfile())) {
            clearDefault(tenant, null);
        }
        profile.setPresetKey(null);
        synchronizeDefaultTenant(tenant, profile);
        return super.create(tenant, profile);
    }

    @Override
    public OptimizationProfile update(String tenant, OptimizationProfile profile) {
        if (profile == null || profile.getId() == null) {
            throw new BadRequestException("An optimization-profile id is required for update.");
        }
        OptimizationProfile current = optimizationProfileRepository.findByTenantIgnoreCaseAndId(tenant, profile.getId())
                .orElseThrow(() -> new ObjectNotFoundException(
                        "Optimization profile not found with id: " + profile.getId()));
        validate(profile);
        if (Boolean.TRUE.equals(current.getDefaultProfile()) && Boolean.FALSE.equals(profile.getDefaultProfile())) {
            throw new BadRequestException("Choose another optimization profile as default before clearing this one.");
        }
        boolean makeDefault = profile.getDefaultProfile() == null
                ? Boolean.TRUE.equals(current.getDefaultProfile()) : Boolean.TRUE.equals(profile.getDefaultProfile());
        if (makeDefault) {
            clearDefault(tenant, current.getId());
        }
        current.setName(profile.getName());
        current.setDeadlines(profile.getDeadlines());
        current.setTargets(profile.getTargets());
        current.setMachineUse(profile.getMachineUse());
        current.setSkillUse(profile.getSkillUse());
        current.setWorkloadBalance(profile.getWorkloadBalance());
        current.setOvertime(profile.getOvertime());
        current.setSetups(profile.getSetups());
        current.setPreferences(profile.getPreferences());
        current.setCost(profile.getCost());
        current.setDefaultProfile(makeDefault);
        synchronizeDefaultTenant(tenant, current);
        return super.update(tenant, current);
    }

    @Override
    public List<OptimizationProfile> presets(String tenant) {
        ensurePresets(tenant);
        return optimizationProfileRepository.findAllByTenantIgnoreCaseOrderByNameAsc(tenant);
    }

    @Override
    public OptimizationProfile defaultProfile(String tenant) {
        ensurePresets(tenant);
        return optimizationProfileRepository.findByTenantIgnoreCaseAndDefaultProfileTrue(tenant)
                .orElseThrow(() -> new ObjectNotFoundException("No default optimization profile exists for tenant."));
    }

    @Override
    @Transactional(readOnly = true)
    public OptimizationProfile profile(String tenant, Long id) {
        return optimizationProfileRepository.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Optimization profile not found with id: " + id));
    }

    @Override
    public void delete(String tenant, Long id) {
        OptimizationProfile profile = optimizationProfileRepository.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Optimization profile not found with id: " + id));
        if (scheduleRepository.existsByTenantIgnoreCaseAndOptimizationProfile_Id(tenant, id)) {
            throw new BadRequestException("An optimization profile used by a schedule cannot be deleted.");
        }
        if (Boolean.TRUE.equals(profile.getDefaultProfile())) {
            throw new BadRequestException("The default optimization profile cannot be deleted.");
        }
        super.delete(tenant, id);
    }

    private void ensurePresets(String tenant) {
        createPreset(tenant, BALANCED, "Balanced", 6,
                6, 4, 6, 6, 3, 4, 5, 3);
        createPreset(tenant, DEADLINES_FIRST, "Deadlines first", 10, 10, 3, 6, 6, 4, 3, 5, 2);
        createPreset(tenant, COSTS_FIRST, "Costs first", 4, 6, 2, 3, 5, 2, 4, 3, 10);
        if (optimizationProfileRepository.findByTenantIgnoreCaseAndDefaultProfileTrue(tenant).isEmpty()) {
            OptimizationProfile balanced = optimizationProfileRepository
                    .findByTenantIgnoreCaseAndPresetKey(tenant, BALANCED)
                    .orElseThrow(() -> new ObjectNotFoundException("The balanced preset could not be created."));
            balanced.setDefaultProfile(true);
            synchronizeDefaultTenant(tenant, balanced);
            optimizationProfileRepository.save(balanced);
        }
    }

    private void createPreset(String tenant, String key, String name, int deadlines, int targets,
                              int machineUse, int skillUse, int workloadBalance, int overtime,
                              int setups, int preferences, int cost) {
        if (optimizationProfileRepository.findByTenantIgnoreCaseAndPresetKey(tenant, key).isPresent()) {
            return;
        }
        OptimizationProfile profile = OptimizationProfile.builder()
                .tenant(tenant)
                .name(name)
                .presetKey(key)
                .defaultProfile(false)
                .deadlines(deadlines)
                .targets(targets)
                .machineUse(machineUse)
                .skillUse(skillUse)
                .workloadBalance(workloadBalance)
                .overtime(overtime)
                .setups(setups)
                .preferences(preferences)
                .cost(cost)
                .build();
        super.create(tenant, profile);
    }

    private void clearDefault(String tenant, Long exceptId) {
        optimizationProfileRepository.findByTenantIgnoreCaseAndDefaultProfileTrue(tenant)
                .filter(current -> !current.getId().equals(exceptId))
                .ifPresent(current -> {
                    current.setDefaultProfile(false);
                    current.setDefaultTenant(null);
                    optimizationProfileRepository.save(current);
                });
    }

    private void synchronizeDefaultTenant(String tenant, OptimizationProfile profile) {
        profile.setDefaultTenant(Boolean.TRUE.equals(profile.getDefaultProfile()) ? tenant : null);
    }

    private void validate(OptimizationProfile profile) {
        if (profile == null || profile.getName() == null || profile.getName().isBlank()) {
            throw new BadRequestException("An optimization-profile name is required.");
        }
        Integer[] weights = {profile.getDeadlines(), profile.getTargets(), profile.getMachineUse(),
                profile.getSkillUse(), profile.getWorkloadBalance(), profile.getOvertime(), profile.getSetups(),
                profile.getPreferences(), profile.getCost()};
        if (java.util.Arrays.stream(weights).anyMatch(weight -> weight == null || weight < 0 || weight > 10)) {
            throw new BadRequestException("Every optimization-profile weight must be between 0 and 10.");
        }
    }

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(OptimizationProfile.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("OPT")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    /* The generic batch operations bypass create/update: route each item through them. */
    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<OptimizationProfile> createBatch(String tenant, java.util.List<OptimizationProfile> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public java.util.List<OptimizationProfile> updateBatch(String tenant, java.util.List<OptimizationProfile> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @org.springframework.transaction.annotation.Transactional
    @Override
    public void deleteBatch(String tenant, java.util.List<OptimizationProfile> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }
}
