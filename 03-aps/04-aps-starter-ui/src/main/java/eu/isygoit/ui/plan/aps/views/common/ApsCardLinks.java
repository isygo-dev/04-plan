package eu.isygoit.ui.plan.aps.views.common;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import eu.isygoit.ui.common.navigation.DeepLink;

import java.util.List;

/**
 * A card row made of a label and links to the objects it names, each opening the screen that lists it filtered on that
 * object (in this module, or in Workforce when the application serves it; plain text otherwise).
 */
public final class ApsCardLinks {

    private ApsCardLinks() {
    }

    public static Div row(String label, String route, List<String> names, String tooltip) {
        Div row = new Div();
        row.getStyle().set("display", "flex").set("flex-wrap", "wrap").set("align-items", "center")
                .set("gap", "var(--lumo-space-xs)");
        row.add(ApsCardContent.detail(label));
        for (int index = 0; index < names.size(); index++) {
            row.add(DeepLink.link(names.get(index), route, names.get(index), tooltip));
            if (index < names.size() - 1) {
                row.add(new Span(","));
            }
        }
        return row;
    }
}
