package eu.isygoit.ui.edyra.aps.views.schoollife.trips;

import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.api.CalendarEventFacadeServiceApi;
import eu.isygoit.api.ParentServiceApi;
import eu.isygoit.api.StaffServiceApi;
import eu.isygoit.enums.IEnumEventCategory;
import eu.isygoit.ui.edyra.aps.layout.EdyraApsMainLayout;
import eu.isygoit.ui.edyra.aps.views.schoollife.events.SchoolEventView;
import jakarta.annotation.security.PermitAll;
import org.springframework.beans.factory.annotation.Autowired;

@SpringComponent
@RouteScope
@Route(value = "edyra-aps/trips", layout = EdyraApsMainLayout.class)
@PermitAll
public class TripsView extends SchoolEventView {

    @Autowired
    public TripsView(CalendarEventFacadeServiceApi calendarService,
                     StaffServiceApi staffService,
                     ParentServiceApi parentService) {
        super(calendarService, staffService, parentService, IEnumEventCategory.Types.FIELD_TRIP,
                "schoollife.trips.title", "schoollife.trips.subtitle", "schoollife.trips.create",
                "schoollife.trips.search", "schoollife.trips.empty");
    }
}
