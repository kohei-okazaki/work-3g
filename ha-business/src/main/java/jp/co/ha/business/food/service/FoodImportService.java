package jp.co.ha.business.food.service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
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
import jp.co.ha.db.dto.FoodCitation;
import jp.co.ha.db.entity.FoodImportHistory;
import jp.co.ha.db.entity.NutrientMt;
import jp.co.ha.db.mapper.FoodCategoryMtMapper;
import jp.co.ha.db.mapper.FoodImportHistoryMapper;
import jp.co.ha.db.mapper.FoodMtMapper;
import jp.co.ha.db.mapper.FoodNutritionMtMapper;
import jp.co.ha.db.mapper.NutrientMtMapper;

/**
 * 取込履歴を記録し、検証済みの原表で食品マスタを全件洗い替える。
 *
 * @version 1.0.0
 */
@Service
public class FoodImportService {

    /** 一度の INSERT のパラメータ数を抑える上限 */
    private static final int INSERT_SIZE = 1000;
    /** 呼び出し側のジョブやステップから独立して確定する取引 */
    private final TransactionTemplate transaction;
    /** 試行の結果 */
    private final FoodImportHistoryMapper foodImportHistoryMapper;
    /** 分類と群別の件数 */
    private final FoodCategoryMtMapper foodCategoryMtMapper;
    /** 食品 */
    private final FoodMtMapper foodMtMapper;
    /** 成分コードと単位 */
    private final NutrientMtMapper nutrientMtMapper;
    /** 食品別成分と状態別の件数 */
    private final FoodNutritionMtMapper foodNutritionMtMapper;

    /**
     * MyBatis と同じデータソースで試行の記録と全件登録を管理する。
     *
     * @param manager
     *     トランザクション管理
     * @param foodImportHistoryMapper
     *     取込履歴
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
            FoodImportHistoryMapper foodImportHistoryMapper, FoodCategoryMtMapper foodCategoryMtMapper,
            FoodMtMapper foodMtMapper, NutrientMtMapper nutrientMtMapper,
            FoodNutritionMtMapper foodNutritionMtMapper) {
        transaction = new TransactionTemplate(manager);
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.foodImportHistoryMapper = foodImportHistoryMapper;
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
     * 原本の照合結果を解析前に記録する。
     *
     * @param importId
     *     取込ID
     * @param sha256
     *     原本のチェックサム
     * @param source
     *     承認した原本の出典。未承認なら null
     */
    public void recordChecksum(long importId, String sha256, FoodCitation source) {
        transaction.executeWithoutResult(status -> requireOne(foodImportHistoryMapper.recordChecksum(
                importId, sha256.toLowerCase(Locale.ROOT), source)));
    }

    /**
     * 原本の件数と精度を確認し、4表の入替・検算・成功記録を一括確定する。
     *
     * @param importId
     *     取込ID
     * @param source
     *     原表の出典
     * @param table
     *     解析後の全行
     * @param check
     *     承認済み原本の分類別件数・単位・数値状態別件数
     * @param excludedCount
     *     除外行数
     * @throws RuntimeException
     *     検証または DB の処理に失敗した場合
     */
    public void replace(long importId, FoodCitation source, FoodChunk table, FoodImportCheck check, int excludedCount) {
        int read = table.foods().size();
        String phase = "VALIDATE";
        try {
            validateInput(table, check);
            phase = "REPLACE";
            transaction.executeWithoutResult(status -> {
                foodNutritionMtMapper.deleteAll();
                foodMtMapper.deleteAll();
                nutrientMtMapper.deleteAll();
                foodCategoryMtMapper.deleteAll();
                insert(table.categories(), rows -> foodCategoryMtMapper.insert(source, rows));
                insert(table.nutrients(), nutrientMtMapper::insert);
                insert(table.foods(), foodMtMapper::insert);
                insert(table.values(), foodNutritionMtMapper::insert);
                validate(check, read);
                var counts = new FoodImportCounts(read, read, 0, excludedCount);
                requireOne(foodImportHistoryMapper.finish(importId, "SUCCESS", counts, null, null));
            });
        } catch (RuntimeException error) {
            try {
                fail(importId, new FoodImportCounts(read, 0, 1, excludedCount), phase,
                        "食品マスタの検証または登録に失敗 " + error.getClass().getSimpleName());
            } catch (RuntimeException failure) {
                error.addSuppressed(failure);
            }
            throw error;
        }
    }

    /**
     * 失敗した処理のロールバック後も理由を残す。確定済みの結果は上書きしない。
     *
     * @param importId
     *     取込ID
     * @param counts
     *     食品行単位の件数
     * @param location
     *     エラー位置
     * @param reason
     *     記録可能な失敗理由
     */
    public void fail(long importId, FoodImportCounts counts, String location, String reason) {
        transaction.executeWithoutResult(status ->
                foodImportHistoryMapper.finish(importId, "FAILED", counts, location, reason));
    }

    /**
     * 取込元と業務上の結果を実行IDとともに取得する。
     *
     * @param importId
     *     取込ID
     * @return 履歴。該当なしは null
     */
    public FoodImportResult findResult(long importId) {
        return transaction.execute(status -> foodImportHistoryMapper.findResult(importId));
    }

    /**
     * 空の原本や検算と件数の異なる原本、小数部が失われるデータを削除前に拒否する。
     *
     * @param table
     *     解析した全行
     * @param check
     *     原表の期待値
     * @throws IllegalArgumentException
     *     件数または小数桁が不正な場合
     */
    private void validateInput(FoodChunk table, FoodImportCheck check) {
        int foods = table.foods().size();
        int nutrients = table.nutrients().size();
        if (foods == 0 || nutrients == 0 || table.categories().isEmpty()
                || table.categories().size() != check.categoryCounts().size()
                || foods != check.categoryCounts().values().stream().mapToLong(Long::longValue).sum()
                || nutrients != check.units().size() || table.values().size() != (long) foods * nutrients
                || table.values().size() != check.statusCounts().values().stream().mapToLong(Long::longValue).sum()) {
            throw new IllegalArgumentException("原表の件数が一致しません");
        }
        for (var food : table.foods()) {
            if (food.baseWeightG().stripTrailingZeros().scale() > 2) {
                throw new IllegalArgumentException("基準重量の小数桁超過");
            }
        }
        for (var value : table.values()) {
            if (value.amount() != null && value.amount().stripTrailingZeros().scale() > 4) {
                throw new IllegalArgumentException("成分値の小数桁超過");
            }
        }
    }

    /**
     * 全件登録の結果をコミット前に照合する。
     *
     * @param check
     *     原表の期待値
     * @param read
     *     食品数
     * @throws IllegalStateException
     *     登録内容に過不足がある場合
     */
    private void validate(FoodImportCheck check, int read) {
        var foods = distribution(foodCategoryMtMapper.countFoods());
        var units = nutrientMtMapper.findAll().stream()
                .collect(Collectors.toMap(NutrientMt::nutrientCode, NutrientMt::unit));
        var values = distribution(foodNutritionMtMapper.countByStatus());
        if (foods.values().stream().mapToLong(Long::longValue).sum() != read
                || !foods.equals(check.categoryCounts()) || !units.equals(check.units())
                || !values.equals(check.statusCounts())) {
            throw new IllegalStateException("原表の定義または取込結果と登録内容が一致しません");
        }
    }

    /**
     * 出現順に依存しない件数比較用に変換する。
     *
     * @param counts
     *     マスタの集計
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
