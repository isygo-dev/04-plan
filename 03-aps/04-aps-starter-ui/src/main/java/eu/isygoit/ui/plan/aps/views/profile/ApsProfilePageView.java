package eu.isygoit.ui.plan.aps.views.profile;

import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.plan.feign.ims.ImsProfileFeignService;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.profile.ProfilePageView;
import eu.isygoit.ui.plan.aps.layout.ApsMainLayout;
import jakarta.annotation.security.PermitAll;

@SpringComponent
@RouteScope
@Route(value = "aps/profile", layout = ApsMainLayout.class)
@PermitAll
public class ApsProfilePageView extends ProfilePageView implements HasDynamicTitle {

    public ApsProfilePageView(ImsProfileFeignService profileService) {
        super(profileService);
    }

    @Override
    public String getPageTitle() {
        return I18n.t("plan.aps.nav.profile");
    }
}
