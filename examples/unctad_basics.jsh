// UNCTAD data in NJava (package njava.unctad): first steps, with Zambia and its neighbours.
// Workbench: paste it into the console. Needs internet the first time (answers are kept for a day); no key is needed.

// ===== Step 1: the ready-made indicators ============================================
UNCTAD.indicators();

// ===== Step 2: exports and terms of trade ===========================================
Table t = UNCTAD.get("Zambia, Malawi, Botswana, Zimbabwe", "exports terms_of_trade fdi_inflow_gdp", "2005", "today");
UNCTAD.plot(t, "exports");
UNCTAD.plot(t, "terms_of_trade");

// ===== Step 3: print a table, and pick from it ======================================
Data.show(t, 10);                                   // the first 10 rows; Data.show(t) prints them all
Table zambia = UNCTAD.country(t, "Zambia");         // one country
Data.show(zambia);
Table wide = UNCTAD.wide(t, "exports");             // one column per country
Data.show(wide);
double[] tot = Data.col(UNCTAD.complete(zambia), "terms_of_trade");
Stats.describe(new String[]{"Zambia, terms of trade"}, tot);

// ===== Step 4: who Zambia trades with, and what it sells ============================
// Switzerland ranks high because trading houses based there buy the copper, wherever it is shipped.
Table partners = UNCTAD.partners("Zambia", "exports");
Table products = UNCTAD.products("Zambia", "exports");
Table suppliers = UNCTAD.partners("Zambia", "imports", 2024, 10);

// ===== Step 5: trade with some partners, year by year ===============================
Table m = UNCTAD.trade("Zambia", "South Africa, China, DR Congo", "imports", "1995", "");
UNCTAD.plot(m, "imports");
Table copper = UNCTAD.trade("Zambia", "World", "exports", "682", "1995", "");      // 682 is copper
UNCTAD.plot(copper, "exports");

// ===== Step 6: commodity prices =====================================================
Table c = UNCTAD.commodity("metals fuels food", "M", "2000", "");
UNCTAD.plot(c, "metals");
Data.show(c.last(6));

// ===== Step 7: any other UNCTAD dataset =============================================
UNCTAD.search("tariff");                            // find it
UNCTAD.info("Tariff");                              // its dimensions and measures
UNCTAD.codes("Tariff", "ProductCategory");          // the codes of one dimension
String pick = "Market=ZMB Origin=0000 DutyType=1302 ProductCategory=03+05+08 MEASURE=4031";
Table z = UNCTAD.query("Tariff", pick, "2015", ""); // tariffs Zambia applies, by kind of product
Data.show(UNCTAD.wide(z, "ProductCategory"));
UNCTAD.plot(z, "value");

// ===== Step 8: save to CSV ==========================================================
UNCTAD.writeCsv(t, "output/unctad_neighbours.csv");
