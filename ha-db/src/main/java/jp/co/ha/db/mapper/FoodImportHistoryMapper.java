package jp.co.ha.db.mapper;

import jp.co.ha.db.dto.FoodImportCounts;
import jp.co.ha.db.dto.FoodImportResult;
import jp.co.ha.db.entity.FoodImportHistory;

import org.apache.ibatis.annotations.Param;

/**
 * 起動ごとの業務履歴とファイル内容による成功判定を扱う。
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
     * @param sha256
     *     取得済みファイルのチェックサム。取得前は未指定
     * @return 更新件数
     */
    int recordChecksum(@Param("importId") Long importId, @Param("sha256") String sha256);

    /**
     * 過去の公開成功分だけを重複判定の対象とする。
     *
     * @param sha256
     *     取得済みファイルのチェックサム。取得前は未指定
     * @return 同一内容が公開済みの場合は true
     */
    boolean hasPublished(@Param("sha256") String sha256);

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
     * 同じ配置日の出力を直列化するため、その日最初に公開した取込の履歴行をロックする。
     *
     * @param importId
     *     出力元の取込ID
     * @return ロックした取込ID。出力元が公開済みでなければ null
     */
    Long lockExportDate(@Param("importId") Long importId);

    /**
     * 版が作成されなかった試行も含めて取込元と結果を返す。
     *
     * @param importId
     *     取込ID
     * @return 照合結果。該当しない場合は null
     */
    FoodImportResult findResult(@Param("importId") Long importId);
}
