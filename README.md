# njava-unctad

**UNCTAD data: trade, investment, tariffs, commodity prices and any UNCTADstat dataset**, a package for
[NJava](https://github.com/FredMukonda), the pure-Java econometrics platform.

It reads the [UNCTADstat Data Centre](https://unctadstat.unctad.org/datacentre/) of UN Trade and Development into tables.
No key is needed. The data cover nearly all countries, Zambia and its neighbours included, and regions such as Eastern Africa.

## Install

In the NJava Workbench (or the `njava` console), type:

```java
xenoInstall("unctad");
```

## Ready-made indicators

```java
Table t = UNCTAD.get("Zambia, Malawi, Botswana", "exports terms_of_trade", "2005", "today");
UNCTAD.plot(t, "exports");
Data.show(t);                                       // print the table
Table z = UNCTAD.country(t, "ZMB");                 // one country, ready for Data.col, Ols and Var
Table w = UNCTAD.wide(t, "exports");                // one column per country
Table q = UNCTAD.get("Zambia", "services_exports", "Q", "2015", "");        // quarterly
```

Countries are ISO codes (`"ZMB MWI"`), names separated by commas, UNCTAD groups (`World`, `Africa`, `Eastern Africa`,
`LDCs` ...; `UNCTAD.groups()` lists them), `SADC`, `COMESA`, `EAC` or `SACU` (written out as their members), or `"all"`.
Rename an indicator with `x=exports`.

| name | frequencies | what it is |
|---|---|---|
| `exports` | A | Goods exports, US$ million |
| `imports` | A | Goods imports, US$ million |
| `exports_growth` | A | Goods exports, growth on a year ago, % |
| `imports_growth` | A | Goods imports, growth on a year ago, % |
| `export_world_share` | A | Share of world goods exports, % |
| `trade_balance` | A | Goods exports less imports, US$ million |
| `terms_of_trade` | A | Terms of trade, 2015 = 100 |
| `export_volume` | A Q | Volume of goods exports, 2015 = 100 |
| `import_volume` | A Q | Volume of goods imports, 2015 = 100 |
| `export_prices` | A | Unit value of goods exports, 2015 = 100 |
| `import_prices` | A | Unit value of goods imports, 2015 = 100 |
| `purchasing_power` | A | Purchasing power of exports, 2015 = 100 |
| `export_concentration` | A | Export product concentration, 0 to 1 |
| `export_diversification` | A | Distance of exports from the world pattern, 0 to 1 |
| `products_exported` | A | Products exported, number |
| `tariff` | A | Applied tariff, manufactures and metals, % |
| `tariff_mfn` | A | MFN tariff, manufactures and metals, % |
| `services_exports` | A Q | Services exports, US$ million |
| `services_imports` | A Q | Services imports, US$ million |
| `travel_exports` | A | Travel (tourism) exports, US$ million |
| `transport_imports` | A | Transport services imports, US$ million |
| `digital_exports` | A | Digitally deliverable services exports, US$ million |
| `openness` | A | Exports plus imports, goods and services, % of GDP |
| `current_account` | A | Current account balance, % of GDP |
| `current_account_usd` | A | Current account balance, US$ million |
| `remittances` | A | Personal remittances received, US$ million |
| `remittances_gdp` | A | Personal remittances received, % of GDP |
| `fdi_inflow` | A | Foreign direct investment, inflow, US$ million |
| `fdi_inflow_gdp` | A | Foreign direct investment, inflow, % of GDP |
| `fdi_inflow_gfcf` | A | Foreign direct investment, inflow, % of fixed investment |
| `fdi_outflow` | A | Foreign direct investment, outflow, US$ million |
| `fdi_stock` | A | Foreign direct investment, inward stock, US$ million |
| `fdi_stock_gdp` | A | Foreign direct investment, inward stock, % of GDP |
| `fdi_outstock` | A | Foreign direct investment, outward stock, US$ million |
| `gdp` | A | GDP at current prices, US$ million |
| `gdp_per_capita` | A | GDP per person at current prices, US$ |
| `real_gdp` | A | GDP at 2020 prices, US$ million |
| `real_gdp_per_capita` | A | GDP per person at 2020 prices, US$ |
| `growth` | A | Real GDP growth, % |
| `growth_per_capita` | A | Real GDP growth per person, % |
| `consumption` | A | Household consumption, % of GDP |
| `government` | A | Government consumption, % of GDP |
| `investment` | A | Fixed investment, % of GDP |
| `agriculture` | A | Agriculture, share of output, % |
| `industry` | A | Industry, share of output, % |
| `manufacturing` | A | Manufacturing, share of output, % |
| `services` | A | Services, share of output, % |
| `inflation` | A | Consumer price inflation, % |
| `cpi` | A | Consumer price index, 2020 = 100 |
| `exchange_rate` | A | Exchange rate, year average, currency per US$ |
| `population` | A | Population, thousand |
| `population_growth` | A | Population growth, % |
| `urban` | A | Urban population, % of population |
| `dependency` | A | Dependants per 100 people aged 15 to 64, ratio |
| `pci` | A | Productive Capacities Index, 0 to 100 |
| `pci_structure` | A | Productive capacities: structural change, 0 to 100 |
| `pci_energy` | A | Productive capacities: energy, 0 to 100 |
| `pci_human` | A | Productive capacities: human capital, 0 to 100 |
| `pci_institutions` | A | Productive capacities: institutions, 0 to 100 |
| `pci_natural` | A | Productive capacities: natural capital, 0 to 100 |
| `pci_ict` | A | Productive capacities: ICT, 0 to 100 |
| `pci_transport` | A | Productive capacities: transport, 0 to 100 |
| `pci_private` | A | Productive capacities: private sector, 0 to 100 |
| `technology` | A | Frontier technology readiness, 0 to 1 |
| `container_traffic` | A | Containers through the ports, thousand TEU |
| `ship_connectivity` | Q M | Liner shipping connectivity, Q1 2023 = 100 |

The two tariffs cover manufactures, ores and metals, weighted by imports; UNCTAD's table has no food or fuels.

## Trade by partner and product

```java
UNCTAD.partners("Zambia", "exports");                                    // main partners, latest year
UNCTAD.products("Zambia", "imports", 2024, 10);                          // the ten main products in 2024
Table m = UNCTAD.trade("Zambia", "China, South Africa", "imports", "2000", "");         // year by year
Table c = UNCTAD.trade("Zambia", "World", "exports", "682", "1995", "");                // copper only
UNCTAD.codes("TradeMatrix", "Product", "maize");                         // product codes (SITC revision 3)
```

These come from UNCTAD's trade matrix, which fills gaps with estimates; the reports say how many values are estimated.

## Commodity prices

```java
Table p = UNCTAD.commodity("metals fuels food", "M", "2000", "");        // price indices, 2015 = 100
UNCTAD.commodities();                                                    // all names and codes
```

UNCTAD has no separate copper price; `metals` is its index of non-precious metals and ores. It stopped its single prices
(tea, maize, crude oil ...) in June 2025; the indices go on.

## Any other dataset

```java
UNCTAD.search("tariff");                            // find it; search("") lists them all
UNCTAD.info("Tariff");                              // its dimensions and measures
UNCTAD.codes("Tariff", "ProductCategory");          // the codes of one dimension
Table x = UNCTAD.query("Tariff", "Market=ZMB Origin=0000 DutyType=1302 MEASURE=4031", "2015", "");
```

A dimension left out of the filter means all its codes; `MEASURE` left out means the dataset's usual measure. The address of
a dataset's page in the Data Centre works as its name. UNCTAD accepts about 5 million cells at a time; larger
selections are split by year, and very large ones are refused with advice.

## Downloads and licence

Answers are kept for a day, and lists of datasets and codes for a week, in `.njava/unctad` in your home folder, so
repeating a call costs nothing. `UNCTAD.refresh()` empties it, `UNCTAD.quiet(true)` stops the reports,
`UNCTAD.verbose(true)` prints the addresses.

The package uses the service behind the Data Centre's own pages, which UNCTAD may change without notice.
UNCTAD publishes its data under the Creative Commons Attribution 3.0 IGO licence: when you publish results, cite
UNCTADstat. This package is not endorsed by UNCTAD.

## Examples

- `unctad_basics`: indicators, tables, charts, Zambia's partners and products, commodity prices, any dataset
- `unctad_metals`: how metal prices move the exports of Zambia, South Africa, Malawi and Tanzania

Run one with `example("unctad", "unctad_basics")`.

## For the author: changing the package

1. Edit the sources in `src/njava/unctad/`.
2. Build `jar/unctad.jar`: `build.bat` (Windows), or in NJava: `njava.Pkg.build("C:/.../njava-unctad")`.
3. Test without internet: `/open tests/run_tests.jsh` in the console, started from this folder.
4. Raise `Version` in `DESCRIPTION`, commit and push.
