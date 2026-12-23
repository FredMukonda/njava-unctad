// UNCTAD data in NJava: how much do metal prices move the exports of Zambia and its neighbours?
// Workbench: paste it into the console. Needs internet the first time (answers are kept for a day); no key is needed.

// ===== Step 1: yearly exports, and UNCTAD's price index of minerals, ores and metals =
String[] who = {"ZMB", "ZAF", "MWI", "TZA"};
Table x = UNCTAD.get("ZMB ZAF MWI TZA", "exports", "1995", "2025");
Table c = UNCTAD.commodity("metals", "A", "1995", "2025");
UNCTAD.plot(c, "metals");
double[] price = Data.col(c, "metals");

// ===== Step 2: growth of exports = a + b growth of the metals price =================
// Growth rates are 100 times the change in logs, so b is an elasticity.
double[] slope = new double[who.length];
double[] band = new double[who.length];
for (int i = 0; i < who.length; i++) {
    double[] e = Data.col(UNCTAD.country(x, who[i]), "exports");
    double[] dx = new double[e.length - 1];
    double[] dp = new double[e.length - 1];
    for (int t = 1; t < e.length; t++) {
        dx[t - 1] = 100 * Math.log(e[t] / e[t - 1]);
        dp[t - 1] = 100 * Math.log(price[t] / price[t - 1]);
    }
    Ols fit = Ols.fit("exports of " + who[i], dx, new String[]{"metals_price"}, dp).robust();
    fit.summary();
    slope[i] = fit.beta[1];
    band[i] = 1.96 * fit.se[1];
}

// ===== Step 3: compare the countries ================================================
for (int i = 0; i < who.length; i++)
    System.out.println(String.format("%s: metal prices up 10%% goes with exports up %.1f%% in the same year (+/- %.1f)", who[i], 10 * slope[i], 10 * band[i]));
Plot.show(Plot.errorBars("Exports and metal prices, 1996-2025", "% more exports per 1% on metal prices", who, slope, band));
// This is an association over 30 years, not a causal effect: world demand moves prices and export volumes together.

// ===== Step 4: how concentrated are the exports? ====================================
Table k = UNCTAD.get("ZMB ZAF MWI TZA", "export_concentration", "1995", "2025");
UNCTAD.plot(k, "export_concentration");              // 1 means a single product
Data.show(UNCTAD.wide(k, "export_concentration").last(5));
