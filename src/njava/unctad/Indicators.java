package njava.unctad;

/** The ready-made indicators of {@link UNCTAD#get}: dataset, filter, measure, divisor, frequencies, description and unit. */
final class Indicators {
    private Indicators() {}

    private static void a(String name, String dataset, String filter, String measure, double divide, String description, String unit) {
        UNCTAD.define(name, dataset, filter, measure, divide, "A", description, unit);
    }

    static void register() {
        String c = "Economy={c}", x = c + " Flow=02", m = c + " Flow=01", usd = "US$ million";
        // trade in goods
        a("exports", "TradeMerchTotal", x, "0100", 1e6, "Goods exports", usd);
        a("imports", "TradeMerchTotal", m, "0100", 1e6, "Goods imports", usd);
        a("exports_growth", "TradeMerchTotal", x, "4023", 1, "Goods exports, growth on a year ago", "%");
        a("imports_growth", "TradeMerchTotal", m, "4023", 1, "Goods imports, growth on a year ago", "%");
        a("export_world_share", "TradeMerchTotal", x, "5011", 1, "Share of world goods exports", "%");
        a("trade_balance", "TradeMerchBalance", c + " Flow=14", "0100", 1e6, "Goods exports less imports", usd);
        a("terms_of_trade", "TermsOfTrade", c + " Index=7", "6475", 1, "Terms of trade", "2015 = 100");
        a("export_volume", "TermsOfTrade", c + " Index=3", "6475", 1, "Volume of goods exports", "2015 = 100");
        a("import_volume", "TermsOfTrade", c + " Index=4", "6475", 1, "Volume of goods imports", "2015 = 100");
        a("export_prices", "TermsOfTrade", c + " Index=5", "6475", 1, "Unit value of goods exports", "2015 = 100");
        a("import_prices", "TermsOfTrade", c + " Index=6", "6475", 1, "Unit value of goods imports", "2015 = 100");
        a("purchasing_power", "TermsOfTrade", c + " Index=8", "6475", 1, "Purchasing power of exports", "2015 = 100");
        a("export_concentration", "ConcentDiversIndices", x, "6036", 1, "Export product concentration", "0 to 1");
        a("export_diversification", "ConcentDiversIndices", x, "6037", 1, "Distance of exports from the world pattern", "0 to 1");
        a("products_exported", "ConcentDiversIndices", x, "3700", 1, "Products exported", "number");
        a("tariff", "Tariff", "Market={c} ProductCategory=13 Origin=0000 DutyType=1302", "4031", 1, "Applied tariff, manufactures and metals", "%");
        a("tariff_mfn", "Tariff", "Market={c} ProductCategory=13 Origin=0000 DutyType=1301", "4031", 1, "MFN tariff, manufactures and metals", "%");
        // services and the balance of payments
        a("services_exports", "TradeServCatTotal", x + " Category=S", "0100", 1e6, "Services exports", usd);
        a("services_imports", "TradeServCatTotal", m + " Category=S", "0100", 1e6, "Services imports", usd);
        a("travel_exports", "TradeServCatTotal", x + " Category=SD", "0100", 1e6, "Travel (tourism) exports", usd);
        a("transport_imports", "TradeServCatTotal", m + " Category=SC", "0100", 1e6, "Transport services imports", usd);
        a("digital_exports", "DigitallyDeliverableServices", x + " Category=SDDL", "0100", 1e6, "Digitally deliverable services exports", usd);
        a("openness", "GoodsAndServTradeOpennessBpm6", c + " Series=2106 Flow=21", "5025", 1, "Exports plus imports, goods and services", "% of GDP");
        a("current_account", "CurrAccBalance", c, "5025", 1, "Current account balance", "% of GDP");
        a("current_account_usd", "CurrAccBalance", c, "0100", 1e6, "Current account balance", usd);
        a("remittances", "Remittances", c + " Flow=15", "0100", 1e6, "Personal remittances received", usd);
        a("remittances_gdp", "Remittances", c + " Flow=15", "5025", 1, "Personal remittances received", "% of GDP");
        // foreign direct investment
        String in = c + " Direction=1 Flow=", out = c + " Direction=2 Flow=";
        a("fdi_inflow", "FdiFlowsStock", in + "08", "0100", 1e6, "Foreign direct investment, inflow", usd);
        a("fdi_inflow_gdp", "FdiFlowsStock", in + "08", "5025", 1, "Foreign direct investment, inflow", "% of GDP");
        a("fdi_inflow_gfcf", "FdiFlowsStock", in + "08", "5026", 1, "Foreign direct investment, inflow", "% of fixed investment");
        a("fdi_outflow", "FdiFlowsStock", out + "08", "0100", 1e6, "Foreign direct investment, outflow", usd);
        a("fdi_stock", "FdiFlowsStock", in + "09", "0100", 1e6, "Foreign direct investment, inward stock", usd);
        a("fdi_stock_gdp", "FdiFlowsStock", in + "09", "5025", 1, "Foreign direct investment, inward stock", "% of GDP");
        a("fdi_outstock", "FdiFlowsStock", out + "09", "0100", 1e6, "Foreign direct investment, outward stock", usd);
        // the economy
        a("gdp", "GDPTotal", c, "0100", 1e6, "GDP at current prices", usd);
        a("gdp_per_capita", "GDPTotal", c, "0110", 1, "GDP per person at current prices", "US$");
        a("real_gdp", "GDPTotal", c, "0951", 1e6, "GDP at 2020 prices", usd);
        a("real_gdp_per_capita", "GDPTotal", c, "0960", 1, "GDP per person at 2020 prices", "US$");
        a("growth", "GDPTotal", c, "4032", 1, "Real GDP growth", "%");
        a("growth_per_capita", "GDPTotal", c, "4033", 1, "Real GDP growth per person", "%");
        String s = c + " Component=";
        a("consumption", "GDPComponent", s + "02", "5025", 1, "Household consumption", "% of GDP");
        a("government", "GDPComponent", s + "05", "5025", 1, "Government consumption", "% of GDP");
        a("investment", "GDPComponent", s + "09", "5025", 1, "Fixed investment", "% of GDP");
        a("agriculture", "GDPComponent", s + "42", "5025", 1, "Agriculture, share of output", "%");
        a("industry", "GDPComponent", s + "43", "5025", 1, "Industry, share of output", "%");
        a("manufacturing", "GDPComponent", s + "46", "5025", 1, "Manufacturing, share of output", "%");
        a("services", "GDPComponent", s + "49", "5025", 1, "Services, share of output", "%");
        a("inflation", "Cpi_A", c, "4017", 1, "Consumer price inflation", "%");
        a("cpi", "Cpi_A", c, "6476", 1, "Consumer price index", "2020 = 100");
        a("exchange_rate", "ExchangeRateCrosstab", "ForeignEconomy={c} Economy=840", "4001", 1, "Exchange rate, year average", "currency per US$");
        a("population", "PopTotal", c, "3700", 1e3, "Population", "thousand");
        a("population_growth", "PopTotal", c, "4017", 1, "Population growth", "%");
        a("urban", "PopTotal", c, "5044", 1, "Urban population", "% of population");
        a("dependency", "PopDependency", c + " Series=7120", "3759", 1, "Dependants per 100 people aged 15 to 64", "ratio");
        // development indices
        String p = c + " Category=", k = "Productive capacities: ";
        a("pci", "PCI", p + "00", "6080", 1, "Productive Capacities Index", "0 to 100");
        a("pci_structure", "PCI", p + "10", "6080", 1, k + "structural change", "0 to 100");
        a("pci_energy", "PCI", p + "20", "6080", 1, k + "energy", "0 to 100");
        a("pci_human", "PCI", p + "30", "6080", 1, k + "human capital", "0 to 100");
        a("pci_institutions", "PCI", p + "40", "6080", 1, k + "institutions", "0 to 100");
        a("pci_natural", "PCI", p + "50", "6080", 1, k + "natural capital", "0 to 100");
        a("pci_ict", "PCI", p + "60", "6080", 1, k + "ICT", "0 to 100");
        a("pci_transport", "PCI", p + "70", "6080", 1, k + "transport", "0 to 100");
        a("pci_private", "PCI", p + "80", "6080", 1, k + "private sector", "0 to 100");
        a("technology", "FTRI", p + "FTRI00", "6700", 1, "Frontier technology readiness", "0 to 1");
        // shipping (countries with sea ports)
        a("container_traffic", "ContPortThroughput", c, "1900", 1e3, "Containers through the ports", "thousand TEU");
        UNCTAD.define("ship_connectivity", "LSCI", c, "6047", 1, "Q", "Liner shipping connectivity", "Q1 2023 = 100");
        UNCTAD.define("ship_connectivity", "LSCI_M", c, "6048", 1, "M", "Liner shipping connectivity", "Feb 2023 = 100");
        // quarterly
        UNCTAD.define("services_exports", "TotAndComServicesQuarterly", x + " Category=S", "0100", 1e6, "Q", "Services exports", usd);
        UNCTAD.define("services_imports", "TotAndComServicesQuarterly", m + " Category=S", "0100", 1e6, "Q", "Services imports", usd);
        UNCTAD.define("export_volume", "MerchVolumeQuarterly", x, "6492", 1, "Q", "Volume of goods exports, seasonally adjusted", "2005 = 100");
        UNCTAD.define("import_volume", "MerchVolumeQuarterly", m, "6492", 1, "Q", "Volume of goods imports, seasonally adjusted", "2005 = 100");
    }
}
