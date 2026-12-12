package io.casehub.neocortex.cognition.longitudinal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/** Per-tick rows of state, written to {@code target/longitudinal/<name>.csv} ({@code <name>-host.csv} while {@link HostPath} is on). */
public final class Recorder {

    private final String name;
    private final List<Map<String, Object>> rows = new ArrayList<>();

    public Recorder(String name) {
        this.name = name;
    }

    public void add(Map<String, Object> row) {
        rows.add(row);
    }

    public List<Map<String, Object>> rows() {return rows;}

    public Map<String, Object> last() {return rows.get(rows.size() - 1);}

    public Map<String, Object> at(int index) {return rows.get(index);}

    public double d(int index, String column) {
        return num(rows.get(index).get(column));
    }

    public double lastD(String column) {
        return d(rows.size() - 1, column);
    }

    public static double num(Object v) {
        if (v instanceof Number n) {return n.doubleValue();}
        if (v instanceof Boolean b) {return b ? 1 : 0;}
        return Double.NaN;
    }

    public double max(String column, int from, int to) {
        double m = Double.NEGATIVE_INFINITY;
        for (int i = from; i < to; i++) {m = Math.max(m, d(i, column));}
        return m;
    }

    public double min(String column, int from, int to) {
        double m = Double.POSITIVE_INFINITY;
        for (int i = from; i < to; i++) {m = Math.min(m, d(i, column));}
        return m;
    }

    public double mean(String column, int from, int to) {
        double s = 0;
        for (int i = from; i < to; i++) {s += d(i, column);}
        return s / (to - from);
    }

    /** First row index at or after {@code from} where the predicate holds, or -1. */
    public int firstIndex(int from, ToDoubleFunction<Map<String, Object>> f, java.util.function.DoublePredicate p) {
        for (int i = from; i < rows.size(); i++) {
            if (p.test(f.applyAsDouble(rows.get(i)))) {return i;}
        }
        return -1;
    }

    public Path write() {
        var dir = Path.of("target", "longitudinal");
        try {
            Files.createDirectories(dir);
            HostPath.recorded(name);
            var file = dir.resolve(name + HostPath.suffix() + ".csv");
            Files.writeString(file, csv(0, rows.size(), 1));
            return file;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** CSV of every {@code stride}-th row in [from, to), with the header. */
    public String csv(int from, int to, int stride) {
        var columns = new LinkedHashSet<String>();
        rows.forEach(r -> columns.addAll(r.keySet()));
        var sb = new StringBuilder(String.join(",", columns)).append('\n');
        for (int i = from; i < Math.min(to, rows.size()); i += stride) {
            var r = rows.get(i);
            var cells = new ArrayList<String>();
            for (var c : columns) {cells.add(cell(r.get(c)));}
            sb.append(String.join(",", cells)).append('\n');
        }
        return sb.toString();
    }

    /** CSV of selected columns. */
    public String csv(int from, int to, int stride, String... columns) {
        var sb = new StringBuilder(String.join(",", columns)).append('\n');
        for (int i = from; i < Math.min(to, rows.size()); i += stride) {
            var r = rows.get(i);
            var cells = new ArrayList<String>();
            for (var c : columns) {cells.add(cell(r.get(c)));}
            sb.append(String.join(",", cells)).append('\n');
        }
        return sb.toString();
    }

    private static String cell(Object v) {
        if (v == null) {return "";}
        if (v instanceof Double d) {return Double.isNaN(d) ? "NaN" : String.format(Locale.ROOT, "%.4f", d);}
        return v.toString().replace(',', ';').replace("\r", "").replace("\n", " / ");
    }
}
