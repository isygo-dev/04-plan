package eu.isygoit.ui.edyra.maintenancesupply.views.schoollife.health.dialog;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.dto.data.StudentHealthEventDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.edyra.maintenancesupply.views.common.MaintenanceSupplyDetailsDialog;
import eu.isygoit.ui.edyra.maintenancesupply.views.common.MaintenanceSupplyDialogLayout;
import eu.isygoit.ui.edyra.maintenancesupply.views.common.MaintenanceSupplyEnumTag;

public final class StudentHealthEventDetailsDialog extends MaintenanceSupplyDetailsDialog {

    public StudentHealthEventDetailsDialog(StudentHealthEventDto dto) {
        super(I18n.t("health.dialog.details.title", dto.getStudentCode()));
        applyWidth(MaintenanceSupplyDialogLayout.WIDTH_M);
        Div details = createDetailGrid();
        addFieldToGrid(details, VaadinIcon.USER, I18n.t("health.field.student"), dash(dto.getStudentCode()));
        addFieldToGrid(details, VaadinIcon.CALENDAR_CLOCK,
                I18n.t("health.field.event-at"), dash(dto.getEventAt()));
        MaintenanceSupplyEnumTag.addDetailField(details, VaadinIcon.TAG,
                I18n.t("health.field.category"), dto.getCategory(), "health.category");
        MaintenanceSupplyEnumTag.addDetailField(details, VaadinIcon.HEART,
                I18n.t("health.field.status"), dto.getStatus(), "health.status");
        addFieldToGrid(details, VaadinIcon.PHONE, I18n.t("health.field.guardian-notified"),
                Boolean.TRUE.equals(dto.getGuardianNotified()) ? I18n.t("common.yes") : I18n.t("common.no"));
        addFieldToGrid(details, VaadinIcon.CALENDAR_CLOCK, I18n.t("health.field.guardian-notified-at"),
                dash(dto.getGuardianNotifiedAt()));
        addFieldToGrid(details, VaadinIcon.CALENDAR, I18n.t("health.field.follow-up-date"),
                dash(dto.getFollowUpDate()));
        addFieldToGrid(details, VaadinIcon.USER_STAR, I18n.t("health.field.handled-by"),
                dash(dto.getHandledBy()));
        addTab(I18n.t("maintenancesupply.dialog.tab.general"),
                createSection(I18n.t("maintenancesupply.dialog.tab.general"), details));
        addAuditTab(dto.getCreatedBy(), dto.getCreateDate(), dto.getUpdatedBy(), dto.getUpdateDate());
    }
}
