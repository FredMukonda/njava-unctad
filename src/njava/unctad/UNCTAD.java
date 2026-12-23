package njava.unctad;

import njava.Out;
import njava.Plot;
import org.knowm.xchart.XYChart;
import org.knowm.xchart.style.Styler;
import tech.tablesaw.api.DateColumn;
import tech.tablesaw.api.DoubleColumn;
import tech.tablesaw.api.StringColumn;
import tech.tablesaw.api.Table;
import tech.tablesaw.columns.Column;

import java.awt.Color;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * UN Trade and Development (UNCTAD) data, read straight from the UNCTADstat Data Centre (free, no key) into tables.
 * <pre>
 *   Table t = UNCTAD.get("Zambia, Malawi, Botswana", "exports terms_of_trade", "2000", "today");   // ready-made indicators
 *   UNCTAD.plot(t, "exports");                    // one line per country
 *   UNCTAD.indicators();                          // the ready-made indicators
 *
 *   UNCTAD.partners("Zambia", "exports");         // the main trading partners
 *   UNCTAD.products("Zambia", "exports");         // the main products
 *   UNCTAD.trade("Zambia", "China, South Africa", "imports", "2000", "");      // trade with some partners, year by year
 *   UNCTAD.commodity("metals fuels", "M", "2000", "");                         // commodity price indices
 *
 *   UNCTAD.search("tariff");                      // find any of UNCTAD's datasets
 *   UNCTAD.info("Tariff");                        // its dimensions and measures
 *   UNCTAD.codes("Tariff", "ProductCategory");    // the codes of one dimension
 *   Table x = UNCTAD.query("Tariff", "Market=ZMB Origin=0000 ProductCategory=13 MEASURE=4031", "2000", "");
 * </pre>
 * Countries are ISO codes (ZMB or ZM), names separated by commas ("Zambia, South Africa"), UNCTAD groups ("World", "Africa",
 * "LDCs", "Eastern Africa" ...; {@link #groups()} lists them), "SADC", "COMESA", "EAC" or "SACU" (their members), or "all".
 * Dates are "2000", "2000Q1", "2000-01", "today" or "" (no limit).
 * <p>
 * Answers are kept for a day (lists of datasets and codes for a week) in ~/.njava/unctad; {@link #refresh()} empties it.
 * UNCTAD's data are under the Creative Commons Attribution 3.0 IGO licence: cite UNCTADstat. UNCTAD does not endorse this package.
 */
public final class UNCTAD {
    private UNCTAD() {}

    private static final String BASE = "https://unctadstat-api.unctad.org/", MART = BASE + "datamart-api/US.";
    private static final Duration DATA_AGE = Duration.ofDays(1), LIST_AGE = Duration.ofDays(7);
    private static final String UA = "Mozilla/5.0 (compatible; NJava-UNCTAD/1.0)";
    private static final Set<String> TIME = Set.of("Year", "Quarter", "Month", "Period");
    /** Dimensions whose three-digit codes are economies. */
    private static final Set<String> AREA = Set.of("Economy", "Partner", "Reporter", "Market", "ForeignEconomy", "Origin", "Destination",
            "BeneficialOwnership", "FlagOfRegistration");

    private static boolean quiet = false, verbose = false, lastStale = false;
    private static HttpClient http;
    private static Function<String, String> downloader = null;
    private static List<Dataset> catalogue;
    private static final Map<String, Structure> STRUCTURES = new HashMap<>();
    private static final Map<String, String> LABELS = new HashMap<>();            // "Dimension\0CODE" -> label, learned from the data
    private static final Map<String, String> TITLES = new HashMap<>();            // column or table -> chart title

    // ------------------------------------------------------------------ settings

    /** Turns the printed reports off (true) or back on (false, the default). */
    public static void quiet(boolean q) { quiet = q; }

    /** true prints every address that is downloaded. */
    public static void verbose(boolean v) { verbose = v; }

    /** The folder where downloaded answers are kept. */
    public static Path cacheDir() { return Path.of(System.getProperty("user.home"), ".njava", "unctad"); }

    /** Empties the cache, so the next calls fetch fresh data. */
    public static void refresh() {
        try (var s = Files.list(cacheDir())) {
            s.forEach(p -> { try { Files.deleteIfExists(p); } catch (IOException ignored) { } });
        } catch (IOException ignored) { }
        catalogue = null; STRUCTURES.clear();
        if (!quiet) System.out.println("UNCTAD cache emptied: " + cacheDir());
    }

    /** Replaces the downloader (address to text) by your own function, e.g. saved answers for tests; null goes back to the internet. */
    public static void downloader(Function<String, String> f) { downloader = f; catalogue = null; STRUCTURES.clear(); }

    // ------------------------------------------------------------------ ready-made indicators

    private record Indicator(String name, String dataset, String filter, String measure, double divide, String freq, String description, String unit) {}
    private static final Map<String, Map<String, Indicator>> INDICATORS = new LinkedHashMap<>();       // name -> frequency -> indicator

    /**
     * Adds a ready-made indicator of your own for {@link #get}. filter is as in {@link #query(String, String, String, String)},
     * with {c} where the countries go and one code for every other dimension; measure is one measure code; the values are
     * divided by divide (1e6 turns US$ into US$ million); frequency is "A", "Q" or "M".
     */
    public static void define(String name, String dataset, String filter, String measure, double divide, String frequency, String description, String unit) {
        if (!filter.contains("{c}")) throw new IllegalArgumentException("The filter needs {c} where the countries go, e.g. \"Economy={c} Flow=02\".");
        String n = name.toLowerCase(Locale.ROOT), f = frequency.strip().toUpperCase(Locale.ROOT);
        if (!f.matches("[AQM]")) throw new IllegalArgumentException("frequency must be \"A\", \"Q\" or \"M\".");
        INDICATORS.computeIfAbsent(n, k -> new LinkedHashMap<>()).put(f, new Indicator(n, shortId(dataset), filter, measureCode(measure), divide, f, description, unit));
    }

    static { Indicators.register(); }

    /** Prints the ready-made indicators that {@link #get} knows by name. */
    public static void indicators() {
        List<String[]> r = new ArrayList<>();
        for (var m : INDICATORS.values()) {
            Indicator x = m.values().iterator().next();
            r.add(new String[]{x.name, String.join(" ", m.keySet()), x.description + ", " + x.unit});
        }
        StringBuilder o = new StringBuilder(Out.title("UNCTAD ready-made indicators")).append('\n');
        o.append(Out.block(new String[]{"name", "freq", "what it is"}, r.toArray(new String[0][]), new boolean[3], 1));
        o.append(Out.reading("Use them in UNCTAD.get(\"ZMB MWI\", \"exports terms_of_trade\", \"2000\", \"today\"). "
                + "Anything else: UNCTAD.search(\"words\") and UNCTAD.query.")).append('\n').append(Out.end());
        Out.print(o);
    }

    /** The ready-made indicators as a table: name, freq, description, unit, dataset, filter, measure. */
    public static Table indicatorTable() {
        StringColumn[] c = cols("name", "freq", "description", "unit", "dataset", "filter", "measure");
        for (var m : INDICATORS.values()) for (Indicator x : m.values()) add(c, x.name, x.freq, x.description, x.unit, x.dataset, x.filter, x.measure);
        return Table.create("UNCTAD indicators", c);
    }

    /** Annual ready-made indicators for some countries, the whole history. */
    public static Table get(String countries, String indicators) { return get(countries, indicators, "A", "", ""); }

    /** Annual ready-made indicators for some countries. */
    public static Table get(String countries, String indicators, String start, String end) { return get(countries, indicators, "A", start, end); }

    /**
     * Ready-made indicators for some countries as one long table: country, iso3, period, date, time (decimal year), then one
     * column per indicator. frequency is "A", "Q" or "M"; most indicators are annual. Indicators can be renamed: "x=exports".
     * The table suits Data.col, Ols and Var after {@link #country}, and panels after {@link #complete}.
     */
    public static Table get(String countries, String indicators, String frequency, String start, String end) {
        String f = frequency == null || frequency.isBlank() ? "" : frequency.strip().substring(0, 1).toUpperCase(Locale.ROOT);
        if (!f.matches("[MQA]")) throw new IllegalArgumentException("frequency must be \"A\" (annual), \"Q\" (quarterly) or \"M\" (monthly).");
        List<String> name = new ArrayList<>();
        List<Indicator> ind = new ArrayList<>();
        for (String p : (indicators == null ? "" : indicators).strip().split("[\\s,;]+")) {
            if (p.isEmpty()) continue;
            int eq = p.indexOf('=');
            String want = (eq < 0 ? p : p.substring(eq + 1)).toLowerCase(Locale.ROOT), as = eq < 0 ? p : p.substring(0, eq);
            var m = INDICATORS.get(want);
            if (m == null) throw new IllegalArgumentException("No ready-made indicator called \"" + want + "\". UNCTAD.indicators() lists them; "
                    + "UNCTAD.search(\"words\") finds any other UNCTAD dataset for UNCTAD.query.");
            if (!m.containsKey(f)) throw new IllegalArgumentException("UNCTAD has \"" + want + "\" at frequency " + String.join(" or ", m.keySet()) + ", not " + f + ".");
            if (name.contains(as)) throw new IllegalArgumentException("Two indicators are called " + as + ".");
            name.add(as); ind.add(m.get(f));
        }
        if (ind.isEmpty()) throw new IllegalArgumentException("Name at least one indicator, e.g. \"exports\". UNCTAD.indicators() lists them.");
        List<String> codes = countryCodes(countries);
        int n = ind.size();
        TreeMap<String, Object[]> rows = new TreeMap<>();
        List<String> notes = new ArrayList<>();
        int[] estimated = new int[n];
        boolean stale = false;
        Set<Integer> done = new HashSet<>();
        for (int k = 0; k < n; k++) {
            if (done.contains(k)) continue;
            Indicator x = ind.get(k);
            List<Integer> same = new ArrayList<>();                       // measures of one selection come in one download
            for (int j = k; j < n; j++) if (ind.get(j).dataset.equals(x.dataset) && ind.get(j).filter.equals(x.filter)) same.add(j);
            done.addAll(same);
            LinkedHashMap<String, List<String>> where = new LinkedHashMap<>();
            String area = "Economy";
            for (String p : x.filter.strip().split("\\s+")) {
                String[] q = p.split("=", 2);
                if (q[1].equals("{c}")) { area = q[0]; if (!codes.isEmpty()) where.put(q[0], codes); }
                else where.put(q[0], List.of(q[1].split("[+,]")));
            }
            LinkedHashSet<String> measures = new LinkedHashSet<>();
            for (int j : same) measures.add(ind.get(j).measure);
            Csv d = facts(x.dataset, where, List.of(area), measures, f.equals("A") ? "Year" : structure(x.dataset).time, start, end);
            stale |= lastStale;
            int ac = d.col(area + "_Code"), al = d.col(area + "_Label"), pc = d.period();
            for (int j : same) {
                int v = d.col("M" + ind.get(j).measure + "_Value"), fn = d.col("M" + ind.get(j).measure + "_Footnote_Text");
                Set<String> have = new HashSet<>();
                boolean twice = false;
                for (String[] r : d.rows) {
                    double y = number(r[v]) / ind.get(j).divide;
                    if (Double.isNaN(y) || codes.isEmpty() && Economies.isGroup(r[ac]) || !inDates(r[pc], start, end)) continue;
                    have.add(r[ac]);
                    if (r[fn].toLowerCase(Locale.ROOT).contains("estimate")) estimated[j]++;
                    String label = areaName(r[ac], r[al]), per = nicePeriod(r[pc]);
                    Object[] row = rows.computeIfAbsent(label + "\0" + r[ac] + "\0" + per, z -> {
                        Object[] a = new Object[3 + n]; Arrays.fill(a, 3, 3 + n, Double.NaN); return a; });
                    row[0] = label; row[1] = Economies.iso(r[ac]); row[2] = per;
                    if (!Double.isNaN((Double) row[3 + j])) twice = true; else row[3 + j] = y;
                }
                if (twice) notes.add(name.get(j) + ": UNCTAD sent more than one series per country; the first was kept. Name one code for every dimension.");
                List<String> miss = new ArrayList<>();
                for (String c : codes) if (!have.contains(c)) miss.add(Economies.iso(c));
                if (have.isEmpty()) notes.add("UNCTAD has no " + ind.get(j).name + " for these countries and dates (column left NaN).");
                else if (!miss.isEmpty()) notes.add("No " + ind.get(j).name + " for: " + String.join(", ", miss) + ".");
                TITLES.put(name.get(j), ind.get(j).description + " (" + ind.get(j).unit + ")");
            }
        }
        if (rows.isEmpty()) throw new IllegalArgumentException("UNCTAD has no " + String.join(", ", name) + " for " + countries + " at these dates.");
        Table t = longTable("UNCTAD", rows.values(), name);
        if (!quiet) Out.print(getReport(t, name, ind, f, estimated, notes, stale));
        return t;
    }

    /** country, iso3, period, date, time and the value columns, from rows {country, iso3, period, values ...}. */
    private static Table longTable(String title, Collection<Object[]> rows, List<String> names) {
        StringColumn[] s = cols("country", "iso3", "period");
        DateColumn dc = DateColumn.create("date");
        DoubleColumn tc = DoubleColumn.create("time");
        DoubleColumn[] v = names.stream().map(DoubleColumn::create).toArray(DoubleColumn[]::new);
        for (Object[] r : rows) {
            for (int j = 0; j < 3; j++) s[j].append((String) r[j]);
            LocalDate d = periodDate((String) r[2]);
            dc.append(d); tc.append(decYear(d));
            for (int k = 0; k < v.length; k++) v[k].append((Double) r[3 + k]);
        }
        Table t = Table.create(title, s);
        t.addColumns(dc, tc);
        t.addColumns(v);
        return t;
    }

    private static String getReport(Table t, List<String> name, List<Indicator> ind, String f, int[] estimated, List<String> notes, boolean stale) {
        LinkedHashSet<String> names = new LinkedHashSet<>(t.stringColumn("country").asList());
        StringBuilder o = new StringBuilder(Out.title("UNCTAD data")).append('\n');
        o.append(Out.kv("countries", names.size() <= 6 ? String.join(", ", names) : names.size() + " countries and groups")).append('\n');
        o.append(Out.kv("frequency", f.equals("M") ? "monthly" : f.equals("Q") ? "quarterly" : "annual", "rows", String.valueOf(t.rowCount()))).append('\n');
        o.append(Out.kv("source", "UNCTADstat Data Centre (unctadstat.unctad.org)")).append('\n').append(Out.section("Indicators")).append('\n');
        String[][] r = new String[name.size()][];
        for (int k = 0; k < r.length; k++) {
            int obs = 0; String a = null, b = null;
            for (int i = 0; i < t.rowCount(); i++) if (!Double.isNaN(t.doubleColumn(name.get(k)).getDouble(i))) {
                String p = t.stringColumn("period").get(i); obs++;
                if (a == null || p.compareTo(a) < 0) a = p;
                if (b == null || p.compareTo(b) > 0) b = p;
            }
            r[k] = new String[]{name.get(k), cut(ind.get(k).description, 40), ind.get(k).unit, String.valueOf(obs), a == null ? "-" : a + " to " + b};
            if (estimated[k] > 0) notes.add(name.get(k) + ": " + estimated[k] + " of " + obs + " values are UNCTAD estimates.");
        }
        o.append(Out.block(new String[]{"column", "description", "unit", "obs", "periods"}, r, new boolean[]{false, false, false, true, false}, 1));
        if (t.dateColumn("date").max().isAfter(LocalDate.now())) o.append(Out.reading("Periods after today are projections. UNCTAD.between(t, \"\", \"today\") leaves them out.")).append('\n');
        for (String s : notes) o.append(Out.reading(s)).append('\n');
        if (stale) o.append(staleNote());
        return o.append(Out.end()).toString();
    }

    // ------------------------------------------------------------------ trade by partner and product

    private static String flowCode(String flow) {
        String f = flow.strip().toLowerCase(Locale.ROOT);
        if (f.startsWith("ex") || f.equals("02") || f.equals("x")) return "02";
        if (f.startsWith("im") || f.equals("01") || f.equals("m")) return "01";
        throw new IllegalArgumentException("flow must be \"exports\" or \"imports\".");
    }

    private static String one(String country) {
        List<String> c = countryCodes(country);
        if (c.size() != 1) throw new IllegalArgumentException("Name one country (or one group such as \"Africa\"), e.g. \"Zambia\".");
        return c.get(0);
    }

    /** The 15 main partners of a country in goods trade, in the latest year; see {@link #partners(String, String, int, int)}. */
    public static Table partners(String country, String flow) { return partners(country, flow, 0, 15); }

    /**
     * The main partners of a country in goods trade, printed and returned: rank, partner, iso3, value (US$ million), share (%).
     * flow is "exports" or "imports"; year 0 means the latest; top is the number of partners.
     */
    public static Table partners(String country, String flow, int year, int top) { return ranking(country, flow, year, top, true); }

    /** The 15 main products (SITC groups) of a country, in the latest year; see {@link #products(String, String, int, int)}. */
    public static Table products(String country, String flow) { return products(country, flow, 0, 15); }

    /** The main products a country trades with the world (SITC revision 3, three digits): rank, product, name, value (US$ million), share (%). */
    public static Table products(String country, String flow, int year, int top) { return ranking(country, flow, year, top, false); }

    private static Table ranking(String country, String flow, int year, int top, boolean byPartner) {
        String c = one(country), f = flowCode(flow), dim = byPartner ? "Partner" : "Product", share = byPartner ? "5019" : "5020";
        int y = year > 0 ? year : structure("TradeMatrix").lastYear, tries = year > 0 ? 1 : 4;
        Csv d = null;
        for (int k = 0; k < tries; k++, y--) {
            LinkedHashMap<String, List<String>> w = new LinkedHashMap<>();
            w.put("Economy", List.of(c)); w.put("Flow", List.of(f)); w.put(byPartner ? "Product" : "Partner", List.of(byPartner ? "TOTAL" : "0000"));
            d = facts("TradeMatrix", w, List.of(dim), new LinkedHashSet<>(List.of("0100", share)), "Year", "" + y, "" + y);
            if (!d.rows.isEmpty()) break;
        }
        String who = Economies.NAME.getOrDefault(c, c), what = f.equals("02") ? "exports" : "imports";
        if (d.rows.isEmpty()) throw new IllegalArgumentException("UNCTAD's trade matrix has no " + what + " of " + who + (year > 0 ? " in " + year : "") + ". It starts in 1995.");
        int code = d.col(dim + "_Code"), lab = d.col(dim + "_Label"), val = d.col("M0100_Value"), sh = d.col("M" + share + "_Value"), fn = d.col("M0100_Footnote_Text");
        List<String[]> rows = new ArrayList<>();
        double total = Double.NaN;
        boolean est = false;
        for (String[] r : d.rows) {
            if (Double.isNaN(number(r[val]))) continue;
            if (r[code].equals(byPartner ? "0000" : "TOTAL")) { total = number(r[val]); continue; }
            if (byPartner ? Economies.isGroup(r[code]) && !r[code].equals("5900") : !r[code].matches("\\d{3}")) continue;
            rows.add(r);
            est |= r[fn].toLowerCase(Locale.ROOT).contains("estimate");
        }
        rows.sort(Comparator.comparingDouble((String[] r) -> -number(r[val])));
        if (rows.size() > top) rows = rows.subList(0, Math.max(1, top));
        DoubleColumn rank = DoubleColumn.create("rank"), v = DoubleColumn.create("value"), s = DoubleColumn.create("share");
        StringColumn a = StringColumn.create(byPartner ? "partner" : "product"), b = StringColumn.create(byPartner ? "iso3" : "name");
        String[][] p = new String[rows.size()][];
        double sum = 0;
        for (int i = 0; i < p.length; i++) {
            String[] r = rows.get(i);
            double x = number(r[val]) / 1e6, q = number(r[sh]);
            sum += Double.isNaN(q) ? 0 : q;
            rank.append(i + 1); v.append(x); s.append(q);
            a.append(byPartner ? areaName(r[code], r[lab]) : r[code]);
            b.append(byPartner ? Economies.iso(r[code]) : r[lab]);
            p[i] = new String[]{"" + (i + 1), cut(a.get(i), 40), cut(plain(b.get(i)), 48), String.format(Locale.ROOT, "%.1f", x), String.format(Locale.ROOT, "%.1f", q)};
        }
        Table t = Table.create(who + " " + what + " " + y, rank, a, b, v, s);
        if (!quiet) {
            StringBuilder o = new StringBuilder(Out.title(who + ", " + what + " of goods by " + (byPartner ? "partner" : "product") + ", " + y)).append('\n');
            o.append(Out.kv("total", String.format(Locale.ROOT, "%.1f", total / 1e6) + " US$ million", "source", "UNCTADstat trade matrix")).append('\n');
            o.append(Out.block(new String[]{"rank", byPartner ? "partner" : "product", byPartner ? "iso3" : "name", "US$ million", "share %"}, p,
                    new boolean[]{true, false, false, true, true}, 1));
            o.append(Out.reading("These " + p.length + " make up " + String.format(Locale.ROOT, "%.1f", sum) + "% of the " + what + ".")).append('\n');
            if (est) o.append(Out.reading("Some or all of these values are UNCTAD estimates.")).append('\n');
            if (lastStale) o.append(staleNote());
            Out.print(o.append(Out.end()));
        }
        return t;
    }

    /** Goods trade of one country with some partners, year by year; see {@link #trade(String, String, String, String, String, String)}. */
    public static Table trade(String country, String partners, String flow, String start, String end) { return trade(country, partners, flow, "TOTAL", start, end); }

    /**
     * Goods trade of one country with some partners, year by year in US$ million. product is an SITC code from
     * {@link #products} such as "682" (copper), or "TOTAL". The table has one row per partner and year: country and iso3 are the
     * partner, then period, date, time and exports (or imports), so plot, wide, country and between work on it.
     */
    public static Table trade(String country, String partners, String flow, String product, String start, String end) {
        String c = one(country), f = flowCode(flow), what = f.equals("02") ? "exports" : "imports", prod = product.strip().toUpperCase(Locale.ROOT);
        List<String> ps = countryCodes(partners);
        LinkedHashMap<String, List<String>> w = new LinkedHashMap<>();
        w.put("Economy", List.of(c)); w.put("Flow", List.of(f)); w.put("Product", List.of(prod));
        if (!ps.isEmpty()) w.put("Partner", ps);
        Csv d = facts("TradeMatrix", w, List.of("Partner", "Product"), new LinkedHashSet<>(List.of("0100")), "Year", start, end);
        int code = d.col("Partner_Code"), lab = d.col("Partner_Label"), val = d.col("M0100_Value"), per = d.period(), fn = d.col("M0100_Footnote_Text");
        TreeMap<String, Object[]> rows = new TreeMap<>();
        Set<String> have = new HashSet<>();
        int est = 0;
        for (String[] r : d.rows) {
            double v = number(r[val]);
            if (Double.isNaN(v) || ps.isEmpty() && Economies.isGroup(r[code])) continue;
            have.add(r[code]);
            if (r[fn].toLowerCase(Locale.ROOT).contains("estimate")) est++;
            String n = areaName(r[code], r[lab]);
            rows.put(n + "\0" + r[per], new Object[]{n, Economies.iso(r[code]), r[per], v / 1e6});
        }
        String who = Economies.NAME.getOrDefault(c, c);
        if (rows.isEmpty()) throw new IllegalArgumentException("UNCTAD's trade matrix has no such " + what + " of " + who
                + ". It starts in 1995; UNCTAD.codes(\"TradeMatrix\", \"Product\", \"copper\") finds product codes.");
        String pn = d.rows.get(0)[d.col("Product_Label")];
        Table t = longTable("UNCTAD", rows.values(), List.of(what));
        TITLES.put(what, who + ", goods " + what + (prod.equals("TOTAL") ? "" : ", " + pn) + " (US$ million)");
        if (!quiet) {
            StringBuilder o = new StringBuilder(Out.title(who + ", " + what + " of goods")).append('\n');
            o.append(Out.kv("product", prod.equals("TOTAL") ? "all products" : prod + " " + cut(pn, 60))).append('\n');
            o.append(Out.kv("partners", String.valueOf(have.size()), "years", minMax(t.stringColumn("period")))).append('\n');
            o.append(Out.kv("unit", "US$ million", "source", "UNCTADstat trade matrix")).append('\n');
            List<String> miss = new ArrayList<>();
            for (String x : ps) if (!have.contains(x)) miss.add(Economies.iso(x));
            if (!miss.isEmpty()) o.append(Out.reading("No trade recorded with: " + String.join(", ", miss) + ".")).append('\n');
            if (est > 0) o.append(Out.reading(est + " of " + t.rowCount() + " values are UNCTAD estimates.")).append('\n');
            if (lastStale) o.append(staleNote());
            Out.print(o.append(Out.end()));
        }
        return t;
    }

    // ------------------------------------------------------------------ commodity prices

    private static final String[][] GROUP_WORDS = {{"all", "IN0001.20"}, {"food", "IN0001.02"}, {"beverages", "IN0001.03"}, {"oilseeds", "IN0001.04"},
            {"agricultural", "IN0001.06"}, {"minerals", "IN0001.07"}, {"metals", "IN0001.08"}, {"precious", "IN0001.09"}, {"fuels", "IN0001.10"},
            {"nonfuel", "IN0001.22"}};

    /** Prints the commodity price indices and the single prices that {@link #commodity} can give. */
    public static void commodities() {
        List<String[]> r = new ArrayList<>();
        Map<String, String> g = codeMap("UCPI_M", "Commodity");
        for (String[] w : GROUP_WORDS) r.add(new String[]{w[0], w[1], cut(plain(g.getOrDefault(w[1], "")), 60)});
        StringBuilder o = new StringBuilder(Out.title("UNCTAD commodity prices")).append('\n').append(Out.section("Price indices, 2015 = 100")).append('\n');
        o.append(Out.block(new String[]{"name", "code", "what it is"}, r.toArray(new String[0][]), new boolean[3], 1));
        r.clear();
        codeMap("CommodityPrice_M", "Commodity").forEach((k, v) -> { if (!k.startsWith("IN")) r.add(new String[]{k, cut(plain(v), 74)}); });
        o.append(Out.section("Single prices (UNCTAD stopped these in June 2025)")).append('\n');
        o.append(Out.block(new String[]{"code", "what it is"}, r.toArray(new String[0][]), new boolean[2], 1));
        o.append(Out.reading("UNCTAD.commodity(\"metals fuels tea=090200.01\", \"M\", \"2000\", \"\") puts them side by side.")).append('\n');
        Out.print(o.append(Out.end()));
    }

    /**
     * Commodity prices side by side: period, date, time and one column per commodity. names are words from {@link #commodities()}
     * for the price indices (all, food, metals, precious, fuels ...), or codes for single prices, which can be renamed:
     * "metals fuels tea=090200.01". frequency is "M" or "A".
     */
    public static Table commodity(String names, String frequency, String start, String end) {
        String f = frequency.strip().toUpperCase(Locale.ROOT);
        if (!f.matches("[MA]")) throw new IllegalArgumentException("frequency must be \"M\" (monthly) or \"A\" (annual).");
        LinkedHashMap<String, String> want = new LinkedHashMap<>();
        for (String p : names.strip().split("[\\s,;]+")) {
            int eq = p.indexOf('=');
            String as = eq < 0 ? p : p.substring(0, eq), code = eq < 0 ? p : p.substring(eq + 1);
            for (String[] g : GROUP_WORDS) if (g[0].equalsIgnoreCase(code)) code = g[1];
            if (!code.matches("(IN)?\\d+\\.\\d+")) throw new IllegalArgumentException("Unknown commodity \"" + code + "\". UNCTAD.commodities() lists the names and codes.");
            want.put(as, code);
        }
        TreeMap<LocalDate, double[]> rows = new TreeMap<>();
        Map<String, String> label = new HashMap<>();
        List<String> as = new ArrayList<>(want.keySet());
        boolean stale = false;
        for (int set = 0; set < 2; set++) {
            List<String> codes = new ArrayList<>();
            for (String c : want.values()) if (c.startsWith("IN") == (set == 0) && !codes.contains(c)) codes.add(c);
            if (codes.isEmpty()) continue;
            String ds = (set == 0 ? "UCPI_" : "CommodityPrice_") + f, me = set == 0 ? "6475" : "7110";
            Csv d = facts(ds, new LinkedHashMap<>(Map.of("Commodity", codes)), List.of("Commodity"), new LinkedHashSet<>(List.of(me)), f.equals("A") ? "Year" : "Period", start, end);
            stale |= lastStale;
            int cc = d.col("Commodity_Code"), cl = d.col("Commodity_Label"), v = d.col("M" + me + "_Value"), per = d.period();
            for (String[] r : d.rows) {
                if (Double.isNaN(number(r[v])) || !inDates(r[per], start, end)) continue;
                double[] a = rows.computeIfAbsent(periodDate(r[per]), z -> { double[] q = new double[as.size()]; Arrays.fill(q, Double.NaN); return q; });
                for (int k = 0; k < a.length; k++) if (want.get(as.get(k)).equals(r[cc])) a[k] = number(r[v]);
                label.put(r[cc], r[cl]);
            }
        }
        if (rows.isEmpty()) throw new IllegalArgumentException("UNCTAD has no such prices at these dates. UNCTAD.commodities() lists the names and codes.");
        StringColumn pc = StringColumn.create("period");
        DateColumn dc = DateColumn.create("date");
        DoubleColumn tc = DoubleColumn.create("time");
        DoubleColumn[] v = as.stream().map(DoubleColumn::create).toArray(DoubleColumn[]::new);
        rows.forEach((d, a) -> {
            pc.append(f.equals("A") ? "" + d.getYear() : d.toString().substring(0, 7)); dc.append(d); tc.append(decYear(d));
            for (int k = 0; k < a.length; k++) v[k].append(a[k]);
        });
        Table t = Table.create("UNCTAD commodity prices", pc, dc, tc);
        t.addColumns(v);
        String[][] r = new String[as.size()][];
        for (int k = 0; k < r.length; k++) {
            String c = want.get(as.get(k)), first = "-", last = "-";
            for (int i = 0; i < t.rowCount(); i++) if (!Double.isNaN(v[k].getDouble(i))) { if (first.equals("-")) first = pc.get(i); last = pc.get(i); }
            String what = plain(label.getOrDefault(c, "no data")) + (c.startsWith("IN") ? ", 2015 = 100" : "");
            TITLES.put(as.get(k), what);
            r[k] = new String[]{as.get(k), c, cut(what, 60), first + " to " + last};
        }
        if (!quiet) {
            StringBuilder o = new StringBuilder(Out.title("UNCTAD commodity prices")).append('\n');
            o.append(Out.block(new String[]{"column", "code", "what it is", "periods"}, r, new boolean[4], 1));
            if (stale) o.append(staleNote());
            Out.print(o.append(Out.end()));
        }
        return t;
    }

    // ------------------------------------------------------------------ any dataset

    /** Everything a dataset has for a filter, all dates; see {@link #query(String, String, String, String)}. */
    public static Table query(String dataset, String filter) { return query(dataset, filter, "", ""); }

    /**
     * Any UNCTAD dataset. dataset is a code from {@link #search}, such as "TradeMatrix", or the address of its page in the
     * Data Centre. filter names codes by dimension: "Economy=ZMB+MWI Flow=02 MEASURE=0100"; a dimension left out means all its
     * codes, and MEASURE left out means the dataset's usual measure. Economies can be ISO codes.
     * The table has, for each dimension, its code and its label (NAME_label), then period, date, time (decimal year) and
     * value; with several measures there is one column per measure, M0100 and so on. Values are in plain units, e.g. US$.
     */
    public static Table query(String dataset, String filter, String start, String end) {
        String ds = shortId(dataset);
        Structure s = structure(ds);
        LinkedHashMap<String, List<String>> where = new LinkedHashMap<>();
        LinkedHashSet<String> measures = new LinkedHashSet<>();
        for (String p : (filter == null ? "" : filter).strip().split("[\\s;]+")) {
            if (p.isEmpty()) continue;
            int eq = p.indexOf('=');
            if (eq < 1) throw new IllegalArgumentException("Write the filter as DIMENSION=CODE pairs separated by spaces, e.g. \"Economy=ZMB+MWI Flow=02\" (\"" + p + "\" is not one).");
            String k = p.substring(0, eq), v = p.substring(eq + 1);
            if (k.equalsIgnoreCase("MEASURE")) {
                for (String m : v.split("[+,]")) {
                    String c = measureCode(m);
                    if (!s.measures.containsKey(c)) throw new IllegalArgumentException(ds + " has no measure " + m + ". Its measures: " + measureList(s) + ".");
                    measures.add(c);
                }
                continue;
            }
            Dim d = dim(s, k, ds);
            List<String> codes = new ArrayList<>();
            for (String c : v.split("[+,]")) {
                if (c.isBlank()) continue;
                String e = AREA.contains(d.id) && c.matches("[A-Za-z]{2,}") ? Economies.find(c) : null;
                if (AREA.contains(d.id) && Economies.MEMBERS.containsKey(c.toUpperCase(Locale.ROOT))) codes.addAll(countryCodes(c));
                else codes.add(e == null ? c : e);
            }
            where.put(d.id, codes);
        }
        if (measures.isEmpty() && !s.measures.isEmpty()) measures.add(s.usual);
        List<String> dims = new ArrayList<>();
        for (Dim d : s.dims) dims.add(d.id);
        Csv d = facts(ds, where, dims, measures, s.time, start, end);
        if (d.rows.isEmpty()) explainEmpty(ds, s, where);
        return dataTable(d, ds, s, measures, start, end);
    }

    /** Says which code is wrong when a selection has no data. */
    private static void explainEmpty(String ds, Structure s, Map<String, List<String>> where) {
        for (var e : where.entrySet()) {
            Map<String, String> known = codeMap(ds, e.getKey());
            for (String c : e.getValue()) if (!known.isEmpty() && !known.containsKey(c)) throw new IllegalArgumentException(e.getKey() + " has no code "
                    + (AREA.contains(e.getKey()) ? Economies.iso(c) : c) + " in this dataset. UNCTAD.codes(\"" + ds + "\", \"" + e.getKey() + "\") lists them.");
        }
        throw new IllegalArgumentException("UNCTAD has no data for this selection of " + ds + ". Leave a dimension or the dates out to see what exists.");
    }

    private static Table dataTable(Csv d, String ds, Structure s, Collection<String> measures, String start, String end) {
        List<Dim> dims = new ArrayList<>();
        for (Dim x : s.dims) if (!x.id.equals(s.time)) dims.add(x);
        int per = d.period();
        List<String[]> rows = new ArrayList<>();
        for (String[] r : d.rows) if (per < 0 || inDates(r[per], start, end)) rows.add(r);
        if (rows.isEmpty()) throw new IllegalArgumentException("UNCTAD has no data for this selection of " + ds + " at these dates.");
        List<Column<?>> out = new ArrayList<>();
        List<String> fixed = new ArrayList<>(), vary = new ArrayList<>(), order = new ArrayList<>();
        for (Dim x : dims) {
            int c = d.col(x.id + "_Code"), l = d.col(x.id + "_Label");
            StringColumn a = StringColumn.create(x.id), b = StringColumn.create(x.id + "_label");
            Set<String> seen = new LinkedHashSet<>();
            for (String[] r : rows) {
                boolean area = AREA.contains(x.id) && Economies.NAME.containsKey(r[c]);
                String code = area ? Economies.iso(r[c]) : r[c], label = area ? areaName(r[c], r[l]) : r[l];
                a.append(code); b.append(label);
                if (seen.add(code)) LABELS.put(x.id + "\0" + code, label);
            }
            (seen.size() == 1 ? fixed : vary).add(x.id);
            out.add(a); out.add(b);
        }
        if (per >= 0) {
            StringColumn pc = StringColumn.create("period");
            DateColumn dc = DateColumn.create("date");
            DoubleColumn tc = DoubleColumn.create("time");
            for (String[] r : rows) { LocalDate x = periodDate(r[per]); pc.append(nicePeriod(r[per])); dc.append(x); tc.append(decYear(x)); }
            out.addAll(List.of(pc, dc, tc));
        }
        order.addAll(vary);
        if (per >= 0) order.add("date");
        int est = 0;
        for (String m : measures) {
            DoubleColumn v = DoubleColumn.create(measures.size() == 1 ? "value" : "M" + m);
            int c = d.col("M" + m + "_Value"), fn = d.col("M" + m + "_Footnote_Text");
            for (String[] r : rows) { v.append(number(r[c])); if (r[fn].toLowerCase(Locale.ROOT).contains("estimate")) est++; }
            out.add(v);
            TITLES.put(ds + "\0" + v.name(), s.title.replaceAll("\\s*[-,] *[Aa]nnual.*$| *\\(analytical\\)", "") + ", " + s.measures.get(m));
        }
        Table t = Table.create(ds, out);
        if (!order.isEmpty()) t = t.sortAscendingOn(order.toArray(new String[0]));
        t.setName(ds);
        if (!quiet) Out.print(queryReport(t, ds, s, measures, fixed, vary, est));
        return t;
    }

    private static String queryReport(Table t, String ds, Structure s, Collection<String> measures, List<String> fixed, List<String> vary, int est) {
        StringBuilder o = new StringBuilder(Out.title("UNCTAD " + ds)).append('\n');
        o.append(Out.kv("dataset", plain(s.title))).append('\n');
        o.append(Out.kv("rows", String.valueOf(t.rowCount()), "periods", t.containsColumn("period") ? minMax(t.stringColumn("period")) : "-")).append('\n');
        for (String m : measures) o.append(Out.kv(measures.size() == 1 ? "value" : "M" + m, plain(s.measures.get(m)))).append('\n');
        if (!vary.isEmpty()) {
            o.append(Out.section("Dimensions with several codes")).append('\n');
            String[][] r = new String[vary.size()][];
            for (int i = 0; i < r.length; i++) {
                List<String> u = new ArrayList<>(new LinkedHashSet<>(t.stringColumn(vary.get(i)).asList()));
                r[i] = new String[]{vary.get(i), String.valueOf(u.size()), cut(String.join(" ", u), 46)};
            }
            o.append(Out.block(new String[]{"dimension", "codes", "which"}, r, new boolean[]{false, true, false}, 1));
        }
        if (!fixed.isEmpty()) {
            o.append(Out.section("The same in every row")).append('\n');
            String[][] r = new String[fixed.size()][];
            for (int i = 0; i < r.length; i++) {
                String c = t.stringColumn(fixed.get(i)).get(0);
                r[i] = new String[]{fixed.get(i), c, cut(plain(label(fixed.get(i), c)), 44)};
            }
            o.append(Out.block(new String[]{"dimension", "code", "meaning"}, r, new boolean[3], 1));
        }
        if (est > 0) o.append(Out.reading(est + " values are UNCTAD estimates.")).append('\n');
        if (vary.size() == 1 && measures.size() == 1) o.append(Out.reading("UNCTAD.wide(t, \"" + vary.get(0) + "\") gives one column per code; UNCTAD.plot(t, \"value\") draws them.")).append('\n');
        else if (vary.size() > 1) o.append(Out.reading("Several dimensions vary. Name codes for all but one of them to get one series per code.")).append('\n');
        if (lastStale) o.append(staleNote());
        return o.append(Out.end()).toString();
    }

    /** What a code means, for codes seen in downloaded data, e.g. UNCTAD.label("Flow", "02"); the code itself when unknown. */
    public static String label(String dimension, String code) {
        String l = LABELS.getOrDefault(dimension + "\0" + code, "");
        return l.isEmpty() ? code : l;
    }

    // ------------------------------------------------------------------ finding datasets and codes

    private record Dataset(String id, String title, String theme, String updated, String keywords) {}
    private record Dim(String id, String name, String set) {}
    /** time is the time dimension ("" when there is none); usual is the measure the Data Centre shows first; numeric are the dimensions whose codes are numbers. */
    private record Structure(String title, List<Dim> dims, String time, LinkedHashMap<String, String> measures, String usual, int lastYear, String updated,
                             Set<String> numeric) {}

    /** Every UNCTAD dataset as a table: dataset, title, theme, updated. */
    public static Table datasets() {
        StringColumn[] c = cols("dataset", "title", "theme", "updated");
        for (Dataset d : catalogue()) add(c, d.id, d.title, d.theme, d.updated);
        return Table.create("UNCTAD datasets", c);
    }

    /** Prints the datasets whose code, title, theme or keywords have every word, e.g. UNCTAD.search("services"); "" lists them all. */
    public static void search(String words) {
        String[] ws = words.toLowerCase(Locale.ROOT).strip().split("\\s+");
        List<Dataset> hit = new ArrayList<>();
        for (Dataset d : catalogue()) {
            String hay = (d.id + " " + d.title + " " + d.theme + " " + d.keywords).toLowerCase(Locale.ROOT);
            if (Arrays.stream(ws).allMatch(hay::contains)) hit.add(d);
        }
        hit.sort(Comparator.comparingInt((Dataset d) -> (d.title.startsWith("DISCONTINUED") ? 2 : 0)
                + (Arrays.stream(ws).allMatch(d.title.toLowerCase(Locale.ROOT)::contains) ? 0 : 1)));
        StringBuilder o = new StringBuilder(Out.title(words.isBlank() ? "UNCTAD datasets" : "UNCTAD datasets matching \"" + words.strip() + "\"")).append('\n');
        if (hit.isEmpty()) o.append(Out.reading("Nothing found. Try fewer or shorter words, e.g. \"trade\"; UNCTAD.search(\"\") lists all.")).append('\n');
        else {
            String[][] r = new String[hit.size()][];
            for (int i = 0; i < r.length; i++) r[i] = new String[]{hit.get(i).id, cut(plain(hit.get(i).title), 78)};
            o.append(Out.block(new String[]{"dataset", "title"}, r, new boolean[2], 1));
            o.append(Out.reading("UNCTAD.info(\"" + hit.get(0).id + "\") shows a dataset's dimensions and measures.")).append('\n');
        }
        Out.print(o.append(Out.end()));
    }

    /** Prints a dataset's dimensions and measures. */
    public static void info(String dataset) {
        String ds = shortId(dataset);
        Structure s = structure(ds);
        StringBuilder o = new StringBuilder(Out.title("UNCTAD " + ds)).append('\n');
        o.append(Out.kv("dataset", plain(s.title))).append('\n').append(Out.kv("updated", s.updated)).append('\n');
        o.append(Out.kv("page", "https://unctadstat.unctad.org/datacentre/dataviewer/US." + ds)).append('\n');
        o.append(Out.section("Dimensions")).append('\n');
        List<String[]> r = new ArrayList<>();
        String ask = "";
        for (Dim d : s.dims) {
            if (d.id.equals(s.time)) { r.add(new String[]{d.id, "", "the dates: use start and end"}); continue; }
            Map<String, String> c = codeMap(ds, d.id);
            List<String> few = new ArrayList<>();
            c.forEach((k, v) -> { if (few.size() < 4) few.add((AREA.contains(d.id) ? Economies.iso(k) : k) + " " + v); });
            r.add(new String[]{d.id, "" + c.size(), cut(plain(String.join(", ", few)), 60)});
            if (ask.isEmpty() && !AREA.contains(d.id)) ask = d.id;
        }
        o.append(Out.block(new String[]{"dimension", "codes", "such as"}, r.toArray(new String[0][]), new boolean[]{false, true, false}, 1));
        o.append(Out.section("Measures")).append('\n');
        r.clear();
        s.measures.forEach((k, v) -> r.add(new String[]{k, plain(v) + (k.equals(s.usual) ? "  (the usual one)" : "")}));
        o.append(Out.block(new String[]{"measure", "what it is"}, r.toArray(new String[0][]), new boolean[2], 1));
        o.append(Out.reading("UNCTAD.codes(\"" + ds + "\", \"" + (ask.isEmpty() && !s.dims.isEmpty() ? s.dims.get(0).id : ask) + "\") explains the codes of one dimension.")).append('\n');
        Out.print(o.append(Out.end()));
    }

    /** Prints the codes of one dimension of a dataset and what they mean. */
    public static void codes(String dataset, String dimension) { codes(dataset, dimension, ""); }

    /** Prints the codes of one dimension whose code or meaning has the text, e.g. UNCTAD.codes("TradeMatrix", "Product", "copper"). */
    public static void codes(String dataset, String dimension, String text) {
        Table t = codeTable(dataset, dimension);
        String q = text.strip().toLowerCase(Locale.ROOT);
        List<String[]> r = new ArrayList<>();
        for (int i = 0; i < t.rowCount(); i++) {
            String c = t.stringColumn("code").get(i), m = t.stringColumn("meaning").get(i);
            if ((c + " " + m).toLowerCase(Locale.ROOT).contains(q)) r.add(new String[]{c, cut(plain(m), 70)});
        }
        int show = Math.min(80, r.size());
        StringBuilder o = new StringBuilder(Out.title("UNCTAD " + t.name())).append('\n');
        if (show > 0) o.append(Out.block(new String[]{"code", "meaning"}, r.subList(0, show).toArray(new String[0][]), new boolean[2], 1));
        o.append(Out.reading(show == 0 ? "No code matches." : show < r.size() ? "Showing " + show + " of " + r.size()
                + ". Add a word as third argument to narrow it; UNCTAD.codeTable gives them all." : show + (show == 1 ? " code." : " codes."))).append('\n');
        Out.print(o.append(Out.end()));
    }

    /** The codes of one dimension as a table: code, meaning. Economies have their ISO code. */
    public static Table codeTable(String dataset, String dimension) {
        String ds = shortId(dataset);
        Dim d = dim(structure(ds), dimension, ds);
        StringColumn[] c = cols("code", "meaning");
        codeMap(ds, d.id).forEach((k, v) -> add(c, AREA.contains(d.id) && Economies.NAME.containsKey(k) ? Economies.iso(k) : k, v));
        return Table.create(ds + " " + d.id, c);
    }

    /** Prints UNCTAD's groups of economies (regions, stages of development ...) and the regional communities this package knows. */
    public static void groups() {
        List<String[]> r = new ArrayList<>();
        Economies.NAME.forEach((k, v) -> { if (Economies.isGroup(k)) r.add(new String[]{k, cut(plain(v), 66)}); });
        StringBuilder o = new StringBuilder(Out.title("UNCTAD groups of economies")).append('\n');
        o.append(Out.block(new String[]{"code", "name"}, r.toArray(new String[0][]), new boolean[2], 1));
        o.append(Out.section("Written out as their members")).append('\n');
        r.clear();
        new TreeMap<>(Economies.MEMBERS).forEach((k, v) -> r.add(new String[]{k, v}));
        o.append(Out.block(new String[]{"name", "members"}, r.toArray(new String[0][]), new boolean[2], 1));
        Out.print(o.append(Out.reading("Give the name or the code as a country, e.g. UNCTAD.get(\"Zambia, Eastern Africa, World\", \"exports_growth\").")).append('\n').append(Out.end()));
    }

    private static Dim dim(Structure s, String name, String ds) {
        List<String> ids = new ArrayList<>();
        for (Dim d : s.dims) { if (d.id.equalsIgnoreCase(name.strip()) || d.set.equalsIgnoreCase(name.strip())) return d; ids.add(d.id); }
        throw new IllegalArgumentException(ds + " has no dimension " + name.strip() + ". Its dimensions: " + String.join(", ", ids) + ".");
    }

    private static String measureList(Structure s) {
        StringJoiner j = new StringJoiner("; ");
        s.measures.forEach((k, v) -> j.add(k + " " + v));
        return j.toString();
    }

    private static List<Dataset> catalogue() {
        if (catalogue != null) return catalogue;
        LinkedHashMap<String, Dataset> out = new LinkedHashMap<>();
        for (Object o : list(Json.parse(fetch(BASE + "api/datacenter", LIST_AGE)))) walk(map(o), str(map(o).get("title")), out);
        return catalogue = new ArrayList<>(out.values());
    }

    private static void walk(Map<String, Object> folder, String theme, Map<String, Dataset> out) {
        for (Object o : list(folder.get("reports"))) {
            Map<String, Object> m = map(o);
            String id = shortId(str(m.get("name")));
            out.putIfAbsent(id, new Dataset(id, str(m.get("title")).strip(), theme, cutDate(m.get("lastUpdatedDate")), str(m.get("keywords"))));
        }
        for (Object o : list(folder.get("subFolders"))) walk(map(o), theme + " / " + str(map(o).get("title")), out);
    }

    private static final Pattern PROP = Pattern.compile("<Property Name=\"(\\w+)\" Type=\"([^\"]+)\""), SET = Pattern.compile("<EntitySet Name=\"(\\w+)\" EntityType=\"([^\"]+)\"");

    private static Structure structure(String ds) {
        Structure had = STRUCTURES.get(ds);
        if (had != null) return had;
        String xml, info;
        try {
            xml = fetch(MART + ds + "/cur/%24metadata", LIST_AGE);
            info = fetch(BASE + "api/reportMetadata/US." + ds, LIST_AGE);
        } catch (Refused e) {
            if (e.status != 404) throw e;
            for (Dataset d : catalogue()) if (d.id.equalsIgnoreCase(ds) && !d.id.equals(ds)) throw new IllegalArgumentException("No UNCTAD dataset called " + ds + ". Did you mean " + d.id + "?");
            throw new IllegalArgumentException("No UNCTAD dataset called " + ds + ". Find it with UNCTAD.search(\"words\").");
        }
        Map<String, Object> m = map(Json.parse(info)), def = map(m.get("defaults"));
        int a = xml.indexOf("<EntityType Name=\"Fact\">"), b = xml.indexOf("</EntityType>", Math.max(a, 0));
        if (a < 0) throw new IllegalStateException("UNCTAD's description of " + ds + " could not be read.");
        Map<String, String> sets = new HashMap<>();
        for (Matcher x = SET.matcher(xml); x.find(); ) sets.put(x.group(2), x.group(1));
        Map<String, String> names = new HashMap<>();
        Set<String> numeric = new HashSet<>();
        int last = LocalDate.now().getYear() - 1;
        for (String axe : List.of("rowAxe", "colAxe", "pageAxe")) for (Object o : list(def.get(axe))) {
            Map<String, Object> d = map(o);
            String id = str(d.get("field"));
            names.put(id, str(d.get("label")));
            if (id.equals("Year") && str(d.get("defaultCode")).matches("\\d{4}")) last = Integer.parseInt(str(d.get("defaultCode")));
        }
        List<Dim> dims = new ArrayList<>();
        List<String> have = new ArrayList<>();
        String time = "";
        for (Matcher x = PROP.matcher(xml.substring(a, b)); x.find(); ) {
            String id = x.group(1), type = x.group(2);
            if (type.contains(".Fact_M")) { have.add(id.substring(1)); continue; }
            if (!id.equals("Year") && !type.endsWith("_DicItemRef")) continue;
            if (id.equals("Frequency")) continue;                                              // follows from the period
            if (TIME.contains(id) && (time.isEmpty() || time.equals("Year"))) {
                if (time.equals("Year")) dims.removeIf(d -> d.id.equals("Year"));              // the year of a quarter or month
                time = id;
            } else if (id.equals("Year")) continue;
            String entity = type.replace("_DicItemRef", "");
            if (Pattern.compile("<EntityType Name=\"" + entity.substring(entity.lastIndexOf('.') + 1) + "\"><Key><PropertyRef Name=\"Code\" /></Key><Property Name=\"Code\" Type=\"Edm\\.(Byte|Int16|Int32|Int64)\"")
                    .matcher(xml).find()) numeric.add(id);
            dims.add(new Dim(id, names.getOrDefault(id, id), id.equals("Year") ? "Years" : sets.getOrDefault(entity, "")));
        }
        LinkedHashMap<String, String> measures = new LinkedHashMap<>();
        String usual = "";
        for (Object o : list(def.get("observations"))) {
            String c = str(map(o).get("code"));
            if (!have.contains(c)) continue;
            measures.put(c, str(map(o).get("label")));
            if (Boolean.TRUE.equals(map(o).get("isDefault"))) usual = c;
        }
        for (String c : have) measures.putIfAbsent(c, "measure " + c);
        if (usual.isEmpty() && !measures.isEmpty()) usual = measures.keySet().iterator().next();
        String title = str(m.get("title"));
        Structure s = new Structure(title.isEmpty() ? ds : title, dims, time, measures, usual, last, cutDate(m.get("lastUpdated")), numeric);
        STRUCTURES.put(ds, s);
        return s;
    }

    /** code to label for one dimension, in UNCTAD's order. */
    private static Map<String, String> codeMap(String ds, String dimension) {
        Dim d = dim(structure(ds), dimension, ds);
        Map<String, String> out = new LinkedHashMap<>();
        if (d.set.isEmpty()) return out;
        Csv c = parseCsv(fetch(MART + ds + "/cur/" + d.set + "?%24format=csv&%24select=Code%2CLabel", LIST_AGE));
        int k = c.col("Code"), l = c.col("Label");
        for (String[] r : c.rows) out.put(r[k], r[l]);
        return out;
    }

    // ------------------------------------------------------------------ the selections

    /** UNCTAD takes at most this many cells in one request (its own estimate); larger selections are split by year. */
    private static final Pattern TOO_BIG = Pattern.compile("Maximal size : (\\d+)\\. Estimated size : (\\d+)");

    /**
     * The facts of a dataset for some codes. dims are the dimensions to return with their labels; time is the time dimension
     * ("" for none). Dates narrow the download where they can; the caller still drops periods outside them.
     */
    private static Csv facts(String ds, Map<String, List<String>> where, List<String> dims, Collection<String> measures, String time, String start, String end) {
        LocalDate from = from(start), to = to(end);
        StringJoiner sel = new StringJoiner(",");
        if (!time.isEmpty()) sel.add(time.equals("Year") ? "Year" : time + "/Code");
        for (String d : dims) if (!d.equals(time)) sel.add(d + "/Code").add(d + "/Label");
        for (String m : measures) sel.add("M" + m + "/Value").add("M" + m + "/Footnote/Text");
        List<String> times = new ArrayList<>();
        if (from != null || to != null) {
            int a = from == null ? 1900 : from.getYear(), b = to == null ? Math.max(a, LocalDate.now().getYear() + 1) : to.getYear();
            if (a > b) throw new IllegalArgumentException("The start " + start + " is after the end " + end + ".");
            if (time.equals("Year")) { if (to == null) b = Math.max(b, 2100); for (int y = a; y <= b; y++) times.add("" + y); }
            else if (time.equals("Quarter") || time.equals("Month")) {
                int k = time.equals("Quarter") ? 4 : 12;
                if ((b - a + 1) * k <= 160) for (int y = a; y <= b; y++) for (int i = 1; i <= k; i++) times.add(String.format("%d%s%02d", y, k == 4 ? "Q" : "M", i));
            }
        }
        lastStale = false;
        boolean[] stale = {false};
        Csv out;
        Structure known = STRUCTURES.get(ds);
        try {
            out = facts(ds, conditions(where, known == null ? Set.of() : known.numeric), sel.toString(), time, times, stale);
        } catch (Refused e) {                                        // a few dimensions have numbers as codes: look which
            if (known != null || !e.answer.contains("incompatible types")) throw e;
            out = facts(ds, conditions(where, structure(ds).numeric), sel.toString(), time, times, stale);
        }
        lastStale = stale[0];
        return out;
    }

    private static String conditions(Map<String, List<String>> where, Set<String> numeric) {
        StringJoiner w = new StringJoiner(" and ");
        where.forEach((d, codes) -> {
            if (codes.isEmpty()) return;
            String q = numeric.contains(d) ? "" : "'";
            for (String c : codes) if (!c.matches(q.isEmpty() ? "\\d+" : "[\\w.#-]+")) throw new IllegalArgumentException("\"" + c + "\" is not a code of " + d + ".");
            w.add(codes.size() == 1 ? d + "/Code eq " + q + codes.get(0) + q : d + "/Code in (" + q + String.join(q + "," + q, codes) + q + ")");
        });
        return w.toString();
    }

    private static Csv facts(String ds, String where, String select, String time, List<String> times, boolean[] stale) {
        String f = where;
        if (!times.isEmpty()) {
            boolean y = time.equals("Year");
            f += (f.isEmpty() ? "" : " and ") + (y ? "Year in (" + String.join(",", times) + ")" : time + "/Code in ('" + String.join("','", times) + "')");
        }
        String url = MART + ds + "/cur/Facts?%24format=csv&%24select=" + enc(select) + (f.isEmpty() ? "" : "&%24filter=" + enc(f));
        try {
            Csv c = parseCsv(fetch(url, DATA_AGE));
            stale[0] |= lastStale;
            return c;
        } catch (Refused e) {
            Matcher m = TOO_BIG.matcher(e.answer);
            if (!m.find()) {
                if (e.status == 404) throw new IllegalArgumentException("No UNCTAD dataset called " + ds + ". Find it with UNCTAD.search(\"words\").");
                throw e;
            }
            List<String> all = new ArrayList<>(times);
            if (all.isEmpty() && !time.isEmpty()) all.addAll(codeMap(ds, time).keySet());
            int parts = (int) Math.ceil(1.15 * Double.parseDouble(m.group(2)) / Double.parseDouble(m.group(1)));
            if (parts > 12 || all.size() < 2 * parts && all.size() < 2) throw new IllegalArgumentException("This selection of " + ds + " is too large for UNCTAD's service ("
                    + m.group(2) + " cells, at most " + m.group(1) + " at a time). Name codes for more dimensions, or fewer years.");
            parts = Math.min(Math.max(2, parts), all.size());
            Csv out = null;
            for (int i = 0; i < parts; i++) {
                Csv c = facts(ds, where, select, time, new ArrayList<>(all.subList(i * all.size() / parts, (i + 1) * all.size() / parts)), stale);
                if (out == null) out = c; else out.rows.addAll(c.rows);
            }
            return out;
        }
    }

    // ------------------------------------------------------------------ working with the tables

    /** The rows of one country (ISO code or name) of a table from {@link #get}, {@link #trade} or {@link #query(String, String, String, String)}. */
    public static Table country(Table t, String country) {
        String c = Economies.iso(one(country));
        StringColumn iso = t.stringColumn(t.containsColumn("iso3") ? "iso3" : t.containsColumn("Economy") ? "Economy" : t.containsColumn("Reporter") ? "Reporter" : "Market");
        Table out = t.where(iso.isEqualTo(c));
        if (out.rowCount() == 0) throw new IllegalArgumentException("No rows for " + country + " in this table. It has: "
                + String.join(", ", new LinkedHashSet<>(iso.asList())) + ".");
        return out;
    }

    /** A code column of a table from query. */
    private static boolean isCode(Column<?> c) { return c instanceof StringColumn && !c.name().endsWith("_label") && !c.name().equals("period"); }

    /**
     * One column per code, on the union of the dates: columns period, date, time, then the codes. For a table from
     * {@link #get}, column is an indicator and there is one column per country; for a table from query, column is
     * the dimension to spread, e.g. "Economy".
     */
    public static Table wide(Table t, String column) {
        boolean fromGet = t.containsColumn("iso3");
        if (!t.containsColumn(column)) throw new IllegalArgumentException("The table has no column " + column + ". It has: " + String.join(", ", t.columnNames()) + ".");
        String by = fromGet ? "iso3" : column, val = fromGet ? column : "value";
        if (!fromGet) for (Column<?> c : t.columns()) if (isCode(c) && !c.name().equals(by) && c.countUnique() > 1)
            throw new IllegalArgumentException("The table also has several codes of " + c.name() + ". Name one of them in the filter of UNCTAD.query first.");
        StringColumn g = t.stringColumn(by), p = t.stringColumn("period");
        DateColumn d = t.dateColumn("date");
        DoubleColumn v = t.doubleColumn(val);
        TreeMap<LocalDate, String> dates = new TreeMap<>();
        Map<String, Map<LocalDate, Double>> m = new LinkedHashMap<>();
        for (int i = 0; i < t.rowCount(); i++) {
            dates.put(d.get(i), p.get(i));
            String who = fromGet && !g.get(i).matches("[A-Z]{3}") ? t.stringColumn("country").get(i) : g.get(i);      // groups by name
            Double had = m.computeIfAbsent(who, k -> new HashMap<>()).put(d.get(i), v.getDouble(i));
            if (had != null) throw new IllegalArgumentException("More than one value for " + g.get(i) + " at " + p.get(i) + ": the table mixes frequencies or series.");
        }
        StringColumn pc = StringColumn.create("period");
        DateColumn dc = DateColumn.create("date");
        DoubleColumn tc = DoubleColumn.create("time");
        dates.forEach((k, x) -> { pc.append(x); dc.append(k); tc.append(decYear(k)); });
        Table out = Table.create(val.equals("value") ? t.name() : val, pc, dc, tc);
        m.forEach((k, s) -> {
            DoubleColumn c = DoubleColumn.create(k);
            for (LocalDate x : dates.keySet()) { Double y = s.get(x); c.append(y == null ? Double.NaN : y); }
            out.addColumns(c);
        });
        return out;
    }

    /** One line per country (or per combination of codes that varies) for one value column; shown in the Plots pane. */
    public static XYChart plot(Table t, String column) {
        XYChart c = Plot.small(cut(TITLES.getOrDefault(t.name() + "\0" + column, TITLES.getOrDefault(column, column)), 70), "", "");
        c.getStyler().setXAxisDecimalPattern("0");
        List<StringColumn> by = new ArrayList<>();
        if (t.containsColumn("country")) by.add(t.stringColumn("country"));
        else for (Column<?> x : t.columns()) if (isCode(x) && x.countUnique() > 1) by.add((StringColumn) x);
        DoubleColumn tm = t.doubleColumn("time"), v = t.doubleColumn(column);
        Map<String, TreeMap<Double, Double>> lines = new LinkedHashMap<>();
        for (int i = 0; i < t.rowCount(); i++) {
            if (Double.isNaN(v.getDouble(i))) continue;
            StringJoiner n = new StringJoiner(" ");
            for (StringColumn s : by) n.add(s.name().equals("country") ? cut(s.get(i), 28) : by.size() == 1 ? cut(label(s.name(), s.get(i)), 28) : s.get(i));
            lines.computeIfAbsent(by.isEmpty() ? column : n.toString(), k -> new TreeMap<>()).put(tm.getDouble(i), v.getDouble(i));
        }
        if (lines.isEmpty()) throw new IllegalArgumentException("Nothing to draw: " + column + " has no values.");
        if (lines.size() > 12) throw new IllegalArgumentException(lines.size() + " lines are too many for one chart. Keep some countries or codes first, e.g. UNCTAD.country(t, \"GBR\").");
        Color[] pal = {Plot.BLUE, Plot.ORANGE, new Color(40, 150, 70), new Color(200, 50, 50), new Color(120, 80, 170),
                new Color(0, 150, 160), new Color(140, 140, 140), new Color(170, 110, 40)};
        int k = 0;
        for (var e : lines.entrySet()) {
            double[] x = e.getValue().keySet().stream().mapToDouble(Double::doubleValue).toArray();
            double[] y = e.getValue().values().stream().mapToDouble(Double::doubleValue).toArray();
            Plot.ser(c, e.getKey(), x, y, pal[k++ % pal.length], false).setLineWidth(2f);
        }
        if (k > 1) {
            Plot.compactLegend(c, Styler.LegendPosition.OutsideS);
            c.getStyler().setLegendLayout(Styler.LegendLayout.Horizontal);
            double lo = Double.POSITIVE_INFINITY, hi = Double.NEGATIVE_INFINITY;           // room for the legend above the lines
            for (var l : lines.values()) for (double y : l.values()) { lo = Math.min(lo, y); hi = Math.max(hi, y); }
            if (hi > lo) c.getStyler().setYAxisMax(hi + 0.15 * (hi - lo));
        } else c.getStyler().setLegendVisible(false);
        Plot.show(c);
        return c;
    }

    /** The rows between two dates ("" = open end). A year or quarter as end date counts to its last day. */
    public static Table between(Table t, String start, String end) {
        LocalDate from = from(start), to = to(end);
        Table out = t;
        if (from != null) out = out.where(out.dateColumn("date").isOnOrAfter(from));
        if (to != null) out = out.where(out.dateColumn("date").isOnOrBefore(to));
        return out;
    }

    /** Only the rows where every number column has a value. */
    public static Table complete(Table t) {
        Table out = t;
        for (String n : t.columnNames()) if (t.column(n) instanceof DoubleColumn) out = out.where(out.doubleColumn(n).isNotMissing());
        return out;
    }

    /** Saves a table as CSV; missing values are left empty. */
    public static void writeCsv(Table t, String file) {
        StringBuilder b = new StringBuilder();
        for (int j = 0; j < t.columnCount(); j++) b.append(j == 0 ? "" : ",").append(quote(t.column(j).name()));
        b.append('\n');
        for (int i = 0; i < t.rowCount(); i++) {
            for (int j = 0; j < t.columnCount(); j++) {
                if (j > 0) b.append(',');
                if (t.column(j) instanceof DoubleColumn d) { if (!Double.isNaN(d.getDouble(i))) b.append(d.getDouble(i)); }
                else b.append(quote(t.column(j).getString(i)));
            }
            b.append('\n');
        }
        try {
            Path p = Path.of(file).toAbsolutePath();
            Files.createDirectories(p.getParent());
            Files.writeString(p, b.toString());
            if (!quiet) System.out.println("saved " + t.rowCount() + " rows to " + p);
        } catch (IOException e) { throw new IllegalStateException("Could not write " + file + ": " + e.getMessage()); }
    }

    private static String quote(String s) { return s.matches("(?s).*[\",\\n].*") ? "\"" + s.replace("\"", "\"\"") + "\"" : s; }

    // ------------------------------------------------------------------ countries and dates

    /** UNCTAD codes for "ZMB MWI", "Zambia, South Africa", "SADC" ...; an empty list for "all" single economies. */
    static List<String> countryCodes(String countries) {
        if (countries == null || countries.isBlank()) throw new IllegalArgumentException("Name at least one country, e.g. \"ZMB\", or \"all\".");
        String s = countries.strip();
        if (s.equalsIgnoreCase("all")) return List.of();
        List<String> parts = s.contains(",") || s.contains(";") ? List.of(s.split("[,;]")) : Economies.find(s) != null ? List.of(s) : List.of(s.split("[\\s+]+"));
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (String p0 : parts) {
            String p = p0.strip();
            if (p.isEmpty()) continue;
            String members = Economies.MEMBERS.get(p.toUpperCase(Locale.ROOT)), c = Economies.find(p);
            if (members != null) for (String m : members.split(" ")) out.add(Economies.find(m));
            else if (c != null) out.add(c);
            else throw new IllegalArgumentException("Unknown country \"" + p + "\". Use ISO codes (\"ZMB MWI\"), or names separated by commas "
                        + "(\"Zambia, South Africa\"). UNCTAD.groups() lists the groups.");
        }
        return new ArrayList<>(out);
    }

    private static String areaName(String code, String label) { return Economies.NAME.getOrDefault(code, label).strip(); }

    private static final Pattern DATE = Pattern.compile("(\\d{4})(?:[- ]?([QS])0?(\\d)|[-/M](\\d{1,2})(?:-(\\d{1,2}))?)?");

    /** {first day, last day} of 2000, 2000Q1, 2000S2, 2000-01, 2000M01 or 2000-01-31. */
    private static LocalDate[] span(String s) {
        Matcher m = DATE.matcher(s.strip().toUpperCase(Locale.ROOT));
        try {
            if (m.matches()) {
                int y = Integer.parseInt(m.group(1));
                int k = m.group(2) == null ? 0 : m.group(2).equals("Q") ? 3 : 6;
                LocalDate a = k > 0 ? LocalDate.of(y, k * Integer.parseInt(m.group(3)) - k + 1, 1)
                        : LocalDate.of(y, m.group(4) == null ? 1 : Integer.parseInt(m.group(4)), m.group(5) == null ? 1 : Integer.parseInt(m.group(5)));
                return new LocalDate[]{a, m.group(5) != null ? a : a.plusMonths(k > 0 ? k : m.group(4) != null ? 1 : 12).minusDays(1)};
            }
        } catch (java.time.DateTimeException ignored) { }
        throw new IllegalArgumentException("Unrecognised date \"" + s + "\". Use \"2000\", \"2000Q1\", \"2000-01\" or \"today\".");
    }
    private static boolean today(String s) { return s.strip().equalsIgnoreCase("today") || s.strip().equalsIgnoreCase("now"); }
    private static LocalDate from(String s) { return s == null || s.isBlank() ? null : today(s) ? LocalDate.now() : span(s)[0]; }
    private static LocalDate to(String s) { return s == null || s.isBlank() ? null : today(s) ? LocalDate.now() : span(s)[1]; }
    private static boolean inDates(String period, String start, String end) {
        LocalDate d = periodDate(period), a = from(start), b = to(end);
        return (a == null || !d.isBefore(a)) && (b == null || !d.isAfter(b));
    }

    /** UNCTAD's 2025Q01, 2025M06, 2025S02 and 2025A00 as 2025Q1, 2025-06, 2025S2 and 2025; growth from 2023 to 2024 (20232024) as 2024, from 2015 to 2024 as 2015-2024. */
    static String nicePeriod(String p) {
        if (p.matches("\\d{8}")) return Integer.parseInt(p.substring(4)) - Integer.parseInt(p.substring(0, 4)) == 1 ? p.substring(4) : p.substring(0, 4) + "-" + p.substring(4);
        if (p.endsWith("A00")) return p.substring(0, 4);
        return p.replaceFirst("([QS])0", "$1").replace('M', '-');
    }

    /** The first day of a period: 2020, 2020Q3, 2020S2 or 2020-07; of its last year for a span such as 2015-2024. */
    public static LocalDate periodDate(String p) { String n = nicePeriod(p); return span(n.matches("\\d{4}-\\d{4}") ? n.substring(5) : n)[0]; }

    /** A date as a decimal year: 2000-01-01 is 2000.0 and 2000-04-01 is 2000.25. */
    public static double decYear(LocalDate d) {
        return d.getYear() + (d.getMonthValue() - 1) / 12.0 + (d.getDayOfMonth() - 1) / (12.0 * d.lengthOfMonth());
    }

    // ------------------------------------------------------------------ the CSV answers

    static final class Csv {
        String[] head; final List<String[]> rows = new ArrayList<>();

        int col(String id) {
            for (int j = 0; j < head.length; j++) if (head[j].equals(id)) return j;
            throw new IllegalStateException("UNCTAD's answer has no column " + id + ". Columns: " + String.join(", ", head));
        }
        /** The column of the period, -1 when the dataset has no dates. */
        int period() {
            for (String id : List.of("Quarter_Code", "Month_Code", "Period_Code", "Year"))
                for (int j = 0; j < head.length; j++) if (head[j].equals(id)) return j;
            return -1;
        }
    }

    static Csv parseCsv(String text) {
        Csv d = new Csv();
        List<String> f = new ArrayList<>();
        StringBuilder b = new StringBuilder();
        boolean in = false;
        for (int i = 0; i <= text.length(); i++) {
            char c = i < text.length() ? text.charAt(i) : '\n';
            if (in) {
                if (c != '"') b.append(c);
                else if (i + 1 < text.length() && text.charAt(i + 1) == '"') { b.append('"'); i++; }
                else in = false;
            } else if (c == '"') in = true;
            else if (c == ',' || c == '\n') {
                f.add(b.toString().strip()); b.setLength(0);
                if (c == '\n') {
                    if (f.size() > 1) { if (d.head == null) d.head = f.toArray(new String[0]); else if (f.size() == d.head.length) d.rows.add(f.toArray(new String[0])); }
                    f.clear();
                }
            } else if (c != '\r') b.append(c);
        }
        if (d.head == null) throw new IllegalStateException("UNCTAD's answer is not a data table: " + cut(text.strip(), 200));
        return d;
    }

    // ------------------------------------------------------------------ download and cache

    /** An answer in which UNCTAD refuses the request. */
    private static final class Refused extends IllegalArgumentException {
        final int status; final String answer;
        Refused(int status, String answer, String url) {
            super("UNCTAD did not accept the request (" + status + "): " + cut(answer.strip(), 240) + "\n" + url);
            this.status = status; this.answer = answer;
        }
    }

    /** The text at an address, from the cache when fresh. */
    private static String fetch(String url, Duration maxAge) {
        lastStale = false;
        if (downloader != null) {
            String a = downloader.apply(url);
            if (a.startsWith("{\"error\"")) throw new Refused(400, a, url);
            return a;
        }
        Path file = cacheDir().resolve(UUID.nameUUIDFromBytes(url.getBytes(StandardCharsets.UTF_8)) + ".txt");
        try {
            if (Files.exists(file) && Files.getLastModifiedTime(file).toInstant().isAfter(Instant.now().minus(maxAge))) return Files.readString(file);
        } catch (IOException ignored) { }
        if (verbose) System.out.println("UNCTAD: " + url);
        else if (!quiet) System.out.println("UNCTAD: downloading " + url.substring(BASE.length()).replaceAll("\\?.*$", "").replaceAll("^(datamart-api|api)/|/cur|%24", "") + " ...");
        String why = "";
        for (int attempt = 1; attempt <= 2; attempt++) {
            Answer a = attempt == 1 ? viaJava(url) : viaCurl(url);                 // some Windows networks only let curl through
            if (a.status == 200) {
                String body = a.body.startsWith("\uFEFF") ? a.body.substring(1) : a.body;
                try { Files.createDirectories(cacheDir()); Files.writeString(file, body); } catch (IOException ignored) { }
                return body;
            }
            if (a.status == 400 || a.status == 404 || a.status == 414) throw new Refused(a.status, a.body, url);
            if (a.status == 429) { why = "it answered 429, too many downloads; wait a while and try again"; break; }
            if (a.status > 0 || why.isEmpty()) why = a.status > 0 ? "it answered " + a.status : a.body;
        }
        try { if (Files.exists(file)) { lastStale = true; return Files.readString(file); } } catch (IOException ignored) { }
        throw new IllegalStateException("Could not get the data from UNCTAD (unctadstat-api.unctad.org): " + why + ".");
    }

    private record Answer(int status, String body) {}

    private static Answer viaJava(String url) {
        try {
            if (http == null) http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                    .connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NORMAL).build();
            HttpRequest rq = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(90))
                    .header("User-Agent", UA).header("Accept-Language", "en").build();
            HttpResponse<String> rs = http.send(rq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new Answer(rs.statusCode(), rs.body());
        } catch (IOException e) {
            return new Answer(0, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Answer(0, "interrupted");
        }
    }

    /** With the curl command, which is part of Windows 10 and 11 (UNCTAD_CURL names another one). */
    private static Answer viaCurl(String url) {
        String exe = System.getenv("UNCTAD_CURL");
        if (exe == null || exe.isBlank()) exe = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win") ? "curl.exe" : "curl";
        Path tmp = null;
        try {
            tmp = Files.createTempFile("njava-unctad", ".txt");
            Process p = new ProcessBuilder(exe, "-s", "-L", "--compressed", "--connect-timeout", "15", "--max-time", "120", "-A", UA,
                    "-H", "Accept-Language: en", "-o", tmp.toString(), "-w", "%{http_code}", url).start();
            String code = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
            int rc = p.waitFor();
            if (rc != 0) return new Answer(0, "no connection (curl error " + rc + ")");
            return new Answer(Integer.parseInt(code), Files.readString(tmp, StandardCharsets.UTF_8));
        } catch (IOException | NumberFormatException e) {
            return new Answer(0, "no connection");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Answer(0, "interrupted");
        } finally {
            if (tmp != null) try { Files.deleteIfExists(tmp); } catch (IOException ignored) { }
        }
    }

    // ------------------------------------------------------------------ small helpers

    private static StringColumn[] cols(String... names) { return Arrays.stream(names).map(StringColumn::create).toArray(StringColumn[]::new); }
    private static String staleNote() { return Out.reading("No connection to UNCTAD, so this is an older copy from " + cacheDir() + ".") + "\n"; }
    private static String cut(String s, int n) { return s.length() <= n ? s : s.substring(0, n - 3) + "..."; }
    private static double number(String s) { try { return s.isBlank() ? Double.NaN : Double.parseDouble(s); } catch (NumberFormatException e) { return Double.NaN; } }
    private static String minMax(StringColumn p) {
        String a = null, b = null;
        for (String s : p) { if (a == null || s.compareTo(a) < 0) a = s; if (b == null || s.compareTo(b) > 0) b = s; }
        return a == null ? "-" : a + " to " + b;
    }
    private static String str(Object o) { return o == null ? "" : o.toString(); }
    @SuppressWarnings("unchecked") private static Map<String, Object> map(Object o) { return o instanceof Map ? (Map<String, Object>) o : Map.of(); }
    @SuppressWarnings("unchecked") private static List<Object> list(Object o) { return o instanceof List ? (List<Object>) o : List.of(); }
    private static void add(StringColumn[] c, String... v) { for (int j = 0; j < v.length; j++) c[j].append(v[j]); }
    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20"); }
    private static String cutDate(Object o) { String s = str(o); return s.length() > 10 ? s.substring(0, 10) : s; }
    private static String measureCode(String m) { String c = m.strip().toUpperCase(Locale.ROOT); return c.startsWith("M") ? c.substring(1) : c; }
    /** Text the console can show in one column width per letter. */
    private static String plain(String s) { return s.strip().replace('\u2013', '-').replace('\u2019', '\'').replace("\u2026", "...").replace("\u00a2", "cents").replace("\u00b0", "").replaceAll("\\s+", " "); }
    /** "TradeMatrix" from US.TradeMatrix or from the address of a Data Centre page. */
    private static String shortId(String d) {
        String s = d.strip().replaceAll("[?#].*$", "").replaceAll("/+$", "");
        s = s.substring(s.lastIndexOf('/') + 1);
        return s.regionMatches(true, 0, "US.", 0, 3) ? s.substring(3) : s;
    }
}
