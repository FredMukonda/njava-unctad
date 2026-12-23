package njava.unctad;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** UNCTAD's codes for economies (UN M49 numbers) and groups, next to the ISO codes and names that people use. */
final class Economies {
    private Economies() {}

    /** Economies that have an ISO code: number, ISO code, UNCTAD's name. */
    private static final String COUNTRIES =
            "004:AFG:Afghanistan|008:ALB:Albania|010:ATA:Antarctica|012:DZA:Algeria|016:ASM:American Samoa|020:AND:Andorra|024:AGO:Angola|" +
            "028:ATG:Antigua and Barbuda|031:AZE:Azerbaijan|032:ARG:Argentina|036:AUS:Australia|040:AUT:Austria|044:BHS:Bahamas|048:BHR:Bahrain|" +
            "050:BGD:Bangladesh|051:ARM:Armenia|052:BRB:Barbados|056:BEL:Belgium|060:BMU:Bermuda|064:BTN:Bhutan|" +
            "068:BOL:Bolivia (Plurinational State of)|070:BIH:Bosnia and Herzegovina|072:BWA:Botswana|074:BVT:Bouvet Island|076:BRA:Brazil|" +
            "084:BLZ:Belize|086:IOT:British Indian Ocean Territory|090:SLB:Solomon Islands|092:VGB:British Virgin Islands|" +
            "096:BRN:Brunei Darussalam|100:BGR:Bulgaria|104:MMR:Myanmar|108:BDI:Burundi|112:BLR:Belarus|116:KHM:Cambodia|120:CMR:Cameroon|" +
            "124:CAN:Canada|132:CPV:Cabo Verde|136:CYM:Cayman Islands|140:CAF:Central African Republic|144:LKA:Sri Lanka|148:TCD:Chad|" +
            "152:CHL:Chile|156:CHN:China|158:TWN:China, Taiwan Province of|162:CXR:Christmas Island|166:CCK:Cocos (Keeling) Islands|" +
            "170:COL:Colombia|174:COM:Comoros|175:MYT:Mayotte|178:COG:Congo|180:COD:Dem. Rep. of the Congo|184:COK:Cook Islands|" +
            "188:CRI:Costa Rica|191:HRV:Croatia|192:CUB:Cuba|196:CYP:Cyprus|203:CZE:Czechia|204:BEN:Benin|208:DNK:Denmark|212:DMA:Dominica|" +
            "214:DOM:Dominican Republic|218:ECU:Ecuador|222:SLV:El Salvador|226:GNQ:Equatorial Guinea|231:ETH:Ethiopia|232:ERI:Eritrea|" +
            "233:EST:Estonia|234:FRO:Faroe Islands|238:FLK:Falkland Islands (Malvinas)|239:SGS:South Georgia and the South Sandwich Islands|" +
            "242:FJI:Fiji|246:FIN:Finland|250:FRA:France|254:GUF:French Guiana|258:PYF:French Polynesia|260:ATF:French Southern Territories|" +
            "262:DJI:Djibouti|266:GAB:Gabon|268:GEO:Georgia|270:GMB:Gambia|275:PSE:State of Palestine|276:DEU:Germany|288:GHA:Ghana|" +
            "292:GIB:Gibraltar|296:KIR:Kiribati|300:GRC:Greece|304:GRL:Greenland|308:GRD:Grenada|312:GLP:Guadeloupe|316:GUM:Guam|" +
            "320:GTM:Guatemala|324:GIN:Guinea|328:GUY:Guyana|332:HTI:Haiti|334:HMD:Heard Island and McDonald Islands|336:VAT:Holy See|" +
            "340:HND:Honduras|344:HKG:China, Hong Kong SAR|348:HUN:Hungary|352:ISL:Iceland|356:IND:India|360:IDN:Indonesia|" +
            "364:IRN:Iran (Islamic Republic of)|368:IRQ:Iraq|372:IRL:Ireland|376:ISR:Israel|380:ITA:Italy|384:CIV:Cote d'Ivoire|388:JAM:Jamaica|" +
            "392:JPN:Japan|398:KAZ:Kazakhstan|400:JOR:Jordan|404:KEN:Kenya|408:PRK:Dem. People's Rep. of Korea|410:KOR:Republic of Korea|" +
            "414:KWT:Kuwait|417:KGZ:Kyrgyzstan|418:LAO:Lao People's Dem. Rep.|422:LBN:Lebanon|426:LSO:Lesotho|428:LVA:Latvia|430:LBR:Liberia|" +
            "434:LBY:Libya|440:LTU:Lithuania|442:LUX:Luxembourg|446:MAC:China, Macao SAR|450:MDG:Madagascar|454:MWI:Malawi|458:MYS:Malaysia|" +
            "462:MDV:Maldives|466:MLI:Mali|470:MLT:Malta|474:MTQ:Martinique|478:MRT:Mauritania|480:MUS:Mauritius|484:MEX:Mexico|" +
            "496:MNG:Mongolia|498:MDA:Republic of Moldova|499:MNE:Montenegro|500:MSR:Montserrat|504:MAR:Morocco|508:MOZ:Mozambique|512:OMN:Oman|" +
            "516:NAM:Namibia|520:NRU:Nauru|524:NPL:Nepal|528:NLD:Netherlands (Kingdom of the)|531:CUW:Curacao|533:ABW:Aruba|" +
            "534:SXM:Sint Maarten (Dutch part)|535:BES:Bonaire, Sint Eustatius and Saba|540:NCL:New Caledonia|548:VUT:Vanuatu|" +
            "554:NZL:New Zealand|558:NIC:Nicaragua|562:NER:Niger|566:NGA:Nigeria|570:NIU:Niue|574:NFK:Norfolk Island|578:NOR:Norway|" +
            "580:MNP:Northern Mariana Islands|581:UMI:United States Minor Outlying Islands|583:FSM:Micronesia (Federated States of)|" +
            "584:MHL:Marshall Islands|585:PLW:Palau|586:PAK:Pakistan|591:PAN:Panama|598:PNG:Papua New Guinea|600:PRY:Paraguay|604:PER:Peru|" +
            "608:PHL:Philippines|612:PCN:Pitcairn|616:POL:Poland|620:PRT:Portugal|624:GNB:Guinea-Bissau|626:TLS:Timor-Leste|634:QAT:Qatar|" +
            "638:REU:Reunion|642:ROU:Romania|643:RUS:Russian Federation|646:RWA:Rwanda|652:BLM:Saint Barthelemy|654:SHN:Saint Helena|" +
            "659:KNA:Saint Kitts and Nevis|660:AIA:Anguilla|662:LCA:Saint Lucia|666:SPM:Saint Pierre and Miquelon|" +
            "670:VCT:Saint Vincent and the Grenadines|674:SMR:San Marino|678:STP:Sao Tome and Principe|682:SAU:Saudi Arabia|686:SEN:Senegal|" +
            "688:SRB:Serbia|690:SYC:Seychelles|694:SLE:Sierra Leone|702:SGP:Singapore|703:SVK:Slovakia|704:VNM:Viet Nam|705:SVN:Slovenia|" +
            "706:SOM:Somalia|710:ZAF:South Africa|716:ZWE:Zimbabwe|724:ESP:Spain|728:SSD:South Sudan|729:SDN:Sudan|732:ESH:Western Sahara|" +
            "740:SUR:Suriname|748:SWZ:Eswatini|752:SWE:Sweden|756:CHE:Switzerland|760:SYR:Syrian Arab Republic|762:TJK:Tajikistan|" +
            "764:THA:Thailand|768:TGO:Togo|772:TKL:Tokelau|776:TON:Tonga|780:TTO:Trinidad and Tobago|784:ARE:United Arab Emirates|" +
            "788:TUN:Tunisia|792:TUR:Turkiye|795:TKM:Turkmenistan|796:TCA:Turks and Caicos Islands|798:TUV:Tuvalu|800:UGA:Uganda|" +
            "804:UKR:Ukraine|807:MKD:North Macedonia|818:EGY:Egypt|826:GBR:United Kingdom|834:TZA:United Republic of Tanzania|" +
            "840:USA:United States of America|854:BFA:Burkina Faso|858:URY:Uruguay|860:UZB:Uzbekistan|862:VEN:Venezuela (Bolivarian Rep. of)|" +
            "876:WLF:Wallis and Futuna Islands|882:WSM:Samoa|887:YEM:Yemen|894:ZMB:Zambia|";

    /** Groups and former countries: number, UNCTAD's name. */
    private static final String GROUPS =
            "0000:World|0001:Individual economies|080:British Antarctic Territory|1400:Developing economies|1410:Developing economies: Africa|" +
            "1411:Developing economies: Northern Africa|1412:Developing economies: Sub-Saharan Africa|1420:Developing economies: Americas|" +
            "1430:Developing economies: Asia|1431:Developing economies: Central Asia|1432:Developing economies: Southern Asia|" +
            "1433:Developing economies: Eastern Asia|1434:Developing economies: Western Asia|1435:Developing economies: South-eastern Asia|" +
            "1450:Developing economies: Oceania|1460:Developing economies: Asia and Oceania|1500:Developed economies|" +
            "1520:Developed economies: Americas|1530:Developed economies: Asia|1540:Developed economies: Europe|" +
            "1550:Developed economies: Oceania|1560:Developed economies: Asia and Oceania|1600:Developing economies excluding China|" +
            "1601:Developing economies excluding LDCs|1610:LDCs (Least developed countries)|1612:LDCs: Asia|1614:LDCs: Africa|" +
            "1615:LDCs: Islands and Haiti|1620:LLDCs (Landlocked developing countries)|1640:SIDS (Small island developing States) (UN-OHRLLS)|" +
            "1641:SIDS: Atlantic and Indian Ocean|1642:SIDS: Caribbean|1643:SIDS: Pacific|200:Czechoslovakia|230:Ethiopia (...1991)|2711:BRICS|" +
            "278:Democratic Republic of Germany|280:Federal Republic of Germany|3412:European Union (2020 \u2026)|" +
            "3905:OECD (Organisation for Economic Cooperation and Development)|3910:GSTP (Global System of Trade Preferences) participants|" +
            "3911:GSTP Sao Paulo Round signatories|3912:GSTP Sao Paulo Round ratifying participants|3913:MERCOSUR (Southern Common Market)|" +
            "3916:G20 (Group of Twenty)|3919:G-77 (Group of 77)|5100:Africa|5110:Northern Africa|5120:Sub-Saharan Africa|5121:Eastern Africa|" +
            "5122:Middle Africa|5123:Southern Africa|5124:Western Africa|5200:Americas|5210:Northern America|" +
            "5220:Latin America and the Caribbean|5221:Caribbean|5222:Central America|5223:South America|530:Netherlands Antilles|5300:Asia|" +
            "5310:Central Asia|5320:Southern Asia|5330:Eastern Asia|5340:Western Asia|5350:South-eastern Asia|536:Neutral zone|5400:Europe|" +
            "5410:Eastern Europe|5420:Northern Europe|5430:Southern Europe|5440:Western Europe|5500:Oceania|" +
            "5510:Oceania excluding Australia and New Zealand|5520:Australia and New Zealand|5600:Asia and Oceania|" +
            "5702:Northern America and Europe|5703:Central and Southern Asia|5704:Eastern and South-Eastern Asia|" +
            "5705:Western Asia and Northern Africa|5706:Europe, Northern America, Australia and New Zealand|590:Panama, excluding Canal Zone|" +
            "5900:Other territories|720:Yemen, Democratic|736:Sudan (...2011)|810:Union of Soviet Socialist Republics|837:Bunkers, ship stores|" +
            "838:Free zones|839:Confidential information and differences|886:Yemen, Arab Republic|890:Yugoslavia, Soc. Fed. Rep. of|" +
            "891:Serbia and Montenegro|960:Indonesia (...2002)|";

    static final Map<String, String> ISO = new HashMap<>(), CODE = new HashMap<>(), NAME = new LinkedHashMap<>();
    private static final Map<String, String> BY_NAME = new HashMap<>();
    static {
        for (String s : COUNTRIES.split("\\|")) {
            String[] p = s.split(":", 3);
            ISO.put(p[0], p[1]); CODE.put(p[1], p[0]); NAME.put(p[0], p[2]);
        }
        for (String s : GROUPS.split("\\|")) { String[] p = s.split(":", 2); NAME.put(p[0], p[1]); }
        NAME.forEach((c, n) -> { name(n, c); if (n.contains(" (")) name(n.substring(0, n.indexOf(" (")), c); });
        for (String c : Locale.getISOCountries()) {
            Locale l = new Locale("", c);
            String m = CODE.get(l.getISO3Country());
            if (m != null) { BY_NAME.put(l.getDisplayCountry(Locale.ENGLISH).toLowerCase(Locale.ROOT), m); CODE.putIfAbsent(c, m); }
        }
        String[] other = {"UK", "GBR", "Great Britain", "GBR", "Korea", "KOR", "South Korea", "KOR", "Turkey", "TUR", "Czech Republic", "CZE",
                "DRC", "COD", "DR Congo", "COD", "Democratic Republic of the Congo", "COD", "Congo-Brazzaville", "COG", "Ivory Coast", "CIV",
                "Cape Verde", "CPV", "Swaziland", "SWZ", "Macedonia", "MKD", "Burma", "MMR", "Hong Kong", "HKG", "Taiwan", "TWN", "USA", "USA"};
        for (int i = 0; i < other.length; i += 2) if (CODE.containsKey(other[i + 1])) BY_NAME.put(other[i].toLowerCase(Locale.ROOT), CODE.get(other[i + 1]));
        name("EU", "3412"); name("European Union", "3412"); name("LDC", "1610"); name("LLDC", "1620"); name("Developing", "1400"); name("Developed", "1500");
    }
    private static void name(String n, String code) { BY_NAME.putIfAbsent(n.toLowerCase(Locale.ROOT), code); }

    /** Regional communities, which UNCTAD does not list as groups: written out as their members. */
    static final Map<String, String> MEMBERS = Map.of(
            "SADC", "AGO BWA COM COD SWZ LSO MDG MWI MUS MOZ NAM SYC ZAF TZA ZMB ZWE",
            "COMESA", "BDI COM COD DJI EGY ERI SWZ ETH KEN LBY MDG MWI MUS RWA SYC SOM SDN TUN UGA ZMB ZWE",
            "EAC", "BDI COD KEN RWA SOM SSD TZA UGA",
            "SACU", "BWA SWZ LSO NAM ZAF");

    /** UNCTAD's code for an ISO code, a name or a code; null when unknown. */
    static String find(String s) {
        String t = s.strip();
        if (NAME.containsKey(t)) return t;
        String c = BY_NAME.get(t.toLowerCase(Locale.ROOT));
        return c != null ? c : t.length() <= 3 ? CODE.get(t.toUpperCase(Locale.ROOT)) : null;
    }

    /** The ISO code of an UNCTAD code, or the code itself for groups and former countries. */
    static String iso(String code) { return ISO.getOrDefault(code, code); }

    /** true for "World", regions and other groups, false for single economies. */
    static boolean isGroup(String code) { return code.length() == 4; }
}
