package jp.co.ha.batch.nutrition;

import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Function;
import java.util.zip.GZIPOutputStream;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

import jp.co.ha.business.food.dto.FoodExport;
import tools.jackson.databind.json.JsonMapper;

/**
 * 一回の出力で扱う食品マスタを CSV に変換し、全ファイルの転送確認後に完了を公開する。
 *
 * @version 1.0.0
 */
public final class NutritionExportWriter {

    /** 日次連携と同じ区切りと引用規則を使い、実行 OS によらず LF に固定する */
    private static final CSVFormat FORMAT = CSVFormat.RFC4180.builder().setRecordSeparator('\n').get();
    /** 出力と再送の照合先 */
    private final NutritionExportFiles files;
    /** 同一取込だけを格納するディレクトリ */
    private final String prefix;
    /** 完了ファイルのオブジェクトキー */
    private final String marker;
    /** 完了済みならデータも完了ファイルも変更しない */
    private final boolean completed;
    /** 出力順を保った照合済みファイル */
    private final List<Entry> entries = new ArrayList<>();

    /**
     * 取込単位のロックを取得した後に、完了ファイルの有無を判定する。
     *
     * @param files
     *     保存先
     * @param prefix
     *     配置日、版、取込IDを含むキーの接頭辞
     * @throws IOException
     *     保存先を照会できない場合
     */
    NutritionExportWriter(NutritionExportFiles files, String prefix) throws IOException {
        this.files = files;
        this.prefix = prefix;
        this.marker = prefix + "_SUCCESS.json";
        this.completed = files.revision(marker) != null;
    }

    /**
     * 同じ版の全件を固定した列順で照合する。実行日時や現在の公開状態は再送で変わるため含めない。
     *
     * @param data
     *     公開済みマスタ
     * @param json
     *     完了ファイルの変換器
     * @return 完了済みの内容を再確認した場合は true
     * @throws IOException
     *     転送失敗または照合不一致の場合
     */
    boolean publish(FoodExport data, JsonMapper json) throws IOException {
        var rows = data.rows();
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

        var version = data.version();
        var manifest = new LinkedHashMap<String, Object>();
        manifest.put("importId", version.importId());
        manifest.put("publishedVersionId", version.versionId());
        manifest.put("targetDate", data.targetDate().format(DateTimeFormatter.BASIC_ISO_DATE));
        manifest.put("sourceSha256", data.sourceSha256());
        manifest.put("edition", version.edition());
        manifest.put("publicationMonth", version.publicationMonth());
        manifest.put("updatedOn", version.updatedOn());
        manifest.put("correctionDate", version.correctionDate());
        manifest.put("correctionNo", version.correctionNo());
        manifest.put("citation", version.citation());
        manifest.put("sourceUrl", version.sourceUrl());
        manifest.put("layoutId", version.layoutId());
        manifest.put("files", entries);
        byte[] content = json.writeValueAsBytes(manifest);
        if (completed) {
            if (!files.matches(marker, content)) {
                throw new IOException("完了ファイルが一致しません");
            }
        } else {
            files.write(marker, content, null);
        }
        return completed;
    }

    /**
     * gzip 単位で生成し、未完了時の欠落・不一致だけを保存する。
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
            if (completed) {
                throw new IOException("完了済みのファイルが一致しません");
            }
            files.write(key, content, revision);
            if (!files.matches(key, content)) {
                throw new IOException("転送結果が一致しません");
            }
        }
        entries.add(new Entry(key, rows.size(), FoodTableParser.digest(content)));
    }

    /**
     * 分析側が同じ版の転送結果を検査するための明細。
     *
     * @param key
     *     出力キー
     * @param rows
     *     ヘッダーを除く論理行数
     * @param sha256
     *     gzip 圧縮後のチェックサム
     * @version 1.0.0
     */
    public record Entry(String key, int rows, String sha256) {
    }
}
