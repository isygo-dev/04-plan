package eu.isygoit.ui.plan.workforce.views.schedules;

import java.util.List;
import java.util.Objects;

/** One hue per project, graded from dark to light over the phases (lines) of the project. */
final class ProjectColors {

    private static final int DARKEST = 24;
    /** White text stays readable up to this lightness. */
    private static final int LIGHTEST = 50;
    private static final int SINGLE = 40;

    private ProjectColors() {
    }

    /** Phases are ranked by line id, which follows the order in which the chain was defined. */
    static String phase(Long projectId, Long lineId, List<Long> projectLineIds) {
        List<Long> phases = projectLineIds.stream().filter(Objects::nonNull).distinct().sorted().toList();
        int rank = phases.indexOf(lineId);
        int lightness = rank < 0 || phases.size() < 2 ? SINGLE
                : DARKEST + rank * (LIGHTEST - DARKEST) / (phases.size() - 1);
        return hsl(projectId, lightness);
    }

    static String project(Long projectId) {
        return hsl(projectId, SINGLE);
    }

    /** Legend swatch: the whole range of the project. */
    static String gradient(Long projectId) {
        return "linear-gradient(90deg, " + hsl(projectId, DARKEST) + ", " + hsl(projectId, LIGHTEST) + ")";
    }

    private static String hsl(Long projectId, int lightness) {
        // Golden angle: consecutive ids get clearly different hues.
        int hue = Math.floorMod(Objects.hashCode(projectId) * 137, 360);
        return "hsl(" + hue + ", 65%, " + lightness + "%)";
    }
}
