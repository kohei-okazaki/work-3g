package jp.co.ha.business.food.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import jp.co.ha.business.food.dto.FoodChunk;
import jp.co.ha.business.food.dto.FoodImportCheck;
import jp.co.ha.db.dto.FoodCount;
import jp.co.ha.db.dto.FoodImportCounts;
import jp.co.ha.db.dto.FoodImportResult;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.entity.FoodImportHistory;
import jp.co.ha.db.entity.FoodPublication;
import jp.co.ha.db.entity.FoodVersion;
import jp.co.ha.db.entity.NutrientMt;
import jp.co.ha.db.mapper.FoodCategoryMtMapper;
import jp.co.ha.db.mapper.FoodImportHistoryMapper;
import jp.co.ha.db.mapper.FoodMtMapper;
import jp.co.ha.db.mapper.FoodNutritionMtMapper;
import jp.co.ha.db.mapper.FoodPublicationMapper;
import jp.co.ha.db.mapper.FoodVersionMapper;
import jp.co.ha.db.mapper.NutrientMtMapper;

/**
 * 取込の処理権を短い取引で確定し、全件検証が終わるまで旧公開版を維持する。
 *
 * @version 1.0.0
 */
@Service
public class FoodImportService {

    /** ファイル単位の失敗・重複で食品の集計がない場合の件数 */
    private static final FoodImportCounts EMPTY = new FoodImportCounts(0, 0, 0, 0, 0, 0, 0);
    /** 一度の INSERT のパラメータ数を抑える上限 */
    private static final int INSERT_SIZE = 1000;
    /** 食品別成分の確定単位。1回の INSERT より大きくし、処理権の再確認回数を抑える */
    private static final int DETAIL_CHUNK_SIZE = 10000;
    /** 呼び出し側のジョブやステップから独立して確定する取引 */
    private final TransactionTemplate transaction;
    /** 試行の結果 */
    private final FoodImportHistoryMapper foodImportHistoryMapper;
    /** 処理権と公開先 */
    private final FoodPublicationMapper foodPublicationMapper;
    /** 改訂順と公開状態 */
    private final FoodVersionMapper foodVersionMapper;
    /** 分類と群別の件数 */
    private final FoodCategoryMtMapper foodCategoryMtMapper;
    /** 版内の食品 */
    private final FoodMtMapper foodMtMapper;
    /** 成分コードと単位 */
    private final NutrientMtMapper nutrientMtMapper;
    /** 食品別成分と状態別の件数 */
    private final FoodNutritionMtMapper foodNutritionMtMapper;

    /**
     * MyBatis と同じデータソースで履歴・チャンク・公開の確定を分離する。
     *
     * @param manager
     *     トランザクション管理
     * @param foodImportHistoryMapper
     *     取込履歴
     * @param foodPublicationMapper
     *     公開管理
     * @param foodVersionMapper
     *     版
     * @param foodCategoryMtMapper
     *     分類
     * @param foodMtMapper
     *     食品
     * @param nutrientMtMapper
     *     成分定義
     * @param foodNutritionMtMapper
     *     食品別成分
     */
    FoodImportService(PlatformTransactionManager manager,
            FoodImportHistoryMapper foodImportHistoryMapper, FoodPublicationMapper foodPublicationMapper,
            FoodVersionMapper foodVersionMapper, FoodCategoryMtMapper foodCategoryMtMapper,
            FoodMtMapper foodMtMapper, NutrientMtMapper nutrientMtMapper,
            FoodNutritionMtMapper foodNutritionMtMapper) {
        transaction = new TransactionTemplate(manager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.foodImportHistoryMapper = foodImportHistoryMapper;
        this.foodPublicationMapper = foodPublicationMapper;
        this.foodVersionMapper = foodVersionMapper;
        this.foodCategoryMtMapper = foodCategoryMtMapper;
        this.foodMtMapper = foodMtMapper;
        this.nutrientMtMapper = nutrientMtMapper;
        this.foodNutritionMtMapper = foodNutritionMtMapper;
    }

    /**
     * ファイルの取得失敗も追跡できるよう、起動ごとに履歴を先に確定する。
     *
     * @param history
     *     起動と取込元
     * @return 取込ID
     * @throws IllegalArgumentException
     *     再試行元が失敗した取込でない場合
     */
    public long start(FoodImportHistory history) {
        transaction.executeWithoutResult(status -> {
            if (history.getRetryOf() != null) {
                var previous = foodImportHistoryMapper.findResult(history.getRetryOf());
                if (previous == null || !"FAILED".equals(previous.importStatus())) {
                    throw new IllegalArgumentException("再試行元には失敗した取込IDを指定してください");
                }
            }
            requireOne(foodImportHistoryMapper.insert(history));
        });
        return history.getImportId();
    }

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
    public FoodImportResult prepare(FoodVersion version, String sha256) {
        long importId = version.getImportId();
        // 版情報の登録失敗でも取得済みの内容を追跡する。二重呼出しは先行試行に触れずに拒否する。
        String checksum = sha256.toLowerCase(Locale.ROOT);
        requireOne(execute(importId, "CHECKSUM", EMPTY,
                () -> foodImportHistoryMapper.recordChecksum(importId, checksum)));
        return execute(importId, "PREPARE", EMPTY, () -> {
            var publication = foodPublicationMapper.lock();
            if (publication.activeImportId() != null) {
                finish(importId, "FAILED", EMPTY, "PREPARE", "取込競合");
            } else if (foodImportHistoryMapper.hasPublished(checksum)) {
                finish(importId, "DUPLICATE", EMPTY, null, null);
            } else if (!isNewer(publication, version.getUpdatedOn(), version.getCorrectionNo())) {
                finish(importId, "FAILED", EMPTY, "PREPARE", "公開済みの最大改訂順以下");
            } else {
                requireOne(foodPublicationMapper.claim(importId));
                requireOne(foodVersionMapper.insert(version, publication.generation()));
            }
            return foodImportHistoryMapper.findResult(importId);
        });
    }

    /**
     * 未承認の原本のチェックサムを記録し、版を作成せず試行を終了する。
     *
     * @param importId
     *     取得を終えた取込ID
     * @param sha256
     *     原本のSHA-256
     */
    public void rejectUnapproved(long importId, String sha256) {
        execute(importId, "CHECKSUM", EMPTY, () -> {
            requireOne(foodImportHistoryMapper.recordChecksum(importId, sha256));
            finish(importId, "FAILED", EMPTY, "SHA-256", "承認済みの原本と一致しません");
            return null;
        });
    }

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
    public void stageAndPublish(long importId, FoodChunk table, FoodImportCheck check, int excludedCount) {
        int read = table.foods().size();
        var parsed = new FoodImportCounts(read, 0, 0, 0, 0, 0, excludedCount);
        stage(importId, new FoodChunk(table.categories(), table.nutrients(), table.foods(), List.of()), parsed);
        var values = table.values();
        for (int offset = 0; offset < values.size(); offset += DETAIL_CHUNK_SIZE) {
            var part = values.subList(offset, Math.min(offset + DETAIL_CHUNK_SIZE, values.size()));
            stage(importId, new FoodChunk(List.of(), List.of(), List.of(), part), parsed);
        }
        var counts = execute(importId, "COMPARE", parsed, () -> {
            var publication = foodPublicationMapper.lock();
            var version = staging(importId, publication);
            if (publication.versionId() == null) {
                return new FoodImportCounts(read, read, 0, 0, 0, 0, excludedCount);
            }
            var diff = foodMtMapper.compare(version.versionId(), publication.versionId());
            int matched = diff.matchedCount();
            return new FoodImportCounts(read, read - matched, matched - diff.unchangedCount(),
                    diff.unchangedCount(), 0, diff.previousCount() - matched, excludedCount);
        });
        publish(importId, check, counts);
    }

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
    public void stage(long importId, FoodChunk chunk) {
        stage(importId, chunk, EMPTY);
    }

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
    public void publish(long importId, FoodImportCheck check, FoodImportCounts counts) {
        execute(importId, "PUBLISH", counts, () -> {
            var publication = foodPublicationMapper.lock();
            var version = staging(importId, publication);
            validate(version.versionId(), check, counts);
            if (publication.versionId() != null) {
                requireOne(foodVersionMapper.archive(publication.versionId()));
            }
            requireOne(foodVersionMapper.publish(version.versionId(), importId));
            requireOne(foodPublicationMapper.publish(version));
            finish(importId, "PUBLISHED", counts, null, null);
            return null;
        });
    }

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
    public void fail(long importId, FoodImportCounts counts, String location, String reason) {
        transaction.executeWithoutResult(status -> {
            foodPublicationMapper.lock();
            if (foodImportHistoryMapper.finish(importId, "FAILED", counts, location, reason) == 1) {
                foodVersionMapper.fail(importId);
                foodPublicationMapper.release(importId);
            }
        });
    }

    /**
     * 取込元と業務上の結果を実行ID・版IDとともに取得する。
     *
     * @param importId
     *     取込ID
     * @return 履歴。該当なしは null
     */
    public FoodImportResult findResult(long importId) {
        return transaction.execute(status -> foodImportHistoryMapper.findResult(importId));
    }

    /**
     * チャンクの失敗時も解析済みの読込・除外件数を履歴に残す。
     *
     * @param importId
     *     取込ID
     * @param chunk
     *     今回確定する登録行
     * @param counts
     *     本表全体の解析時点の件数
     */
    private void stage(long importId, FoodChunk chunk, FoodImportCounts counts) {
        execute(importId, "STAGING", counts, () -> {
            var version = staging(importId, foodPublicationMapper.lock());
            Long id = version.versionId();
            if (chunk.categories().stream().anyMatch(row -> !id.equals(row.versionId()))
                    || chunk.nutrients().stream().anyMatch(row -> !id.equals(row.versionId()))
                    || chunk.foods().stream().anyMatch(row -> !id.equals(row.versionId()))
                    || chunk.values().stream().anyMatch(row -> !id.equals(row.versionId()))) {
                throw new IllegalArgumentException("異なる版の行は登録できません");
            }
            // MySQL が DECIMAL の小数部を丸める前に、原表の精度を損なう入力を拒否する。
            for (var food : chunk.foods()) {
                if (food.baseWeightG().stripTrailingZeros().scale() > 2) {
                    throw new IllegalArgumentException("基準重量の小数桁超過");
                }
            }
            for (var value : chunk.values()) {
                if (value.amount() != null && value.amount().stripTrailingZeros().scale() > 4) {
                    throw new IllegalArgumentException("成分値の小数桁超過");
                }
            }
            insert(chunk.categories(), foodCategoryMtMapper::insert);
            insert(chunk.nutrients(), nutrientMtMapper::insert);
            insert(chunk.foods(), foodMtMapper::insert);
            insert(chunk.values(), foodNutritionMtMapper::insert);
            return null;
        });
    }

    /**
     * 確定に失敗した取引をロールバックした後、元の例外を保持して失敗を記録する。
     *
     * @param <T>
     *     処理結果の型
     * @param importId
     *     対象の取込ID
     * @param phase
     *     失敗時に記録する工程
     * @param counts
     *     判明している食品件数
     * @param action
     *     工程内の処理
     * @return 確定済みの結果
     * @throws RuntimeException
     *     工程の処理または確定に失敗した場合
     */
    private <T> T execute(long importId, String phase, FoodImportCounts counts, Supplier<T> action) {
        try {
            return transaction.execute(status -> action.get());
        } catch (RuntimeException error) {
            try {
                fail(importId, counts, phase, "取込処理または整合性検証に失敗");
            } catch (RuntimeException failure) {
                error.addSuppressed(failure);
            }
            throw error;
        }
    }

    /**
     * 処理権、開始世代、公開済み最大改訂順を更新前に照合する。
     *
     * @param importId
     *     取込ID
     * @param publication
     *     ロック済みの公開管理行
     * @return 登録または公開が可能な版
     * @throws IllegalStateException
     *     更新条件を満たさない場合
     */
    private FoodVersionInfo staging(long importId, FoodPublication publication) {
        if (!Long.valueOf(importId).equals(publication.activeImportId())) {
            throw new IllegalStateException("取込の処理権がありません");
        }
        var version = foodVersionMapper.findStaging(importId);
        if (version == null || version.startGeneration() != publication.generation()
                || !isNewer(publication, version.updatedOn(), version.correctionNo())) {
            throw new IllegalStateException("版の公開条件が変わりました");
        }
        return version;
    }

    /**
     * 配置日による巻き戻しを防ぐため、原表更新日と同日訂正順を比較する。
     *
     * @param publication
     *     公開管理行
     * @param updatedOn
     *     原表更新日
     * @param correctionNo
     *     同日訂正順
     * @return 初回または公開済み最大改訂順より新しい場合は true
     */
    private boolean isNewer(FoodPublication publication, LocalDate updatedOn, int correctionNo) {
        return publication.maxUpdatedOn() == null || updatedOn.isAfter(publication.maxUpdatedOn())
                || updatedOn.equals(publication.maxUpdatedOn()) && correctionNo > publication.maxCorrectionNo();
    }

    /**
     * 複合キーと外部キーで重複・範囲外を排除した明細が食品数と成分数の直積を満たすか確認する。
     *
     * @param versionId
     *     未公開版ID
     * @param check
     *     原表の検証基準
     * @param counts
     *     食品行単位の結果
     * @throws IllegalStateException
     *     空、件数・状態・単位の不一致、不正行がある場合
     */
    private void validate(long versionId, FoodImportCheck check, FoodImportCounts counts) {
        var foods = distribution(foodCategoryMtMapper.countFoods(versionId));
        var units = nutrientMtMapper.findByVersion(versionId).stream()
                .collect(Collectors.toMap(NutrientMt::nutrientCode, NutrientMt::unit));
        var values = distribution(foodNutritionMtMapper.countByStatus(versionId));
        long rows = foods.values().stream().mapToLong(Long::longValue).sum();
        long details = values.values().stream().mapToLong(Long::longValue).sum();
        if (rows == 0 || units.isEmpty() || rows != counts.readCount() || counts.errorCount() != 0
                || rows != (long) counts.insertCount() + counts.updateCount() + counts.skipCount()
                || details != rows * units.size() || !foods.equals(check.categoryCounts())
                || !units.equals(check.units()) || !values.equals(check.statusCounts())) {
            throw new IllegalStateException("原表の定義または取込結果と登録内容が一致しません");
        }
    }

    /**
     * 出現順に依存しない件数比較用に変換する。
     *
     * @param counts
     *     版内の集計
     * @return コードごとの件数
     */
    private Map<String, Long> distribution(List<FoodCount> counts) {
        return counts.stream().collect(Collectors.toMap(FoodCount::code, FoodCount::total));
    }

    /**
     * 参照先から順に登録できるよう、空の一覧を除き一定件数ずつ保存する。
     *
     * @param <T>
     *     マスタ行の型
     * @param rows
     *     登録行
     * @param writer
     *     テーブル別の登録処理
     * @throws IllegalStateException
     *     登録件数が不足した場合
     */
    private <T> void insert(List<T> rows, ToIntFunction<List<T>> writer) {
        for (int start = 0; start < rows.size(); start += INSERT_SIZE) {
            var part = rows.subList(start, Math.min(start + INSERT_SIZE, rows.size()));
            if (writer.applyAsInt(part) != part.size()) {
                throw new IllegalStateException("マスタの登録件数が一致しません");
            }
        }
    }

    /**
     * 実行中の試行だけに結果を書き込む。
     *
     * @param importId
     *     取込ID
     * @param result
     *     終了状態
     * @param counts
     *     取込結果の件数
     * @param location
     *     エラー位置。正常時は未指定
     * @param reason
     *     エラー理由。正常時は未指定
     */
    private void finish(long importId, String result, FoodImportCounts counts, String location, String reason) {
        requireOne(foodImportHistoryMapper.finish(importId, result, counts, location, reason));
    }

    /**
     * 更新対象の消失や他の処理による状態変更を検知する。
     *
     * @param count
     *     更新件数
     * @throws IllegalStateException
     *     対象が一件でない場合
     */
    private void requireOne(int count) {
        if (count != 1) {
            throw new IllegalStateException("取込の状態が変わりました");
        }
    }
}
