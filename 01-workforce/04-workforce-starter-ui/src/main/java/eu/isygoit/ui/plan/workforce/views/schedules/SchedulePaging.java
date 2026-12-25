package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridSortOrder;
import com.vaadin.flow.component.html.Div;
import eu.isygoit.ui.common.component.GridPager;
import eu.isygoit.ui.common.component.PagerBar;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Pagination of the planning screens. Their data is already loaded whole (the same lists feed the Gantt charts and the
 * indicators), so the pages are cut on the client side.
 */
public final class SchedulePaging {

    public static final int PAGE_SIZE = 10;

    private SchedulePaging() {
    }

    /** A pager for a grid whose items change later (filters): call {@link GridPager#setItems} once it has a parent. */
    public static <T> GridPager<T> pager(Grid<T> grid) {
        grid.setAllRowsVisible(true);
        return new GridPager<>(grid, PAGE_SIZE);
    }

    /** Pages a grid filled once. It may be called before the grid is added to its parent. */
    public static <T> void paginate(Grid<T> grid, Collection<? extends T> items) {
        List<T> all = items == null ? new ArrayList<>() : new ArrayList<>(items);
        GridPager<T> pager = pager(grid);
        pager.setItems(all);
        // the pager bar can only be inserted under the grid once the grid has a parent
        grid.addAttachListener(event -> pager.setItems(all));
        // sortable columns order the whole list, not only the visible page
        grid.addSortListener(event -> {
            Comparator<T> order = null;
            for (GridSortOrder<T> sort : event.getSortOrder()) {
                Comparator<T> column = sort.getSorted().getComparator(sort.getDirection());
                order = order == null ? column : order.thenComparing(column);
            }
            if (order != null) {
                all.sort(order);
                pager.setItems(all);
            }
        });
    }

    /** Pages a list of cards: only the cards of the visible page are built. */
    static <T> Component cards(Div list, List<T> items, Function<T, Component> card) {
        Div box = new Div();
        PagerBar[] bar = new PagerBar[1];
        bar[0] = new PagerBar(page -> showPage(list, bar[0], items, card, page));
        box.add(list, bar[0]);
        showPage(list, bar[0], items, card, 0);
        return box;
    }

    private static <T> void showPage(Div list, PagerBar bar, List<T> items, Function<T, Component> card, int page) {
        list.removeAll();
        items.stream().skip((long) page * PAGE_SIZE).limit(PAGE_SIZE)
                .forEach(item -> list.add(card.apply(item)));
        bar.update(page, PAGE_SIZE, items.size());
    }
}
