package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.html.Span;
import eu.isygoit.dto.data.ScheduleProductionStockPointDto;
import eu.isygoit.dto.data.ScheduleProductionStockSeriesDto;
import eu.isygoit.i18n.I18n;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

final class ScheduleProductionStockChart extends Div {

    ScheduleProductionStockChart(List<ScheduleProductionStockSeriesDto> series) {
        addClassName("schedule-stock-chart");
        if (series == null || series.isEmpty()) {
            add(ScheduleWidgets.callout(com.vaadin.flow.component.icon.VaadinIcon.INFO_CIRCLE_O, "info",
                    I18n.t("schedule.production.stocks.notAvailable")));
            return;
        }
        series.forEach(this::addSeries);
    }

    private void addSeries(ScheduleProductionStockSeriesDto series) {
        Div section = ScheduleWidgets.box("schedule-stock-chart__material");
        section.add(new Span(Objects.toString(series.materialName(), series.materialCode())
                + (series.unit() == null || series.unit().isBlank() ? "" : " (" + series.unit() + ")")));
        Div plot = new Div();
        plot.addClassName("schedule-stock-chart__plot");
        plot.getStyle().set("border-bottom", "1px solid var(--lumo-contrast-30pct)");

        BigDecimal lower = series.minStock() == null ? minimum(series.points()) : series.minStock();
        BigDecimal upper = series.maxStock() == null ? maximum(series.points()) : series.maxStock();
        if (upper.compareTo(lower) <= 0) {
            upper = lower.add(BigDecimal.ONE);
        }
        if (!series.points().isEmpty()) {
            BigDecimal observedMin = minimum(series.points());
            BigDecimal observedMax = maximum(series.points());
            if (observedMin.compareTo(lower) < 0) {
                lower = observedMin;
            }
            if (observedMax.compareTo(upper) > 0) {
                upper = observedMax;
            }
        }
        BigDecimal chartMin = lower;
        BigDecimal chartMax = upper;
        StringBuilder svg = new StringBuilder("<svg viewBox=\"0 0 1000 180\" preserveAspectRatio=\"none\" "
                + "role=\"img\" style=\"width:100%;height:180px;overflow:visible\" aria-label=\"")
                .append(escape(Objects.toString(series.materialName(), series.materialCode()))).append("\">");
        if (series.minStock() != null && series.maxStock() != null) {
            double top = yPosition(series.maxStock(), chartMin, chartMax);
            double bottom = yPosition(series.minStock(), chartMin, chartMax);
            svg.append("<rect x=\"0\" y=\"").append(top).append("\" width=\"1000\" height=\"")
                    .append(Math.max(0, bottom - top))
                    .append("\" fill=\"var(--lumo-primary-color-10pct)\"/>");
        }
        appendGuide(svg, series.minStock(), chartMin, chartMax);
        appendGuide(svg, series.maxStock(), chartMin, chartMax);
        if (!series.points().isEmpty()) {
            StringBuilder coordinates = new StringBuilder();
            for (int index = 0; index < series.points().size(); index++) {
                if (!coordinates.isEmpty()) {
                    coordinates.append(' ');
                }
                ScheduleProductionStockPointDto point = series.points().get(index);
                coordinates.append(xPosition(index, series.points().size())).append(',')
                        .append(yPosition(point.stockAtEnd(), chartMin, chartMax));
            }
            svg.append("<polyline points=\"").append(coordinates).append("\" fill=\"none\" ")
                    .append("stroke=\"var(--lumo-primary-color)\" stroke-width=\"3\" ")
                    .append("vector-effect=\"non-scaling-stroke\"/>");
            for (int index = 0; index < series.points().size(); index++) {
                ScheduleProductionStockPointDto point = series.points().get(index);
                String color = point.deliveredQuantity() != null && point.deliveredQuantity().signum() > 0
                        ? "var(--lumo-success-color)" : "var(--lumo-primary-color)";
                svg.append("<circle cx=\"").append(xPosition(index, series.points().size()))
                        .append("\" cy=\"").append(yPosition(point.stockAtEnd(), chartMin, chartMax))
                        .append("\" r=\"5\" fill=\"").append(color).append("\"><title>")
                        .append(escape(point.workDate() + " " + Objects.toString(point.shiftName(), "")
                                + " · " + point.stockAtEnd().toPlainString() + " "
                                + Objects.toString(series.unit(), "")
                                + (point.deliveredQuantity() == null || point.deliveredQuantity().signum() <= 0 ? ""
                                : " · +" + point.deliveredQuantity().toPlainString())))
                        .append("</title></circle>");
            }
        }
        svg.append("</svg>");
        plot.add(new Html(svg.toString()));
        Div legend = new Div();
        legend.getStyle().set("display", "flex").set("gap", "var(--lumo-space-m)")
                .set("font-size", "var(--lumo-font-size-s)");
        if (series.minStock() != null) {
            legend.add(new Span(I18n.t("schedule.production.stocks.min") + ": "
                    + series.minStock().toPlainString()));
        }
        if (series.maxStock() != null) {
            legend.add(new Span(I18n.t("schedule.production.stocks.max") + ": "
                    + series.maxStock().toPlainString()));
        }

        Div labels = new Div();
        labels.getStyle().set("display", "flex").set("gap", "4px").set("font-size", "var(--lumo-font-size-xs)");
        for (ScheduleProductionStockPointDto point : series.points()) {
            Span label = new Span(point.workDate().toString());
            label.getStyle().set("flex", "1").set("min-width", "18px").set("overflow", "hidden")
                    .set("text-overflow", "ellipsis");
            label.getElement().setAttribute("title", Objects.toString(point.shiftName(), ""));
            labels.add(label);
        }
        section.add(legend, plot, labels);
        add(section);
    }

    private static void appendGuide(StringBuilder svg, BigDecimal value, BigDecimal lower, BigDecimal upper) {
        if (value == null) {
            return;
        }
        double y = yPosition(value, lower, upper);
        svg.append("<line x1=\"0\" x2=\"1000\" y1=\"").append(y).append("\" y2=\"").append(y)
                .append("\" stroke=\"var(--lumo-error-color)\" stroke-dasharray=\"6 5\" ")
                .append("vector-effect=\"non-scaling-stroke\"/>");
    }

    private static BigDecimal minimum(List<ScheduleProductionStockPointDto> points) {
        return points.stream().map(ScheduleProductionStockPointDto::stockAtEnd).filter(Objects::nonNull)
                .min(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
    }

    private static BigDecimal maximum(List<ScheduleProductionStockPointDto> points) {
        return points.stream().map(ScheduleProductionStockPointDto::stockAtEnd).filter(Objects::nonNull)
                .max(Comparator.naturalOrder()).orElse(BigDecimal.ONE);
    }

    private static double yPosition(BigDecimal value, BigDecimal lower, BigDecimal upper) {
        if (value == null) {
            return 170;
        }
        double range = upper.subtract(lower).doubleValue();
        if (range <= 0) {
            return 170;
        }
        double position = Math.max(0, Math.min(1, value.subtract(lower).doubleValue() / range));
        return 170 - position * 160;
    }

    private static double xPosition(int index, int size) {
        return size <= 1 ? 500 : 10 + index * 980.0 / (size - 1);
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
