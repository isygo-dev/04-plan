package eu.isygoit.ui.plan.aps.views.lines.dialog;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextArea;
import eu.isygoit.dto.data.LineShiftDto;
import eu.isygoit.dto.data.ProductionActualDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ProductionActualFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.plan.aps.views.common.ApsDialogLayout;
import eu.isygoit.ui.plan.aps.views.common.ServiceErrors;
import eu.isygoit.ui.plan.aps.views.lines.ProductionLineView;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.List;

@Slf4j
public final class ProductionActualDialog extends AbstractEditionDialog {

    private final ProductionLineView parent;
    private final ProductionActualFeignService service;
    private final ProductionLineDto line;
    private final DatePicker workDate = new DatePicker();
    private final ComboBox<LineShiftDto> shift = new ComboBox<>();
    private final IntegerField producedQuantity = new IntegerField();
    private final IntegerField scrapQuantity = new IntegerField();
    private final TextArea comment = new TextArea();

    public ProductionActualDialog(ProductionLineView parent, ProductionActualFeignService service,
                                  ProductionLineDto line, Runnable onSuccess) {
        super(I18n.t("aps.actual.dialog.title"), onSuccess);
        this.parent = parent;
        this.service = service;
        this.line = line;
        setOkButtonText(I18n.t("aps.actual.dialog.save"));
        ApsDialogLayout.size(this, ApsDialogLayout.WIDTH_M);
        addContent(buildForm());
    }

    private FormLayout buildForm() {
        workDate.setLabel(I18n.t("aps.actual.field.date"));
        workDate.setValue(LocalDate.now());
        workDate.setRequiredIndicatorVisible(true);
        shift.setLabel(I18n.t("aps.actual.field.shift"));
        List<LineShiftDto> allowedShifts = line.getAllowedShifts() == null
                ? List.of() : line.getAllowedShifts();
        shift.setItems(allowedShifts);
        shift.setItemLabelGenerator(value -> value.getShiftName() == null
                ? String.valueOf(value.getShiftTemplateId()) : value.getShiftName());
        shift.setRequiredIndicatorVisible(true);
        if (allowedShifts.size() == 1) {
            shift.setValue(allowedShifts.get(0));
        }
        producedQuantity.setLabel(I18n.t("aps.actual.field.produced"));
        producedQuantity.setMin(0);
        producedQuantity.setStepButtonsVisible(true);
        producedQuantity.setRequiredIndicatorVisible(true);
        scrapQuantity.setLabel(I18n.t("aps.actual.field.scrap"));
        scrapQuantity.setMin(0);
        scrapQuantity.setStepButtonsVisible(true);
        scrapQuantity.setValue(0);
        comment.setLabel(I18n.t("aps.actual.field.comment"));
        comment.setMaxLength(1000);
        comment.setMaxHeight("8rem");

        FormLayout form = ApsDialogLayout.responsiveForm();
        form.add(workDate, shift, producedQuantity, scrapQuantity, comment);
        return form;
    }

    @Override
    protected boolean onOk() {
        if (workDate.getValue() == null || shift.getValue() == null
                || producedQuantity.getValue() == null || producedQuantity.getValue() < 0
                || scrapQuantity.getValue() == null || scrapQuantity.getValue() < 0) {
            append(I18n.t("aps.actual.error.required"));
            return false;
        }
        parent.showLoading(true);
        try {
            ProductionActualDto actual = new ProductionActualDto();
            actual.setLineId(line.getId());
            actual.setLineCode(line.getCode());
            actual.setLineName(line.getName());
            actual.setWorkDate(workDate.getValue());
            actual.setShiftTemplateId(shift.getValue().getShiftTemplateId());
            actual.setShiftName(shift.getValue().getShiftName());
            actual.setProducedQuantity(producedQuantity.getValue().longValue());
            actual.setScrapQuantity(scrapQuantity.getValue().longValue());
            actual.setComment(comment.getValue());
            ResponseEntity<ProductionActualDto> response = service.create(actual);
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("aps.actual.dialog.save.error",
                        response == null ? I18n.t("aps.error.noResponse") : response.getStatusCode()));
                return false;
            }
            append(I18n.t("aps.actual.dialog.save.success"));
            return true;
        } catch (Exception exception) {
            log.error("Failed to record production actual for line {}", line.getId(), exception);
            append(I18n.t("aps.actual.dialog.save.error",
                    ServiceErrors.detail(exception).orElse(I18n.t("aps.error.noServiceDetails"))));
            return false;
        } finally {
            parent.showLoading(false);
        }
    }
}
