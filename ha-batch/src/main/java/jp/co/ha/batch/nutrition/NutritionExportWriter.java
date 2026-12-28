package jp.co.ha.batch.nutrition;

import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Function;
import java.util.zip.GZIPOutputStream;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

import jp.co.ha.business.food.dto.FoodChunk;

/**
 * 食品マスタ4表を圧縮 CSV に変換し、S3 に保存した内容を照合する。
 *
 * @version 1.0.0
 */
public final class NutritionExportWriter {

    /** 日次連携と同じ区切りと引用規則を使い、実行 OS によらず LF に固定する */
    private static final CSVFormat FORMAT = CSVFormat.RFC4180.builder().setRecordSeparator('\n').get();
    /** 出力と再送の照合先 */
    private final NutritionExportFiles files;
    /** 処理対象日を表すキーの接頭辞 */
    private final String prefix;
    /** 今回 CSV を新規作成または更新したか */
    private boolean csvChanged;

    /**
     * 処理対象日ごとの出力先を指定する。
     *
     * @param files
     *     保存先
     * @param prefix
     *     処理対象日を含むキーの接頭辞
     */
    NutritionExportWriter(NutritionExportFiles files, String prefix) {
        this.files = files;
        this.prefix = prefix;
    }

    /**
     * 同じ版の全件を固定した列順で出力する。
     *
     * @param rows
     *     公開済みの食品マスタ4表
     * @return 1ファイル以上を作成または上書きした場合は true
     * @throws IOException
     *     転送失敗または照合不一致の場合
     */
    boolean publish(FoodChunk rows) throws IOException {
        csv("food_category", "version_id,category_code,category_name", rows.categories(),
                c -> new Object[] { c.versionId(), c.categoryCode(), c.categoryName() });
        csv("food", "version_id,food_no,index_no,category_code,food_name,cooking_state,base_weight_g,refuse_rate,remarks",
                rows.foods(), f -> new Object[] { f.versionId(), f.foodNo(), f.indexNo(), f.categoryCode(),
                        f.foodName(), f.cookingState(), f.baseWeightG(), f.refuseRate(), f.remarks() });
        csv("nutrient", "version_id,nutrient_code,nutrient_name,unit,display_scale,display_order",
                rows.nutrients(), n -> new Object[] { n.versionId(), n.nutrientCode(), n.nutrientName(),
                        n.unit(), n.displayScale(), n.displayOrder() });
        csv("food_nutrition", "version_id,food_no,nutrient_code,amount,value_status,raw_value,note_mark,energy_used",
                rows.values(), v -> new Object[] { v.versionId(), v.foodNo(), v.nutrientCode(), v.amount(),
                        v.valueStatus(), v.rawValue(), v.noteMark(), v.energyUsed() });
        return csvChanged;
    }

    /**
     * gzip 単位で生成し、同じ処理対象日の欠落・不一致だけを保存する。
     *
     * @param <T>
     *     マスタの行型
     * @param name
     *     ファイル名の本体
     * @param header
     *     列定義
     * @param rows
     *     主キー順の対象行
     * @param columns
     *     出力対象の列を取り出す処理
     * @throws IOException
     *     生成、保存または照合に失敗した場合
     */
    private <T> void csv(String name, String header, List<T> rows, Function<T, Object[]> columns) throws IOException {
        var buffer = new ByteArrayOutputStream();
        try (var gzip = new GZIPOutputStream(buffer);
                var writer = new BufferedWriter(new OutputStreamWriter(gzip, StandardCharsets.UTF_8));
                var printer = new CSVPrinter(writer, FORMAT)) {
            printer.printRecord((Object[]) header.split(","));
            for (T row : rows) {
                printer.printRecord(columns.apply(row));
            }
        }
        String key = prefix + name + ".csv.gz";
        byte[] content = buffer.toByteArray();
        String revision = files.revision(key);
        if (revision == null || !files.matches(key, content)) {
            files.write(key, content, revision);
            csvChanged = true;
            if (!files.matches(key, content)) {
                throw new IOException("転送結果が一致しません");
            }
        }
    }
}
