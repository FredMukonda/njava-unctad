// Offline tests of njava.unctad on saved UNCTAD answers. In the NJava console, from this folder: /open tests/run_tests.jsh
import java.time.LocalDate;
int failed = 0;
int done = 0;
void check(String what, boolean ok) { done++; System.out.println((ok ? "ok      " : "FAILED  ") + what); if (!ok) failed++; }
String err(Runnable r) { try { r.run(); return ""; } catch (RuntimeException e) { return String.valueOf(e.getMessage()); } }
String file(String n) { try { return Files.readString(Path.of("tests/data", n)); } catch (IOException e) { throw new UncheckedIOException(e); } }
List<String> asked = new ArrayList<>();
String last() { return java.net.URLDecoder.decode(asked.get(asked.size() - 1), java.nio.charset.StandardCharsets.UTF_8); }
String answer(String u) {
    asked.add(u);
    if (u.endsWith("api/datacenter")) return file("catalogue.json");
    String set = u.contains("US.Tariff") ? "tariff" : u.contains("US.LSCI") ? "ships" : "";
    if (u.endsWith("metadata")) return file(set + "_metadata.xml");
    if (u.contains("reportMetadata")) return file(set + "_report.json");
    if (u.contains("ProductCategories")) return file("tariff_products.csv");
    if (u.contains("US.TradeMatrix")) return file("partners.csv");
    if (!set.isEmpty()) return u.contains("2099") ? file(set + ".csv").lines().findFirst().get() + "\n" : file(set + ".csv");
    if (u.contains("US.FdiFlowsStock")) return "{\"error\":{\"code\":\"400\",\"message\":\"The request exceed the maximal size. Maximal size : 100. Estimated size : 5000.\"}}";
    if (u.contains("Flow%2FCode%20eq%20%2701%27") && u.contains("2020%2C")) return "{\"error\":{\"code\":\"400\",\"message\":\"The request exceed the maximal size. Maximal size : 100. Estimated size : 150.\"}}";
    return file("exports.csv");
}
UNCTAD.downloader(u -> answer(u));
UNCTAD.quiet(true);
Table g = UNCTAD.get("Zambia, Malawi, Eastern Africa", "x=exports", "2020", "2024");
check("get: rows and columns", g.rowCount() == 15 && g.columnNames().equals(List.of("country", "iso3", "period", "date", "time", "x")));
check("get: a value in US$ million", Math.abs(UNCTAD.between(UNCTAD.country(g, "ZMB"), "2024", "2024").doubleColumn("x").getDouble(0) - 11275.829503) < 1e-6);
check("get: the address", last().contains("US.TradeMerchTotal/cur/Facts") && last().contains("Economy/Code in ('894','454','5121') and Flow/Code eq '02' and Year in (2020,2021,2022,2023,2024)"));
Table w = UNCTAD.wide(g, "x");
check("wide: countries by ISO code, groups by name", w.rowCount() == 5 && w.containsColumn("ZMB") && w.containsColumn("Eastern Africa"));
Table im = UNCTAD.get("ZMB MWI 5121", "imports", "2020", "2024");
check("too large a request is split by year", last().contains("Year in (2022,2023,2024)") && im.rowCount() == 15);
check("far too large a request is explained", err(() -> UNCTAD.get("ZMB", "fdi_inflow", "2020", "2024")).contains("too large"));
Table q = UNCTAD.query("US.Tariff", "Market=ZMB Origin=0000 DutyType=1302 ProductCategory=03+05 MEASURE=4031", "", "");
check("query: names and codes", last().contains("Market/Code eq '894'") && last().contains("ProductCategory/Code in ('03','05')") && last().contains("M4031/Value"));
check("query: columns", q.containsColumn("Market") && q.stringColumn("Market").get(0).equals("ZMB") && q.containsColumn("ProductCategory_label") && q.containsColumn("value"));
check("query: wide", UNCTAD.wide(q, "ProductCategory").containsColumn("05"));
check("query: wrong code explained", err(() -> UNCTAD.query("Tariff", "ProductCategory=99", "2099", "2099")).contains("ProductCategory has no code 99"));
check("query: wrong dimension explained", err(() -> UNCTAD.query("Tariff", "Economy=ZMB")).contains("Market"));
check("query: wrong measure explained", err(() -> UNCTAD.query("Tariff", "MEASURE=1")).contains("Weighted average"));
check("query: page address as dataset", UNCTAD.query("https://unctadstat.unctad.org/datacentre/dataviewer/US.Tariff", "Market=ZMB MEASURE=4031").rowCount() == q.rowCount());
Table s = UNCTAD.get("Tanzania", "ship_connectivity", "Q", "2024Q2", "2024Q4");
check("quarterly data and dates", s.rowCount() == 3 && s.stringColumn("period").get(0).equals("2024Q2") && s.dateColumn("date").get(0).equals(LocalDate.of(2024, 4, 1)));
Table p = UNCTAD.partners("Zambia", "exports", 2024, 5);
check("partners: single economies, largest first", p.rowCount() == 5 && !p.stringColumn("partner").asList().contains("World") && p.doubleColumn("value").getDouble(0) >= p.doubleColumn("value").getDouble(1));
check("datasets and search list", UNCTAD.datasets().stringColumn("dataset").contains("Tariff"));
check("no data explained", err(() -> UNCTAD.get("ZMB", "exports", "2050", "2051")).contains("UNCTAD has no exports"));
check("wrong indicator explained", err(() -> UNCTAD.get("ZMB", "exprots")).contains("UNCTAD.indicators()"));
check("wrong frequency explained", err(() -> UNCTAD.get("ZMB", "gdp", "Q", "", "")).contains("frequency A"));
check("wrong country explained", err(() -> UNCTAD.get("Narnia", "exports")).contains("Unknown country"));
check("start after end explained", err(() -> UNCTAD.get("ZMB", "exports", "2024", "2020")).contains("after the end"));
check("wrong flow explained", err(() -> UNCTAD.partners("ZMB", "sales")).contains("exports"));
UNCTAD.get("SACU", "exports", "2020", "2024");
check("a regional community is its members", last().contains("('072','748','426','516','710')"));
check("dates", UNCTAD.periodDate("2020Q3").equals(LocalDate.of(2020, 7, 1)) && UNCTAD.periodDate("2020S02").equals(LocalDate.of(2020, 7, 1)) && UNCTAD.periodDate("2025M06").equals(LocalDate.of(2025, 6, 1)) && UNCTAD.periodDate("20152024").equals(LocalDate.of(2024, 1, 1)) && UNCTAD.decYear(LocalDate.of(2000, 4, 1)) == 2000.25);
UNCTAD.downloader(null); UNCTAD.quiet(false);
System.out.println(failed == 0 && done == 24 ? "All 24 tests passed." : failed + " failed, " + (24 - done) + " did not run.");
