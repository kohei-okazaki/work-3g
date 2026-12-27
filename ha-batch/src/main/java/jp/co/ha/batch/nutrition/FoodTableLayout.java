package jp.co.ha.batch.nutrition;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import jp.co.ha.business.food.dto.FoodImportCheck;

/**
 * 文部科学省「日本食品標準成分表（八訂）増補2023年」本表の承認済み定義。<br>
 * 2026年3月27日訂正分の調査結果を入力と独立に保持する。
 *
 * @version 1.0.0
 */
public final class FoodTableLayout {

    /** 第2章の原本の SHA-256 */
    static final String SHA256 = "0d5a77077dd6cd91cbc2e6e317b8b218a38728c409eed452f1c10635a0d3099c";
    /** 配布表の更新日。配置日とは独立して照合する */
    static final LocalDate UPDATED_ON = LocalDate.of(2026, 3, 27);
    /** シート名と食品番号を対応させる群の定義 */
    static final List<Group> GROUPS = List.of(
            new Group("01", "穀類", 208), new Group("02", "いも及びでん粉類", 70),
            new Group("03", "砂糖及び甘味類", 31), new Group("04", "豆類", 113),
            new Group("05", "種実類", 46), new Group("06", "野菜類", 413),
            new Group("07", "果実類", 185), new Group("08", "きのこ類", 56),
            new Group("09", "藻類", 58), new Group("10", "魚介類", 471),
            new Group("11", "肉類", 317), new Group("12", "卵類", 23),
            new Group("13", "乳類", 59), new Group("14", "油脂類", 34),
            new Group("15", "菓子類", 187), new Group("16", "し好飲料類", 64),
            new Group("17", "調味料及び香辛料類", 148), new Group("18", "調理済み流通食品類", 55));

    /** 見出しの左上セルまたは結合範囲と、装飾用空白を除いた原文。空の結合も検査する */
    static final Map<String, String> HEADINGS = Map.ofEntries(
            Map.entry("BJ1", "更新日：2026年3月27日"),
            Map.entry("A2:A11", "食品群"), Map.entry("B2:B11", "食品番号"),
            Map.entry("C2:C11", "索引番号"), Map.entry("D2:AF2", "可食部100g当たり"),
            Map.entry("AH2:BI2", "可食部100g当たり"), Map.entry("BJ2:BJ11", "備考"),
            Map.entry("D3:D10", "食品名"), Map.entry("E3:E10", "廃棄率"),
            Map.entry("F3:G10", "エネルギー"), Map.entry("H3:H10", "水分"),
            Map.entry("I3:J3", "たんぱく質"), Map.entry("K3:M3", "脂質"),
            Map.entry("N3:U3", "炭水化物"), Map.entry("V3:V10", "有機酸"),
            Map.entry("W3:W10", "灰分"), Map.entry("X3:AF3", "無機質"),
            Map.entry("AH3:AK3", "無機質"), Map.entry("AL3:BG3", "ビタミン"),
            Map.entry("BH3:BH10", "アルコール"), Map.entry("BI3:BI10", "食塩相当量"),
            Map.entry("I4:I10", "アミノ酸組成によるたんぱく質"), Map.entry("J4:J10", "たんぱく質"),
            Map.entry("K4:K10", "脂肪酸のトリアシルグリセロール当量"), Map.entry("L4:L10", "コレステロール"),
            Map.entry("M4:M10", "脂質"), Map.entry("N4:R4", "利用可能炭水化物"),
            Map.entry("S4:S10", "食物繊維総量"), Map.entry("T4:T10", "糖アルコール"),
            Map.entry("U4:U10", "炭水化物"), Map.entry("X4:X10", "ナトリウム"),
            Map.entry("Y4:Y10", "カリウム"), Map.entry("Z4:Z10", "カルシウム"),
            Map.entry("AA4:AA10", "マグネシウム"), Map.entry("AB4:AB10", "リン"),
            Map.entry("AC4:AC10", "鉄"), Map.entry("AD4:AD10", "亜鉛"),
            Map.entry("AE4:AE10", "銅"), Map.entry("AF4:AF10", "マンガン"),
            Map.entry("AH4:AH10", "ヨウ素"), Map.entry("AI4:AI10", "セレン"),
            Map.entry("AJ4:AJ10", "クロム"), Map.entry("AK4:AK10", "モリブデン"),
            Map.entry("AL4:AQ4", "ビタミンA"), Map.entry("AR4:AR10", "ビタミンD"),
            Map.entry("AS4:AV4", "ビタミンE"), Map.entry("AW4:AW10", "ビタミンK"),
            Map.entry("AX4:AX10", "ビタミンＢ１"), Map.entry("AY4:AY10", "ビタミンB２"),
            Map.entry("AZ4:AZ10", "ナイアシン"), Map.entry("BA4:BA10", "ナイアシン当量"),
            Map.entry("BB4:BB10", "ビタミンＢ６"), Map.entry("BC4:BC10", "ビタミンＢ１２"),
            Map.entry("BD4:BD10", "葉酸"), Map.entry("BE4:BE10", "パントテン酸"),
            Map.entry("BF4:BF10", "ビオチン"), Map.entry("BG4:BG10", "ビタミンC"),
            Map.entry("N5:O10", "利用可能炭水化物（単糖当量）"), Map.entry("P5:P10", "利用可能炭水化物（質量計）"),
            Map.entry("Q5:R10", "差引き法による利用可能炭水化物"), Map.entry("AL5:AP5", ""),
            Map.entry("AQ5:AQ10", "レチノール活性当量"), Map.entry("AS5:AS10", "α|トコフェロール"),
            Map.entry("AT5:AT10", "β|トコフェロール"), Map.entry("AU5:AU10", "γ|トコフェロール"),
            Map.entry("AV5:AV10", "δ|トコフェロール"), Map.entry("AL6:AL10", "レチノール"),
            Map.entry("AM6:AO6", ""), Map.entry("AP6:AP10", "β|カロテン当量"),
            Map.entry("AM7:AM10", "α|カロテン"), Map.entry("AN7:AN10", "β|カロテン"),
            Map.entry("AO7:AO10", "β|クリプトキサンチン"),
            Map.entry("D11", "単位"), Map.entry("E11", "%"), Map.entry("F11", "kJ"),
            Map.entry("G11", "kcal"), Map.entry("H11:K11", "(……………g………………)"),
            Map.entry("L11", "mg"), Map.entry("M11:W11", "(………………………………g……………………………)"),
            Map.entry("X11:AF11", "(……………………………mg……………………………)"),
            Map.entry("AH11:AR11", "(……………………………………μg………………………………………)"),
            Map.entry("AS11:AV11", "(…………mg…………)"), Map.entry("AW11", "μg"),
            Map.entry("AX11:BB11", "(……………mg……………)"), Map.entry("BC11:BD11", "(……μg……)"),
            Map.entry("BE11", "mg"), Map.entry("BF11", "μg"), Map.entry("BG11", "mg"),
            Map.entry("BH11:BI11", "(……g……)"),
            Map.entry("D12", "成分識別子"), Map.entry("E12", "REFUSE"));

    /** 原表の左から順に、保存する53成分の列、識別子、名称、単位、表示小数桁 */
    static final List<Nutrient> NUTRIENTS = List.of(
            new Nutrient("F", "ENERC", "エネルギー", "kJ", 0),
            new Nutrient("G", "ENERC_KCAL", "エネルギー（摂取カロリー）", "kcal", 0),
            new Nutrient("H", "WATER", "水分", "g", 1),
            new Nutrient("I", "PROTCAA", "アミノ酸組成によるたんぱく質", "g", 1),
            new Nutrient("J", "PROT-", "たんぱく質", "g", 1),
            new Nutrient("K", "FATNLEA", "脂肪酸のトリアシルグリセロール当量", "g", 1),
            new Nutrient("L", "CHOLE", "コレステロール", "mg", 0),
            new Nutrient("M", "FAT-", "脂質", "g", 1),
            new Nutrient("N", "CHOAVLM", "利用可能炭水化物（単糖当量）", "g", 1),
            new Nutrient("P", "CHOAVL", "利用可能炭水化物（質量計）", "g", 1),
            new Nutrient("Q", "CHOAVLDF-", "差引き法による利用可能炭水化物", "g", 1),
            new Nutrient("S", "FIB-", "食物繊維総量", "g", 1),
            new Nutrient("T", "POLYL", "糖アルコール", "g", 1),
            new Nutrient("U", "CHOCDF-", "炭水化物", "g", 1),
            new Nutrient("V", "OA", "有機酸", "g", 1),
            new Nutrient("W", "ASH", "灰分", "g", 1),
            new Nutrient("X", "NA", "ナトリウム", "mg", 0),
            new Nutrient("Y", "K", "カリウム", "mg", 0),
            new Nutrient("Z", "CA", "カルシウム", "mg", 0),
            new Nutrient("AA", "MG", "マグネシウム", "mg", 0),
            new Nutrient("AB", "P", "リン", "mg", 0),
            new Nutrient("AC", "FE", "鉄", "mg", 2),
            new Nutrient("AD", "ZN", "亜鉛", "mg", 1),
            new Nutrient("AE", "CU", "銅", "mg", 2),
            new Nutrient("AF", "MN", "マンガン", "mg", 2),
            new Nutrient("AH", "ID", "ヨウ素", "μg", 0),
            new Nutrient("AI", "SE", "セレン", "μg", 0),
            new Nutrient("AJ", "CR", "クロム", "μg", 0),
            new Nutrient("AK", "MO", "モリブデン", "μg", 0),
            new Nutrient("AL", "RETOL", "レチノール", "μg", 0),
            new Nutrient("AM", "CARTA", "αカロテン", "μg", 0),
            new Nutrient("AN", "CARTB", "βカロテン", "μg", 0),
            new Nutrient("AO", "CRYPXB", "βクリプトキサンチン", "μg", 0),
            new Nutrient("AP", "CARTBEQ", "βカロテン当量", "μg", 0),
            new Nutrient("AQ", "VITA_RAE", "レチノール活性当量", "μg", 0),
            new Nutrient("AR", "VITD", "ビタミンD", "μg", 1),
            new Nutrient("AS", "TOCPHA", "αトコフェロール", "mg", 1),
            new Nutrient("AT", "TOCPHB", "βトコフェロール", "mg", 1),
            new Nutrient("AU", "TOCPHG", "γトコフェロール", "mg", 1),
            new Nutrient("AV", "TOCPHD", "δトコフェロール", "mg", 1),
            new Nutrient("AW", "VITK", "ビタミンK", "μg", 0),
            new Nutrient("AX", "THIA", "ビタミンB1", "mg", 2),
            new Nutrient("AY", "RIBF", "ビタミンB2", "mg", 2),
            new Nutrient("AZ", "NIA", "ナイアシン", "mg", 1),
            new Nutrient("BA", "NE", "ナイアシン当量", "mg", 1),
            new Nutrient("BB", "VITB6A", "ビタミンB6", "mg", 2),
            new Nutrient("BC", "VITB12", "ビタミンB12", "μg", 1),
            new Nutrient("BD", "FOL", "葉酸", "μg", 0),
            new Nutrient("BE", "PANTAC", "パントテン酸", "mg", 2),
            new Nutrient("BF", "BIOT", "ビオチン", "μg", 1),
            new Nutrient("BG", "VITC", "ビタミンC", "mg", 0),
            new Nutrient("BH", "ALC", "アルコール", "g", 1),
            new Nutrient("BI", "NACL_EQ", "食塩相当量", "g", 1));

    /** 付記付きの3件は通常の正値と合わせて照合する */
    static final FoodImportCheck EXPECTED = new FoodImportCheck(
            GROUPS.stream().collect(Collectors.toMap(Group::code, Group::count)),
            NUTRIENTS.stream().collect(Collectors.toMap(Nutrient::code, Nutrient::unit)),
            Map.of("VALUE", 75909L, "ZERO", 14522L, "ESTIMATED", 13075L,
                    "ESTIMATED_ZERO", 8340L, "TRACE", 3081L, "ESTIMATED_TRACE", 934L,
                    "UNMEASURED", 18650L, "NO_STANDARD", 3L));

    /**
     * 定義を共有するためインスタンス化しない。
     */
    private FoodTableLayout() {
    }

    /**
     * 群別シートの照合と分類の変換に使用する。
     *
     * @param code
     *     食品群コード
     * @param name
     *     群名
     * @param count
     *     食品数
     * @version 1.0.0
     */
    record Group(String code, String name, long count) {
    }

    /**
     * 成分列と表示項目を結びつける。
     *
     * @param column
     *     Excel 列名
     * @param code
     *     成分識別子
     * @param name
     *     成分名
     * @param unit
     *     単位
     * @param scale
     *     表示小数桁
     * @version 1.0.0
     */
    record Nutrient(String column, String code, String name, String unit, int scale) {
    }
}
