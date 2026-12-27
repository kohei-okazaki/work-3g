package jp.co.ha.batch.nutrition;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import jp.co.ha.batch.nutrition.FoodTableLayout.Nutrient;
import jp.co.ha.batch.nutrition.FoodTableParser.Problem;
import jp.co.ha.batch.nutrition.FoodTableSheet.Cell;
import jp.co.ha.business.food.dto.FoodImportCheck;
import jp.co.ha.db.entity.FoodMt;
import jp.co.ha.db.entity.FoodNutritionMt;

/**
 * 本表の食品1行を、原文と計算用の値を区別して変換する。
 *
 * @version 1.0.0
 */
public final class FoodTableRow {

    /** 食品名の末尾で独立した語として認識する調理状態 */
    private static final Set<String> COOKING = Set.of("生", "ゆで", "焼き", "蒸し", "水煮",
            "油いため", "フライ", "素揚げ", "天ぷら", "電子レンジ調理");
    /** 本版でヨウ素に標準値を定めない食品 */
    private static final Set<String> NO_IODINE = Set.of("06371", "13051", "17137");
    /** 還元水あめで測定法の付記がある列 */
    private static final Set<String> NOTED = Set.of("N", "P", "S");
    /** 数値セルに限り指数表記を許可する */
    private static final Pattern NUMBER = Pattern.compile("[0-9]+(?:\\.[0-9]+)?(?:[Ee][+-]?[0-9]{1,3})?");
    /** 文字列には指数や符号を許さない */
    private static final Pattern DECIMAL = Pattern.compile("[0-9]+(?:\\.[0-9]+)?");
    /** Excel の数値格納時の誤差の許容値 */
    private static final BigDecimal TOLERANCE = new BigDecimal("0.000000001");
    /** 原表の行番号 */
    private final int row;
    /** まだ処理していない列。最後に範囲外の値を検出する */
    private final Map<String, Cell> cells;
    /** 同じ食品行で検出した問題 */
    private final List<Problem> errors = new ArrayList<>();

    /**
     * 入力の1行を保持する。
     *
     * @param row
     *     原表の行番号
     * @param cells
     *     値のあるセル
     */
    FoodTableRow(int row, Map<String, Cell> cells) {
        this.row = row;
        this.cells = new HashMap<>(cells);
    }

    /**
     * 位置と理由を返す。
     *
     * @return 行の全エラー
     */
    List<Problem> errors() {
        return List.copyOf(errors);
    }

    /**
     * 食品番号は数値から補完せず、版内の重複を判定する。
     *
     * @param versionId
     *     版 ID
     * @param expected
     *     承認済みの群と状態
     * @param foodNumbers
     *     今回の原本で処理した番号
     * @param values
     *     食品別成分の格納先
     * @return 食品の変換結果。異常があれば呼び出し元で全体を破棄する
     */
    FoodMt convert(long versionId, FoodImportCheck expected, Set<String> foodNumbers, List<FoodNutritionMt> values) {
        String group = text("A", "食品群");
        String number = text("B", "食品番号");
        String index = text("C", "索引番号");
        String name = text("D", "食品名");
        String remarks = text("BJ", "備考");
        if (!expected.categoryCounts().containsKey(group)) {
            error("A", "食品群", "未定義の食品群です");
        }
        if (!number.matches("[0-9]{5}") || !number.substring(0, 2).equals(group)) {
            error("B", "食品番号", "食品群に対応する数字5桁が必要です");
        } else if (!foodNumbers.add(number)) {
            error("B", "食品番号", "版内で重複しています");
        }
        if (index.length() > 16 || !index.matches("[0-9]{4}(-[0-9]+)?")) {
            error("C", "索引番号", "4桁と任意の枝番で16文字以内にしてください");
        }
        String search = Normalizer.normalize(name, Normalizer.Form.NFKC).strip().replaceAll("(?U)\\s+", " ");
        if (search.isBlank() || name.codePointCount(0, name.length()) > 256
                || search.codePointCount(0, search.length()) > 512) {
            error("D", "食品名", "食品名が空か原文または検索用名称の長さを超えています");
        }
        if (remarks.getBytes(StandardCharsets.UTF_8).length > 65535) {
            error("BJ", "備考", "保存可能な長さを超えています");
        }
        String trimmed = name.strip();
        String state = trimmed.substring(Math.max(trimmed.lastIndexOf(' '), trimmed.lastIndexOf('　')) + 1);
        int rate = refuseRate();
        String used = energyColumn(number);
        for (Nutrient nutrient : FoodTableLayout.NUTRIENTS) {
            var value = convertValue(versionId, number, nutrient, nutrient.column().equals(used));
            if (value == null) {
                continue;
            }
            if ("MISSING".equals(value.valueStatus()) && !expected.statusCounts().containsKey("MISSING")) {
                error(nutrient.column(), nutrient.code(), "この版では成分の空欄を許可していません");
            }
            values.add(value);
        }
        cells.keySet().forEach(column -> error(column, "データ範囲", "区切り列または範囲外に値があります"));
        return new FoodMt(versionId, number, group, index, name, search, COOKING.contains(state) ? state : null,
                BigDecimal.valueOf(100), rate, remarks.isEmpty() ? null : remarks);
    }

    /**
     * 数値型の識別子などを暗黙に文字列化しない。
     *
     * @param column
     *     列名
     * @param field
     *     検査項目
     * @return 文字列の原文
     */
    private String text(String column, String field) {
        Cell cell = cells.remove(column);
        if (cell == null) {
            return "";
        }
        if (cell.numeric()) {
            error(column, field, "文字列型が必要です");
        }
        return cell.raw();
    }

    /**
     * 廃棄率を可食部重量とは別の整数百分率として取得する。
     *
     * @return 廃棄率。異常時は登録対象外の値
     */
    private int refuseRate() {
        Cell cell = cells.remove("E");
        if (cell != null && cell.numeric() && cell.raw().matches("[0-9]{1,3}(\\.0+)?")) {
            int rate = new BigDecimal(cell.raw()).intValueExact();
            if (rate <= 100) {
                return rate;
            }
        }
        error("E", "廃棄率", "0から100までの整数の数値セルが必要です");
        return -1;
    }

    /**
     * 計算用の印を直前の成分だけに適用する。
     *
     * @param number
     *     食品番号
     * @return N、Q または印なしを表す空文字
     */
    private String energyColumn(String number) {
        String left = text("O", "エネルギー算出");
        String right = text("R", "エネルギー算出");
        if (!left.isEmpty() && !"*".equals(left)) {
            error("O", "エネルギー算出", "未知の印です");
        }
        if (!right.isEmpty() && !"*".equals(right)) {
            error("R", "エネルギー算出", "未知の印です");
        }
        if (!left.isEmpty() && !right.isEmpty()) {
            error("R", "エネルギー算出", "両方の列に印があります");
        }
        if ((left.isEmpty() && right.isEmpty()) != "03032".equals(number)) {
            error("O", "エネルギー算出", "食品番号と印の有無が一致しません");
        }
        return "*".equals(left) ? "N" : "*".equals(right) ? "Q" : "";
    }

    /**
     * 欠損、微量、推定、ゼロと注記の組合せを保持する。
     *
     * @param versionId
     *     版 ID
     * @param number
     *     食品番号
     * @param nutrient
     *     成分列
     * @param used
     *     エネルギー算出の印
     * @return 食品別成分。数値を変換できない場合は異常を記録して null
     */
    private FoodNutritionMt convertValue(long versionId, String number, Nutrient nutrient, boolean used) {
        Cell cell = cells.remove(nutrient.column());
        if (cell == null) {
            return new FoodNutritionMt(versionId, number, nutrient.code(), null, null, "MISSING", null, used);
        }
        String raw = cell.raw();
        boolean iodine = "ID".equals(nutrient.code()) && NO_IODINE.contains(number);
        boolean noted = "03032".equals(number) && NOTED.contains(nutrient.column());
        if (iodine != "*".equals(raw) || noted != raw.endsWith("†")) {
            error(nutrient.column(), nutrient.code(), "注記と食品・成分の組合せが不正です");
        }
        String status = switch (raw) {
            case "Tr" -> "TRACE";
            case "(Tr)" -> "ESTIMATED_TRACE";
            case "-" -> "UNMEASURED";
            case "*" -> "NO_STANDARD";
            default -> "";
        };
        BigDecimal amount = null;
        if (status.isEmpty()) {
            boolean estimated = raw.startsWith("(") && raw.endsWith(")");
            amount = amount(cell, nutrient, estimated);
            if (amount == null) {
                return null;
            }
            if (amount.signum() == 0) {
                status = estimated ? "ESTIMATED_ZERO" : "ZERO";
            } else {
                status = estimated ? "ESTIMATED" : "VALUE";
            }
        } else if (cell.numeric()) {
            error(nutrient.column(), nutrient.code(), "記号は文字列型が必要です");
        }
        return new FoodNutritionMt(versionId, number, nutrient.code(), amount, raw, status,
                noted ? "†" : null, used);
    }

    /**
     * 数値セルの格納誤差だけを取り除く。文字列には規定桁を厳密に適用する。
     *
     * @param cell
     *     原表記とセルの型
     * @param nutrient
     *     対象の成分と小数桁
     * @param estimated
     *     括弧付きの推定値の場合に真
     * @return DECIMAL(12,4) に収まる値。書式や精度が不正な場合は null
     */
    private BigDecimal amount(Cell cell, Nutrient nutrient, boolean estimated) {
        String raw = cell.raw();
        if (raw.length() > 64) {
            error(nutrient.column(), nutrient.code(), "原表記が64文字を超えています");
            return null;
        }
        String text = estimated ? raw.substring(1, raw.length() - 1)
                : raw.endsWith("†") ? raw.substring(0, raw.length() - 1) : raw;
        if (text.startsWith("-")) {
            error(nutrient.column(), nutrient.code(), "負値は使用できません");
            return null;
        }
        if (cell.numeric() ? !NUMBER.matcher(raw).matches() : !DECIMAL.matcher(text).matches()) {
            error(nutrient.column(), nutrient.code(), "未知の記号または不正な数値書式です");
            return null;
        }
        BigDecimal value = new BigDecimal(text);
        int scale = nutrient.scale();
        if (!cell.numeric() && value.scale() > scale) {
            error(nutrient.column(), nutrient.code(), "数値文字列が規定の小数桁を超えています");
            return null;
        }
        BigDecimal rounded = value.setScale(scale, RoundingMode.HALF_UP);
        if (rounded.precision() - scale > 8) {
            error(nutrient.column(), nutrient.code(), "整数部が8桁を超えています");
            return null;
        }
        if (value.subtract(rounded).abs().compareTo(TOLERANCE) > 0) {
            error(nutrient.column(), nutrient.code(), "規定の小数桁に対する格納誤差の許容値を超えています");
            return null;
        }
        return rounded;
    }

    /**
     * 複数の列に問題があるときも各位置を記録する。
     *
     * @param column
     *     列名
     * @param field
     *     検証項目
     * @param reason
     *     異常の理由
     */
    private void error(String column, String field, String reason) {
        errors.add(new Problem(FoodTableParser.SHEET, row, column, field, reason));
    }
}
