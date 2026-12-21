package eu.isygoit.service.impl;

import eu.isygoit.enums.LineDependencyType;
import eu.isygoit.enums.ProductionPriority;
import eu.isygoit.enums.TargetPeriod;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.model.LineDependency;
import eu.isygoit.model.LineMachineNeed;
import eu.isygoit.model.LineNeedMachine;
import eu.isygoit.model.LineShift;
import eu.isygoit.model.ProductionLine;
import eu.isygoit.model.Project;
import eu.isygoit.remote.workforce.WorkforceMachineFeignService;
import eu.isygoit.remote.workforce.WorkforceMachineRef;
import eu.isygoit.remote.workforce.WorkforceShiftTemplateFeignService;
import eu.isygoit.remote.workforce.WorkforceShiftTemplateRef;
import eu.isygoit.remote.workforce.WorkforceSiteFeignService;
import eu.isygoit.remote.workforce.WorkforceSiteRef;
import eu.isygoit.repository.ProductionLineRepository;
import eu.isygoit.repository.ProjectRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.Set;

/**
 * Demonstration data (profile {@code demo} only): the simple factory S1 (3 projects, 5 lines) and the complex factory
 * S2 (8 projects, 19 lines, 45 machines). The data is created by a call made by a signed-in user, so that the Workforce
 * references are validated like any other save. The Workforce objects are found <b>by name</b> (their codes are
 * generated): the site "Usine Démo", the shifts "Matin", "Après-midi" and "Nuit", and the machines "S1-A" .. "S1-E"
 * (S1) or "S2-01" .. "S2-45" (S2) must exist on that site (Workforce demonstration data). Existing projects and lines
 * (same name on the site) are kept, so the call can be repeated.
 */
@Slf4j
@Service
@Profile("demo")
public class ProductionDemoService {

    public static final String SITE_NAME = "Usine Démo";
    private static final List<String> SHIFT_NAMES = List.of("Matin", "Après-midi", "Nuit");
    private static final String NEED_LABEL = "Machine";

    private record ProjectSpec(String name, ProductionPriority priority, String color) {
    }

    private record DependencySpec(String upstream, LineDependencyType type, Integer offset) {
    }

    private record LineSpec(String project, String name, String output, int ratePerShift, long target,
                            TargetPeriod period, List<String> machines, List<DependencySpec> dependencies) {
    }

    private record Scenario(List<ProjectSpec> projects, List<LineSpec> lines) {
    }

    /**
     * Outcome of a seed call.
     */
    public record SeedReport(String scenario, List<String> created, List<String> kept) {
    }

    private final ProjectService projectService;
    private final ProductionLineService lineService;
    private final ProjectRepository projects;
    private final ProductionLineRepository lines;
    private final WorkforceSiteFeignService sites;
    private final WorkforceMachineFeignService machines;
    private final WorkforceShiftTemplateFeignService shifts;

    public ProductionDemoService(ProjectService projectService, ProductionLineService lineService,
                                 ProjectRepository projects, ProductionLineRepository lines,
                                 WorkforceSiteFeignService sites, WorkforceMachineFeignService machines,
                                 WorkforceShiftTemplateFeignService shifts) {
        this.projectService = projectService;
        this.lineService = lineService;
        this.projects = projects;
        this.lines = lines;
        this.sites = sites;
        this.machines = machines;
        this.shifts = shifts;
    }

    public SeedReport seed(String tenant, String scenarioName) {
        String name = scenarioName == null ? "" : scenarioName.trim().toUpperCase(Locale.ROOT);
        Scenario scenario = switch (name) {
            case "S1" -> simpleFactory();
            case "S2" -> complexFactory();
            default -> throw new BadRequestException("The scenario must be S1 or S2.");
        };

        WorkforceSiteRef site = find(sites.findAllList().getBody(), WorkforceSiteRef::getName, SITE_NAME);
        if (site == null) {
            throw new BadRequestException("The Workforce site '" + SITE_NAME + "' does not exist.");
        }
        Map<String, WorkforceShiftTemplateRef> shiftsByName = new HashMap<>();
        for (WorkforceShiftTemplateRef shift : nullToEmpty(shifts.findAllList().getBody())) {
            if (shift.getSite() != null && Objects.equals(shift.getSite().getId(), site.getId())
                    && shift.getName() != null) {
                shiftsByName.put(shift.getName().toLowerCase(Locale.ROOT), shift);
            }
        }
        Map<String, WorkforceMachineRef> machinesByName = new HashMap<>();
        for (WorkforceMachineRef machine : nullToEmpty(machines.findAllList().getBody())) {
            if (machine.getSite() != null && Objects.equals(machine.getSite().getId(), site.getId())
                    && machine.getName() != null) {
                machinesByName.put(machine.getName().toLowerCase(Locale.ROOT), machine);
            }
        }

        Set<String> missing = new TreeSet<>();
        SHIFT_NAMES.stream().filter(n -> !shiftsByName.containsKey(n.toLowerCase(Locale.ROOT)))
                .forEach(n -> missing.add("shift " + n));
        scenario.lines().stream().flatMap(line -> line.machines().stream())
                .filter(n -> !machinesByName.containsKey(n.toLowerCase(Locale.ROOT)))
                .forEach(n -> missing.add("machine " + n));
        if (!missing.isEmpty()) {
            throw new BadRequestException("The Workforce demonstration data is incomplete; missing on site '"
                    + SITE_NAME + "': " + String.join(", ", missing) + ".");
        }

        List<String> created = new ArrayList<>();
        List<String> kept = new ArrayList<>();
        Map<String, Project> projectsByName = new HashMap<>();
        for (ProjectSpec spec : scenario.projects()) {
            Project existing = projects.findByTenantIgnoreCaseAndSiteIdAndNameIgnoreCase(tenant, site.getId(),
                    spec.name()).orElse(null);
            if (existing != null) {
                projectsByName.put(spec.name(), existing);
                kept.add("project " + spec.name());
                continue;
            }
            Project project = projectService.create(tenant, Project.builder().tenant(tenant).name(spec.name())
                    .priority(spec.priority()).color(spec.color()).siteId(site.getId()).active(true).build());
            projectsByName.put(spec.name(), project);
            created.add("project " + spec.name());
        }

        Map<String, ProductionLine> linesByName = new HashMap<>();
        for (LineSpec spec : scenario.lines()) {
            ProductionLine existing = lines.findByTenantIgnoreCaseAndSiteIdAndNameIgnoreCase(tenant, site.getId(),
                    spec.name()).orElse(null);
            if (existing != null) {
                linesByName.put(spec.name(), existing);
                kept.add("line " + spec.name());
                continue;
            }
            ProductionLine line = lineService.create(tenant,
                    buildLine(tenant, spec, projectsByName, linesByName, machinesByName, shiftsByName));
            linesByName.put(spec.name(), line);
            created.add("line " + spec.name());
        }
        log.info("Production demonstration {} seeded for tenant {}: {} created, {} kept", name, tenant,
                created.size(), kept.size());
        return new SeedReport(name, created, kept);
    }

    private ProductionLine buildLine(String tenant, LineSpec spec, Map<String, Project> projectsByName,
                                     Map<String, ProductionLine> linesByName,
                                     Map<String, WorkforceMachineRef> machinesByName,
                                     Map<String, WorkforceShiftTemplateRef> shiftsByName) {
        List<LineNeedMachine> needMachines = new ArrayList<>();
        for (String machineName : spec.machines()) {
            WorkforceMachineRef machine = machinesByName.get(machineName.toLowerCase(Locale.ROOT));
            needMachines.add(new LineNeedMachine(NEED_LABEL, machine.getId(), machine.getCode(), machine.getName(),
                    100));
        }
        List<LineShift> allowedShifts = new ArrayList<>();
        for (String shiftName : SHIFT_NAMES) {
            WorkforceShiftTemplateRef shift = shiftsByName.get(shiftName.toLowerCase(Locale.ROOT));
            allowedShifts.add(new LineShift(shift.getId(), shift.getName()));
        }
        List<LineDependency> dependencies = new ArrayList<>();
        for (DependencySpec dependency : spec.dependencies()) {
            ProductionLine upstream = linesByName.get(dependency.upstream());
            dependencies.add(new LineDependency(upstream.getId(), upstream.getCode(), upstream.getName(),
                    dependency.type(), dependency.offset(), null, null, null));
        }
        return ProductionLine.builder().tenant(tenant).project(projectsByName.get(spec.project()))
                .name(spec.name()).outputLabel(spec.output()).ratePerShift(spec.ratePerShift())
                .targetQuantity(spec.target()).targetPeriod(spec.period()).yieldPercent(100)
                .machineNeeds(new ArrayList<>(List.of(new LineMachineNeed(NEED_LABEL, 1))))
                .needMachines(needMachines).allowedShifts(allowedShifts).dependencies(dependencies)
                .active(true).build();
    }

    private static <T> T find(List<T> values, java.util.function.Function<T, String> name, String wanted) {
        return nullToEmpty(values).stream()
                .filter(value -> name.apply(value) != null && name.apply(value).equalsIgnoreCase(wanted))
                .findFirst().orElse(null);
    }

    private static <T> List<T> nullToEmpty(List<T> values) {
        return values == null ? List.of() : values;
    }

    /**
     * S1: 3 projects, 5 lines. C needs A and B in the same shift; E starts one shift after C. Targets are per day.
     */
    private Scenario simpleFactory() {
        String p1 = "P1 – Fabrication de composants";
        String p2 = "P2 – Pièces métalliques";
        String p3 = "P3 – Contrôle et conditionnement";
        List<ProjectSpec> projectSpecs = List.of(
                new ProjectSpec(p1, ProductionPriority.HIGH, "#1F77B4"),
                new ProjectSpec(p2, ProductionPriority.NORMAL, "#FF7F0E"),
                new ProjectSpec(p3, ProductionPriority.NORMAL, "#2CA02C"));
        String a = "S1 A – Préparation";
        String b = "S1 B – Transformation";
        String c = "S1 C – Assemblage final";
        List<LineSpec> lineSpecs = List.of(
                new LineSpec(p1, a, "composant", 400, 1000, TargetPeriod.DAY, List.of("S1-A"), List.of()),
                new LineSpec(p1, b, "composant", 300, 800, TargetPeriod.DAY, List.of("S1-B"), List.of()),
                new LineSpec(p1, c, "produit", 250, 700, TargetPeriod.DAY, List.of("S1-C"), List.of(
                        new DependencySpec(a, LineDependencyType.SIMULTANEOUS, null),
                        new DependencySpec(b, LineDependencyType.SIMULTANEOUS, null))),
                new LineSpec(p2, "S1 D – Découpe", "pièce", 200, 500, TargetPeriod.DAY, List.of("S1-D"), List.of()),
                new LineSpec(p3, "S1 E – Contrôle qualité", "unité", 250, 600, TargetPeriod.DAY, List.of("S1-E"),
                        List.of(new DependencySpec(c, LineDependencyType.TEMPORAL, 1))));
        return new Scenario(projectSpecs, lineSpecs);
    }

    private record ChainDef(String code, int project, String label, int rate, long target, List<String> after) {
    }

    private static ChainDef chain(String code, int project, String label, int rate, long target, String... after) {
        return new ChainDef(code, project, label, rate, target, List.of(after));
    }

    /**
     * S2: 8 projects, 19 lines (the 15 lines of P1 to P4 and one line for each of P5 to P8), 45 machines. Each line may
     * use two machines of its own and one machine shared with other lines. Targets are per week. A dependency is written
     * "CODE:SHIFTS" (the upstream line and the delay in shifts); the quantity dependency of the scenario is approximated
     * by a temporal one until the stock model exists.
     */
    private Scenario complexFactory() {
        List<ProjectSpec> projectSpecs = List.of(
                new ProjectSpec("P1 – Moteurs électriques", ProductionPriority.CRITICAL, "#1F77B4"),
                new ProjectSpec("P2 – Cartes électroniques", ProductionPriority.HIGH, "#FF7F0E"),
                new ProjectSpec("P3 – Boîtiers métalliques", ProductionPriority.NORMAL, "#2CA02C"),
                new ProjectSpec("P4 – Systèmes industriels", ProductionPriority.CRITICAL, "#D62728"),
                new ProjectSpec("P5 – Pièces plastiques", ProductionPriority.NORMAL, "#9467BD"),
                new ProjectSpec("P6 – Composants hydrauliques", ProductionPriority.NORMAL, "#8C564B"),
                new ProjectSpec("P7 – Réparation et reconditionnement", ProductionPriority.LOW, "#E377C2"),
                new ProjectSpec("P8 – Emballage et expédition", ProductionPriority.HIGH, "#7F7F7F"));
        List<ChainDef> chains = List.of(
                chain("A1", 0, "Préparation des composants", 120, 2000),
                chain("A2", 0, "Usinage", 120, 2000, "A1:1"),
                chain("A3", 0, "Bobinage", 120, 2000, "A1:1"),
                chain("A4", 0, "Assemblage final", 120, 2000, "A2:1", "A3:1"),
                chain("A5", 0, "Tests et contrôle qualité", 120, 2000, "A4:1"),
                chain("B1", 1, "Préparation des circuits", 250, 5000),
                chain("B2", 1, "Soudure électronique", 250, 5000, "B1:1"),
                chain("B3", 1, "Tests électroniques", 250, 5000, "B2:1"),
                chain("C1", 2, "Découpe laser", 80, 1500),
                chain("C2", 2, "Pliage et formage", 80, 1500, "C1:1"),
                chain("C3", 2, "Peinture industrielle", 80, 1500, "C2:1"),
                chain("D1", 3, "Préparation mécanique", 25, 400),
                chain("D2", 3, "Assemblage électromécanique", 25, 400, "D1:1", "A5:1", "B3:1", "C3:2"),
                chain("D3", 3, "Calibration", 25, 400, "D2:1"),
                chain("D4", 3, "Contrôle final", 25, 400, "D3:1"),
                chain("E1", 4, "Injection plastique", 160, 3000),
                chain("F1", 5, "Composants hydrauliques", 60, 1000),
                chain("G1", 6, "Réparation et reconditionnement", 20, 300),
                chain("H1", 7, "Emballage, étiquetage et expédition", 25, 400, "D4:1"));

        Map<String, String> nameByCode = new HashMap<>();
        for (ChainDef chain : chains) {
            nameByCode.put(chain.code(), "S2 " + chain.code() + " – " + chain.label());
        }
        List<LineSpec> lineSpecs = new ArrayList<>();
        for (int k = 0; k < chains.size(); k++) {
            ChainDef chain = chains.get(k);
            Set<String> machineNames = new java.util.LinkedHashSet<>();
            machineNames.add(machineName((3 * k) % 45));
            machineNames.add(machineName((3 * k + 1) % 45));
            machineNames.add(machineName(44 - (k % 5)));
            List<DependencySpec> dependencies = new ArrayList<>();
            for (String after : chain.after()) {
                String[] parts = after.split(":");
                dependencies.add(new DependencySpec(nameByCode.get(parts[0]), LineDependencyType.TEMPORAL,
                        Integer.valueOf(parts[1])));
            }
            lineSpecs.add(new LineSpec(projectSpecs.get(chain.project()).name(), nameByCode.get(chain.code()),
                    "pièce", chain.rate(), chain.target(), TargetPeriod.WEEK, new ArrayList<>(machineNames),
                    dependencies));
        }
        return new Scenario(projectSpecs, lineSpecs);
    }

    private static String machineName(int index) {
        return String.format(Locale.ROOT, "S2-%02d", index + 1);
    }
}
