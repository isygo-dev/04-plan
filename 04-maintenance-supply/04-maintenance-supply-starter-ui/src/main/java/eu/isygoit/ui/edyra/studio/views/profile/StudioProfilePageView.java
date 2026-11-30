package eu.isygoit.ui.edyra.maintenancesupply.views.profile;

import com.vaadin.flow.router.HasDynamicTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.edyra.feign.ims.ImsProfileFeignService;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.profile.ProfilePageView;
import eu.isygoit.ui.edyra.maintenancesupply.layout.EdyraMaintenanceSupplyMainLayout;
import jakarta.annotation.security.PermitAll;

@SpringComponent
@RouteScope
@Route(value = "edyra-maintenancesupply/profile", layout = EdyraMaintenanceSupplyMainLayout.class)
@PermitAll
public class MaintenanceSupplyProfilePageView extends ProfilePageView implements HasDynamicTitle {

    public MaintenanceSupplyProfilePageView(ImsProfileFeignService profileService) {
        super(profileService);
    }

    @Override
    public String getPageTitle() {
        return I18n.t("edyra.maintenancesupply.nav.profile");
    }
}
