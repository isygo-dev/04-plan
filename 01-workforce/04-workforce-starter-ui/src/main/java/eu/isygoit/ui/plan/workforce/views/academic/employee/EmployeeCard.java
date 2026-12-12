package eu.isygoit.ui.plan.workforce.views.academic.employee;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import eu.isygoit.api.EmployeeImageServiceApi;
import eu.isygoit.dto.data.EmployeeMinDto;
import eu.isygoit.enums.IEnumEmployeeStatus;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.card.ProfileCard;
import eu.isygoit.ui.common.component.PhoneField;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceGridColumns;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardIcons;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * Card view for a single {@link EmployeeMinDto}.
 *
 * <p>The avatar is <b>downloaded</b> through {@link EmployeeImageServiceApi} via
 * {@link #profileImageLoader()} rather than being resolved from a static URL;
 * the placeholder is shown until the bytes arrive.
 *
 * <p>The download is dispatched asynchronously by
 * {@link ProfileCard#onCardAttach(com.vaadin.flow.component.AttachEvent)}
 * through {@link eu.isygoit.async.ContextAwareAsync}, so the Feign call runs
 * off the UI thread with the caller's Spring Security context propagated.
 */
public class EmployeeCard extends ProfileCard<EmployeeView, Void, EmployeeMinDto> {

    private final EmployeeImageServiceApi imageService;
    private final Runnable onRefresh;

    public EmployeeCard(EmployeeView parentView,
                       EmployeeMinDto employee,
                       EmployeeImageServiceApi imageService,
                       Runnable onRefresh) {
        super(parentView, null, employee);
        this.imageService = imageService;
        this.onRefresh = onRefresh;
        initCard();
        if (employee.getStatus() != null) {
            addClassName("status-card--" + IEnumEmployeeStatus.tone(employee.getStatus()).name().toLowerCase());
        }
    }

    /* ══════════════════════════════════════════════════════════════
     * Profile accessors
     * ══════════════════════════════════════════════════════════════ */

    @Override
    protected String cardCssClassName() {
        return "card";
    }

    /**
     * No static path — the image is downloaded via {@link EmployeeImageServiceApi}
     * (see {@link #profileImageLoader()}). Returning {@code null} makes
     * {@link ProfileCard} render the placeholder until bytes arrive.
     */
    @Override
    protected String profileImagePath() {
        return null;
    }

    /**
     * Downloads the employee's avatar. Invoked from {@link ProfileCard}'s
     * default {@code onCardAttach}, which dispatches it on the
     * {@link eu.isygoit.async.ContextAwareAsync} executor so that the
     * authenticated Feign call runs off the UI thread with the security
     * context propagated.
     */
    @Override
    protected ProfileImageLoader profileImageLoader() {
        if (imageService == null || profile == null || profile.getId() == null) {
            return null;
        }
        return () -> {
            ResponseEntity<Resource> response = imageService.downloadImage(profile.getId());
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                return response.getBody().getContentAsByteArray();
            }
            return null;
        };
    }

    @Override
    protected String profileFullName() {
        String base = profile.getFullName();
        return StringUtils.hasText(profile.getTitle())
                ? profile.getTitle().trim() + " " + base
                : base;
    }

    @Override
    protected String profileSubtitle() {
        return profile.getEmail();
    }

    /* ══════════════════════════════════════════════════════════════
     * Body
     * ══════════════════════════════════════════════════════════════ */

    @Override
    protected Span profileStatusTag() {
        IEnumEmployeeStatus.Types status = profile.getStatus();
        if (status == null) {
            return null;
        }
        return eu.isygoit.ui.plan.workforce.views.common.WorkforceEnumTag.of(status, "employee.status");
    }

    /* ══════════════════════════════════════════════════════════════
     * Enum tags
     * ══════════════════════════════════════════════════════════════ */

    @Override
    protected void buildBodyRows() {
        if (StringUtils.hasText(profile.getPhone())) {
            add(createIconRow(VaadinIcon.PHONE,
                    I18n.t("employee.card.phone"), PhoneField.forDisplay(profile.getPhone())));
        }
        String siteName = profile.getSite() == null ? null : profile.getSite().getName();
        if (StringUtils.hasText(siteName)) {
            add(createIconRow(VaadinIcon.MAP_MARKER,
                    I18n.t("employee.card.site"), siteName));
        }
        if (profile.getEntryDate() != null) {
            add(createIconRow(VaadinIcon.CALENDAR,
                    I18n.t("employee.card.entryDate"),
                    WorkforceGridColumns.date(profile.getEntryDate())));
        }
    }

    /* ══════════════════════════════════════════════════════════════
     * Actions — Details → Edit → Delete
     * ══════════════════════════════════════════════════════════════ */

    @Override
    protected Component buildEnumTags() {
        return new Span();
    }

    // NOTE: onCardAttach is intentionally NOT overridden here — ProfileCard's
    // default implementation already dispatches profileImageLoader()
    // asynchronously through ContextAwareAsync on attach and swaps the avatar
    // in once the bytes are downloaded.

    /* ══════════════════════════════════════════════════════════════
     * Helpers
     * ══════════════════════════════════════════════════════════════ */

    @Override
    protected List<Button> buildActionButtons() {
        String detailsTooltip = I18n.t("workforce.card.action.view.tooltip");
        Button detailsBtn = WorkforceCardIcons.eye(createDetailsButton(detailsTooltip,
                () -> parentView.openDetailsDialog(profile)));
        detailsBtn.setAriaLabel(detailsTooltip);

        String editTooltip = I18n.t("workforce.card.action.edit.tooltip");
        Button editBtn = createEditButton(editTooltip,
                () -> parentView.openUpdateDialog(profile));
        editBtn.setAriaLabel(editTooltip);

        // Entity-specific action: sits between Edit and Delete (Delete stays last).
        String deleteTooltip = I18n.t("workforce.card.action.delete.employee.tooltip");
        Button deleteBtn = createDeleteButton(deleteTooltip,
                () -> parentView.deleteEmployee(profile));
        deleteBtn.setAriaLabel(deleteTooltip);

        List<Button> actions = new java.util.ArrayList<>(List.of(detailsBtn, editBtn));
        actions.add(deleteBtn);
        return actions;
    }

    @Override
    protected String codeOf(EmployeeMinDto object) {
        return object.getCode();
    }
}
