package eu.isygoit.ui.plan.workforce.layout;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasElement;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationObserver;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.component.Breadcrumbs;
import eu.isygoit.ui.common.component.CollapsibleNavSection;
import eu.isygoit.ui.common.component.INavRegistry.NavTarget;
import eu.isygoit.ui.common.component.PageHeaderBanner;
import eu.isygoit.ui.common.layout.BaseMainLayout;
import eu.isygoit.ui.plan.workforce.nav.WorkforceNavRegistry;
import eu.isygoit.ui.plan.workforce.nav.WorkforceSection;

import java.util.*;

@CssImport(value = "./styles/scss/main.scss")
public class WorkforceMainLayout extends BaseMainLayout implements AfterNavigationObserver {

    private static final String DASHBOARD_ROUTE = "workforce/dashboard";

    /**
     * Enumerated (not String-keyed) so a locale change cannot invalidate the map.
     * <p>
     * Not a field initializer: {@link BaseMainLayout} calls {@link #createDrawerContent()}
     * from its constructor, before subclass field initializers run. The map is
     * therefore created at the start of {@code createDrawerContent()}.
     */
    private Map<WorkforceSection, CollapsibleNavSection> sectionsByKey;

    private Breadcrumbs breadcrumbs;
    private Div contentHost;

    // ──────────────────────────────────────────────────────────────────────
    // Registry helpers
    // ──────────────────────────────────────────────────────────────────────

    private List<NavTarget> registry() {
        return WorkforceNavRegistry.ALL;
    }

    /**
     * Longest registry route matching the given path (exact or prefix followed by "/").
     */
    private Optional<NavTarget> longestMatch(String path) {
        return registry().stream()
                .filter(t -> path.equals(t.route()) || path.startsWith(t.route() + "/"))
                .max(java.util.Comparator.comparingInt(t -> t.route().length()));
    }

    private Optional<NavTarget> findByRoute(String route) {
        return registry().stream()
                .filter(target -> target.route().equals(route))
                .findFirst();
    }

    // ──────────────────────────────────────────────────────────────────────
    // Drawer
    // ──────────────────────────────────────────────────────────────────────

    @Override
    protected Component createDrawerContent() {
        // Created here (not as a field initializer) because BaseMainLayout calls this
        // method from its constructor, before subclass field initializers run.
        sectionsByKey = new EnumMap<>(WorkforceSection.class);

        VerticalLayout layout = new VerticalLayout();
        layout.setPadding(false);
        layout.setSpacing(false);
        layout.setSizeUndefined();
        layout.setWidthFull();

        // Overview: flat SideNav (no section)
        SideNav overview = new SideNav();
        registry().stream()
                .filter(t -> !t.hasSection())
                .forEach(t -> overview.addItem(navItem(I18n.t(t.labelKey()), t.route(), t.icon())));
        layout.add(overview);

        // Sections: driven by WorkforceSection enum, populated from registry
        List<CollapsibleNavSection> allSections = new ArrayList<>();
        for (WorkforceSection section : WorkforceSection.values()) {
            CollapsibleNavSection built = buildSection(section);
            sectionsByKey.put(section, built);
            allSections.add(built);
            layout.add(built);
        }

        // Accordion behaviour + default open state (corrected by afterNavigation)
        allSections.forEach(s -> s.setOtherSections(allSections));
        if (!allSections.isEmpty()) {
            allSections.get(0).expand();
        }

        Scroller scroller = new Scroller(layout);
        scroller.setSizeFull();
        return scroller;
    }

    /**
     * Builds one collapsible section from the registry:
     * <ol>
     *   <li>top-level items whose {@code sectionKey} matches and {@code parentRoute == null}</li>
     *   <li>children grouped under their {@code parentRoute}</li>
     * </ol>
     */
    private CollapsibleNavSection buildSection(WorkforceSection section) {
        List<NavTarget> topLevel = registry().stream()
                .filter(t -> section.labelKey.equals(t.sectionKey()))
                .filter(t -> t.parentRoute() == null)
                .toList();

        List<SideNavItem> items = new ArrayList<>();
        for (NavTarget parent : topLevel) {
            SideNavItem sideNavItem = navItem(I18n.t(parent.labelKey()), parent.route(), parent.icon());
            registry().stream()
                    .filter(t -> section.labelKey.equals(t.sectionKey()))
                    .filter(t -> parent.route().equals(t.parentRoute()))
                    .forEach(c -> sideNavItem.addItem(navItem(I18n.t(c.labelKey()), c.route(), c.icon())));
            items.add(sideNavItem);
        }
        // section.labelKey and section.icon are public fields → no parentheses
        return new CollapsibleNavSection(I18n.t(section.labelKey), section.icon,
                items.toArray(SideNavItem[]::new));
    }

    // ──────────────────────────────────────────────────────────────────────
    // Router content + breadcrumbs
    // ──────────────────────────────────────────────────────────────────────

    @Override
    public void showRouterLayoutContent(HasElement content) {
        Component view = content == null ? null : content.getElement().getComponent().orElse(null);
        if (view == null) {
            setContent(null);
            return;
        }
        if (breadcrumbs == null) {
            breadcrumbs = new Breadcrumbs();
            contentHost = new Div();
            contentHost.addClassName("wams-content-host");
            contentHost.getElement().setAttribute("data-workforce-cell-tooltips", "true");
            contentHost.getElement().executeJs("""
                    document.addEventListener('pointerover', event => {
                      const path = event.composedPath();
                      if (!path.some(element => element && element.localName === 'vaadin-grid')) return;
                      const cell = path.find(element =>
                        element && element.localName === 'vaadin-grid-cell-content');
                      if (!cell) return;
                      const text = (cell.innerText || cell.textContent || '').trim();
                      if (text) cell.title = text;
                    }, true);
                    document.addEventListener('focusin', event => {
                      const path = event.composedPath();
                      if (!path.some(element => element && element.localName === 'vaadin-grid')) return;
                      const cell = path.find(element =>
                        element && element.localName === 'vaadin-grid-cell-content');
                      if (!cell) return;
                      const text = (cell.innerText || cell.textContent || '').trim();
                      if (text) cell.title = text;
                    }, true);
                    """);
        }
        contentHost.removeAll();
        contentHost.add(breadcrumbs, view);
        PageHeaderBanner.decorate(view, PageHeaderBanner.iconFor(view, registry()));
        setContent(contentHost);
    }

    @Override
    public void afterNavigation(AfterNavigationEvent event) {
        String path = event.getLocation().getPath();
        expandSectionOf(path);
        if (breadcrumbs != null) {
            breadcrumbs.setItems(trailFor(path));
        }
    }

    /**
     * Expands the section holding the current page, and — when the page is a
     * sub-item — expands its parent {@link SideNavItem} so the active child
     * is visible without an extra click.
     *
     * <p>Note: {@link SideNavItem#setExpanded(boolean)} requires Vaadin 24.0+.
     * On older versions, replace with
     * {@code item.getElement().setAttribute("expanded", "")}.
     */
    private void expandSectionOf(String path) {
        if (sectionsByKey == null) {
            return; // defensive: shouldn't happen once createDrawerContent() has run
        }
        Optional<NavTarget> entryOpt = longestMatch(path);
        if (entryOpt.isEmpty()) {
            return;
        }
        NavTarget entry = entryOpt.get();

        Optional<WorkforceSection> sectionOpt = WorkforceSection.fromKey(entry.sectionKey());
        sectionOpt.map(sectionsByKey::get).ifPresent(CollapsibleNavSection::expand);

        if (entry.parentRoute() != null) {
            sectionOpt.map(sectionsByKey::get).ifPresent(section ->
                    section.getAllNavItems().stream()
                            .filter(item -> entry.parentRoute().equals(item.getPath()))
                            .findFirst()
                            .ifPresent(item -> item.setExpanded(true)));
        }
    }

    /**
     * Builds a breadcrumb from the registry:
     * {@code Home > Section > (parents…) > current}.
     */
    private List<Breadcrumbs.Item> trailFor(String path) {
        Breadcrumbs.Item home = Breadcrumbs.Item.link(
                I18n.t("plan.workforce.nav.dashboard"), DASHBOARD_ROUTE, VaadinIcon.HOME.create());

        if (path.equals(DASHBOARD_ROUTE)) {
            return List.of();
        }

        Optional<NavTarget> entryOpt = longestMatch(path);
        if (entryOpt.isEmpty()) {
            return List.of();
        }
        NavTarget entry = entryOpt.get();

        List<Breadcrumbs.Item> trail = new ArrayList<>();
        trail.add(home);

        // Section link (or plain label if it has no first route — should not happen with current data)
        WorkforceSection.fromKey(entry.sectionKey()).ifPresent(s ->
                s.firstRoute(registry()).ifPresentOrElse(
                        r -> trail.add(Breadcrumbs.Item.link(I18n.t(s.labelKey), r)),
                        () -> trail.add(Breadcrumbs.Item.current(I18n.t(s.labelKey)))));

        // Parent chain (walk up parentRoute — single level today, loop keeps it future-proof)
        List<NavTarget> chain = new ArrayList<>();
        NavTarget current = entry;
        while (current.parentRoute() != null) {
            Optional<NavTarget> parent = findByRoute(current.parentRoute());
            if (parent.isEmpty()) {
                break;
            }
            chain.add(0, parent.get());
            current = parent.get();
        }
        for (NavTarget t : chain) {
            trail.add(Breadcrumbs.Item.link(I18n.t(t.labelKey()), t.route()));
        }

        trail.add(Breadcrumbs.Item.current(I18n.t(entry.labelKey())));
        return trail;
    }

    // ──────────────────────────────────────────────────────────────────────
    // BaseMainLayout overrides
    // ──────────────────────────────────────────────────────────────────────

    @Override
    protected String getModuleKey() {
        return "workforce";
    }

    @Override
    protected String getProfileRoute() {
        return getModuleKey() + "/profile";
    }

    @Override
    protected String getSettingsRoute() {
        return getModuleKey() + "/settings";
    }

    @Override
    protected String getTitle() {
        return I18n.t("plan.workforce.layout.title");
    }
}