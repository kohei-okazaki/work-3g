package jp.co.ha.db.mapper;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.dto.FoodCitation;
import jp.co.ha.db.dto.FoodImportCounts;
import jp.co.ha.db.dto.FoodImportResult;
import jp.co.ha.db.entity.FoodImportHistory;

/**
 * 起動ごとの業務履歴と分析出力の排他を扱う。
 *
 * @version 1.0.0
 */
public interface FoodImportHistoryMapper {

    /**
     * ファイル取得前に取込履歴を採番する。
     *
     * @param history
     *     取得前の試行
     * @return 登録件数
     */
    int insert(FoodImportHistory history);

    /**
     * 取得した内容を処理開始前の試行に一度だけ紐付ける。
     *
     * @param importId
     *     取込ID
     * @param source
     *     承認した原表の出典。未承認時は null
     * @param sha256
     *     取得済みファイルのチェックサム。取得前は未指定
     * @return 更新件数
     */
    int recordChecksum(@Param("importId") Long importId, @Param("sha256") String sha256,
            @Param("source") FoodCitation source);

    /**
     * 実行中の試行だけを終了し、食品行単位の集計と失敗理由を保存する。
     *
     * @param importId
     *     取込ID
     * @param importStatus
     *     取込結果
     * @param counts
     *     食品行単位の処理件数
     * @param errorLocation
     *     エラー位置。正常時は未指定
     * @param errorReason
     *     エラー理由。正常時は未指定
     * @return 更新件数
     */
    int finish(@Param("importId") Long importId, @Param("importStatus") String importStatus,
            @Param("counts") FoodImportCounts counts, @Param("errorLocation") String errorLocation,
            @Param("errorReason") String errorReason);

    /**
     * 取込のない日も出力を直列化するため、最初の履歴行をロックする。
     *
     * @return ロックした取込ID。履歴がなければ null
     */
    Long lockForExport();

    /**
     * 失敗した試行も含めて取込元と結果を返す。
     *
     * @param importId
     *     取込ID
     * @return 照合結果。該当しない場合は null
     */
    FoodImportResult findResult(@Param("importId") Long importId);
}
