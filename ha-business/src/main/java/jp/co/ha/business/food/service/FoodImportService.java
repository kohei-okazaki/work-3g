package jp.co.ha.business.food.service;

import jp.co.ha.business.food.dto.FoodChunk;
import jp.co.ha.business.food.dto.FoodImportCheck;
import jp.co.ha.db.dto.FoodImportCounts;
import jp.co.ha.db.dto.FoodImportResult;
import jp.co.ha.db.entity.FoodImportHistory;
import jp.co.ha.db.entity.FoodVersion;

/**
 * 食品成分表の試行開始、未公開版の登録、公開の確定を管理する。
 *
 * @version 1.0.0
 */
public interface FoodImportService {

    /**
     * ファイルの取得失敗も追跡できるよう、起動ごとに履歴を先に確定する。
     *
     * @param history
     *     起動と取込元
     * @return 取込ID
     * @throws IllegalArgumentException
     *     再試行元が失敗した取込でない場合
     */
    long start(FoodImportHistory history);

    /**
     * 内容と改訂順を判定し、登録可能な試行だけに版IDと処理権を払い出す。
     *
     * @param version
     *     取込IDと承認済みの版情報
     * @param sha256
     *     ファイル内容のSHA-256（16進数）
     * @return 処理権取得時は RUNNING、既存の成功分は DUPLICATE、競合・遅着は FAILED
     * @throws IllegalStateException
     *     同じ取込IDで再度準備した場合
     */
    FoodImportResult prepare(FoodVersion version, String sha256);

    /**
     * 未承認の原本のチェックサムを記録し、版を作成せず試行を終了する。
     *
     * @param importId
     *     取得を終えた取込ID
     * @param sha256
     *     原本のSHA-256
     */
    void rejectUnapproved(long importId, String sha256);

    /**
     * 検証済みの本表を分割して登録し、旧版との食品別の差分を集計して公開する。
     *
     * @param importId
     *     処理権を持つ取込ID
     * @param table
     *     解析で全件を検証した本表
     * @param check
     *     承認済みの版別期待値
     * @param excludedCount
     *     解析で除外した見出し等の行数
     */
    void stageAndPublish(long importId, FoodChunk table, FoodImportCheck check, int excludedCount);

    /**
     * 一つの未公開版に分類、成分定義、食品、食品別成分の順で追加する。
     *
     * @param importId
     *     処理権を持つ取込ID
     * @param chunk
     *     追加対象の行
     * @throws IllegalArgumentException
     *     対象版や数値の精度が不正な場合
     * @throws IllegalStateException
     *     処理権がない場合
     */
    void stage(long importId, FoodChunk chunk);

    /**
     * 全件を照合して公開先と試行の成功を同時に確定する。
     *
     * @param importId
     *     処理権を持つ取込ID
     * @param check
     *     承認済みの原表の期待値
     * @param counts
     *     旧版との比較結果を含む食品行単位の件数
     * @throws IllegalStateException
     *     処理権・世代・改訂順・検証結果が一致しない場合
     */
    void publish(long importId, FoodImportCheck check, FoodImportCounts counts);

    /**
     * 入力取得・解析等の失敗を別取引で確定する。終了済みの試行は変更しない。
     *
     * @param importId
     *     失敗した取込ID
     * @param counts
     *     失敗時点の件数
     * @param location
     *     工程またはシート・行・列
     * @param reason
     *     入力値や例外本文を含まない理由
     */
    void fail(long importId, FoodImportCounts counts, String location, String reason);

    /**
     * 取込元と業務上の結果を実行ID・版IDとともに取得する。
     *
     * @param importId
     *     取込ID
     * @return 履歴。該当なしは null
     */
    FoodImportResult findResult(long importId);
}
