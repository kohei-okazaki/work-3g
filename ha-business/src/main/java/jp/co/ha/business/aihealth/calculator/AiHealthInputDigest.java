package jp.co.ha.business.aihealth.calculator;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

import jp.co.ha.business.aihealth.dto.AiHealthAnalysisInput.GoalTiming;
import jp.co.ha.business.aihealth.dto.AiHealthAnalysisPeriod;
import jp.co.ha.business.food.dto.NutritionSummary;
import jp.co.ha.db.dto.AiHealthMeasurement;
import jp.co.ha.db.dto.AnalysisMeal;
import jp.co.ha.db.dto.WorkoutLine;
import jp.co.ha.db.entity.UserHealthGoal;

/**
 * 丸めて同じになる訂正や削除も区別する業務内の入力識別値を作る。
 *
 * @version 1.0.0
 */
public final class AiHealthInputDigest {

    /** 集計の対象・計算方法・正規化順が変わるときに更新する版 */
    private static final String VERSION = "1";
    /** 1回の集計に閉じた計算状態 */
    private final MessageDigest digest;

    /**
     * 1人分の照合を開始する。
     *
     * @throws IllegalStateException
     *     SHA-256を利用できない場合
     */
    private AiHealthInputDigest() {
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256を利用できません。", e);
        }
    }

    /**
     * 取得順が確定している両期間の元行から識別値を計算する。手動・定期の区別は含めない。
     *
     * @param period
     *     分析期間
     * @param measurements
     *     測定日時順の日別記録
     * @param goal
     *     期間末に適用できる目標。なければnull
     * @param timing
     *     目標の適用状況
     * @param lines
     *     実施日・実績・種目・セット順の運動
     * @param meals
     *     食事日・食事ID順の食事
     * @param previous
     *     前期間の保存成分集計
     * @param current
     *     対象期間の保存成分集計
     * @return 入力識別値（16進64文字）
     */
    public static String calculate(AiHealthAnalysisPeriod period, List<AiHealthMeasurement> measurements,
            UserHealthGoal goal, GoalTiming timing, List<WorkoutLine> lines, List<AnalysisMeal> meals,
            NutritionSummary previous, NutritionSummary current) {
        var key = new AiHealthInputDigest();
        key.add(VERSION, period.start(), period.end(), timing);
        for (var row : measurements) {
            key.add("H", row.seqHealthInfoId(), row.measuredAt(), row.updatedAt(), row.weight(), row.bmi(),
                    row.bodyFatPercentage(), row.muscleMass(), row.waistCircumference());
        }
        if (goal != null) {
            key.add("G", goal.getSeqHealthGoalId(), goal.getRegDate(), goal.getUpdateDate(),
                    goal.getWeight(), goal.getBaselineWeight(), goal.getBodyFatPercentage(),
                    goal.getBaselineBodyFatPercentage(), goal.getMuscleMass(), goal.getBaselineMuscleMass(),
                    goal.getWaistCircumference(), goal.getBaselineWaistCircumference());
        }
        for (var row : lines) {
            key.add("W", row.workoutId(), row.date(), row.updatedAt(), row.exerciseNo(), row.exerciseId(),
                    row.minutes(), row.setNo(), row.weightKg(), row.repetitions());
        }
        for (var row : meals) {
            key.add("M", row.mealId(), row.mealDate(), row.revision());
        }
        key.addNutrition(previous);
        key.addNutrition(current);
        return HexFormat.of().formatHex(key.digest.digest());
    }

    /**
     * 日別の適用目標と未丸め量を含める。食品名・出典は使用しない。
     *
     * @param summary
     *     日付順の栄養集計
     */
    private void addNutrition(NutritionSummary summary) {
        for (var day : summary.days()) {
            for (var total : day.totals()) {
                add("N", day.date(), total.code(), total.unit(), total.scale(), total.knownCount(),
                        total.itemCount(), total.total(), total.goal(), total.flags());
            }
        }
    }

    /**
     * nullと空文字を区別し、値の境界が連結で失われないよう長さを付けて逐次処理する。
     *
     * @param fields
     *     固定順の項目
     */
    private void add(Object... fields) {
        for (var field : fields) {
            if (field == null) {
                digest.update((byte) '-');
            } else {
                var bytes = field.toString().getBytes(StandardCharsets.UTF_8);
                digest.update(Integer.toString(bytes.length).getBytes(StandardCharsets.US_ASCII));
                digest.update((byte) ':');
                digest.update(bytes);
            }
        }
    }
}
