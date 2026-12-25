package eu.isygoit.ui.plan.aps.views.lines.dialog;

import eu.isygoit.dto.data.LineDependencyDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.enums.LineDependencyType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ProductionLineFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.plan.aps.views.common.ApsDialogLayout;
import eu.isygoit.ui.plan.aps.views.common.ServiceErrors;
import eu.isygoit.ui.plan.aps.views.lines.LineDependenciesEditor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Edits only the dependencies of a production line, from the flow diagram. The whole line is saved, as the service
 * expects.
 */
@Slf4j
public final class LineDependencyDialog extends AbstractEditionDialog {

    private final ProductionLineFeignService service;
    private final ProductionLineDto line;
    private final LineDependenciesEditor editor = new LineDependenciesEditor();

    public LineDependencyDialog(ProductionLineFeignService service, ProductionLineDto line,
                                List<ProductionLineDto> allLines, ProductionLineDto newUpstream, Runnable onSuccess) {
        super(I18n.t("aps.line.flow.dependencies.title", line.getName()), onSuccess);
        this.service = service;
        this.line = line;
        setOkButtonText(I18n.t("aps.line.dialog.save"));
        ApsDialogLayout.size(this, ApsDialogLayout.WIDTH_L);
        editor.setCandidates(allLines.stream()
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .filter(value -> Objects.equals(value.getSiteId(), line.getSiteId()))
                .filter(value -> !Objects.equals(value.getId(), line.getId()))
                .toList());
        List<LineDependencyDto> dependencies = new ArrayList<>(
                line.getDependencies() == null ? List.of() : line.getDependencies());
        if (newUpstream != null && dependencies.stream()
                .noneMatch(value -> Objects.equals(value.getUpstreamLineId(), newUpstream.getId()))) {
            LineDependencyDto proposed = new LineDependencyDto();
            proposed.setUpstreamLineId(newUpstream.getId());
            proposed.setUpstreamLineCode(newUpstream.getCode());
            proposed.setUpstreamLineName(newUpstream.getName());
            proposed.setType(LineDependencyType.SEQUENTIAL);
            proposed.setShiftOffset(0);
            dependencies.add(proposed);
        }
        editor.setValue(dependencies);
        addContent(editor);
    }

    @Override
    protected boolean onOk() {
        editor.showError(null);
        Optional<String> problem = editor.validate();
        if (problem.isPresent()) {
            append(problem.get());
            return false;
        }
        List<LineDependencyDto> previous = line.getDependencies();
        boolean saved = false;
        try {
            line.setDependencies(editor.getValue());
            ResponseEntity<ProductionLineDto> response = service.update(line.getId(), line);
            saved = response != null && response.getStatusCode().is2xxSuccessful();
            if (!saved) {
                append(I18n.t("aps.line.dialog.save.error",
                        response == null ? I18n.t("aps.error.noResponse") : response.getStatusCode()));
                return false;
            }
            append(I18n.t("aps.line.dialog.save.success"));
            return true;
        } catch (Exception exception) {
            log.error("Failed to save the dependencies of the production line", exception);
            String message = ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails"));
            // for example a dependency cycle refused by the service
            editor.showError(message);
            append(I18n.t("aps.line.dialog.save.error", message));
            return false;
        } finally {
            if (!saved) {
                line.setDependencies(previous);
            }
        }
    }
}
