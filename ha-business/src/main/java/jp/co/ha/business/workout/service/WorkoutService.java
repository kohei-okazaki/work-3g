package jp.co.ha.business.workout.service;

import java.time.LocalDate;
import java.util.List;
import jp.co.ha.business.db.crud.AiHealthInvalidationService;
import jp.co.ha.business.workout.dto.ExerciseInputDefinition;
import jp.co.ha.business.workout.dto.WorkoutInput;
import jp.co.ha.business.workout.dto.WorkoutRecord;
import jp.co.ha.business.workout.dto.WorkoutPage;
import jp.co.ha.business.workout.dto.WorkoutAnalysis;
import jp.co.ha.db.dto.ExerciseDefinition;
import java.util.LinkedHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jp.co.ha.business.workout.WorkoutException;
import jp.co.ha.business.workout.calculator.WorkoutCalculator;
import jp.co.ha.business.workout.dto.ExerciseInput;
import jp.co.ha.business.workout.dto.SetInput;
import jp.co.ha.business.workout.validator.WorkoutValidator;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.dto.WorkoutLine;
import jp.co.ha.db.entity.ExerciseMt;
import jp.co.ha.db.entity.Workout;
import jp.co.ha.db.entity.WorkoutExercise;
import jp.co.ha.db.entity.WorkoutSet;
import jp.co.ha.db.mapper.ExerciseMtMapper;
import jp.co.ha.db.mapper.WorkoutMapper;
import jp.co.ha.db.mapper.WorkoutExerciseMapper;
import jp.co.ha.db.mapper.WorkoutSetMapper;
import jp.co.ha.db.mapper.HealthInfoMapper;

/**
 * 本人の種目を検証し、運動実績と明細を同じトランザクションで保存する。
 *
 * @version 1.0.0
 */
@Service
@Transactional(readOnly = true)
public class WorkoutService {

    /** 履歴の1ページに表示する実績数 */
    private static final int PAGE_SIZE = 20;

    /** 種目の利用範囲 */
    private final ExerciseMtMapper exerciseMtMapper;
    /** 元記録と同時に分析結果を失効させる処理 */
    private final AiHealthInvalidationService invalidationService;
    /** 実績と履歴 */
    private final WorkoutMapper workoutMapper;
    /** 実施種目 */
    private final WorkoutExerciseMapper workoutExerciseMapper;
    /** セット明細 */
    private final WorkoutSetMapper workoutSetMapper;
    /** 体組成の計測値 */
    private final HealthInfoMapper healthInfoMapper;

    /**
     * 処理に必要な依存先を受け取る。
     *
     * @param invalidationService
     *     元記録変更に伴う分析の失効
     * @param exerciseMtMapper
     *     種目の利用範囲
     * @param workoutMapper
     *     実績と履歴
     * @param workoutExerciseMapper
     *     実施種目
     * @param workoutSetMapper
     *     セット明細
     * @param healthInfoMapper
     *     体組成の計測値
     */
    WorkoutService(AiHealthInvalidationService invalidationService,
            ExerciseMtMapper exerciseMtMapper,
            WorkoutMapper workoutMapper,
            WorkoutExerciseMapper workoutExerciseMapper,
            WorkoutSetMapper workoutSetMapper,
            HealthInfoMapper healthInfoMapper) {
        this.invalidationService = invalidationService;
        this.exerciseMtMapper = exerciseMtMapper;
        this.workoutMapper = workoutMapper;
        this.workoutExerciseMapper = workoutExerciseMapper;
        this.workoutSetMapper = workoutSetMapper;
        this.healthInfoMapper = healthInfoMapper;
    }

    /**
     * 選択可能な種目を返す。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @return 共通・本人の種目
     */
    public List<ExerciseDefinition> exercises(long seqUserId) {
        return exerciseMtMapper.findAvailable(seqUserId);
    }

    /**
     * 所有者を固定して独自種目を追加する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param definition
     *     独自種目の入力
     * @return 追加した種目ID
     * @throws WorkoutException
     *     入力が不正または種目名が重複している場合
     */
    @Transactional
    public long addExercise(long seqUserId, ExerciseInputDefinition definition) {
        WorkoutValidator.validateDefinition(definition);
        var row = new ExerciseMt(seqUserId, definition.category(), definition.name().strip(),
                definition.bodyPart(), definition.recordType());
        try {
            checkWrite(exerciseMtMapper.insert(row));
        } catch (DuplicateKeyException duplicate) {
            throw new WorkoutException("この種目名は使用済みです。器具などを含めて区別してください。", duplicate);
        }
        return row.getExerciseId();
    }

    /**
     * 全種目を検証して実績を登録する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param input
     *     入力した実績
     * @return 登録した実績ID
     */
    @Transactional
    public long register(long seqUserId, WorkoutInput input) {
        var row = validate(seqUserId, input);
        checkWrite(workoutMapper.insert(row));
        insertDetails(row.getWorkoutId(), input);
        invalidationService.changed(seqUserId, input.date(), null);
        return row.getWorkoutId();
    }

    /**
     * 本人の実績と明細を一括置換する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param id
     *     対象の実績ID
     * @param input
     *     入力した実績
     */
    @Transactional
    public void update(long seqUserId, long id, WorkoutInput input) {
        var row = validate(seqUserId, input);
        row.setWorkoutId(id);
        var previous = workoutMapper.lockDate(seqUserId, id);
        checkWrite(workoutMapper.update(row));
        workoutExerciseMapper.deleteForUpdate(seqUserId, id);
        insertDetails(id, input);
        invalidationService.changed(seqUserId, input.date(), previous);
    }

    /**
     * 本人の実績を論理削除する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param id
     *     対象の実績ID
     */
    @Transactional
    public void delete(long seqUserId, long id) {
        var previous = workoutMapper.lockDate(seqUserId, id);
        checkWrite(workoutMapper.markDeleted(seqUserId, id));
        invalidationService.changed(seqUserId, previous, null);
    }

    /**
     * 種目を指定した場合は該当する実績に絞り込む。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param exerciseId
     *     運動種目ID
     * @param page
     *     先頭を 0 とするページ番号
     * @return 本人の履歴と次ページの有無
     * @throws WorkoutException
     *     ページ番号が負の場合
     */
    public WorkoutPage history(long seqUserId, Long exerciseId, int page) {
        if (page < 0) {
            throw new WorkoutException("ページ番号が不正です。");
        }
        var rows = workoutMapper.history(seqUserId, exerciseId, (long) page * PAGE_SIZE, PAGE_SIZE + 1);
        return new WorkoutPage(rows.stream().limit(PAGE_SIZE).toList(), rows.size() > PAGE_SIZE);
    }

    /**
     * 編集・再利用できる単位で実績を復元する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param id
     *     対象の実績ID
     * @return 本人の実績
     * @throws WorkoutException
     *     本人の運動記録が見つからない場合
     */
    public WorkoutRecord detail(long seqUserId, long id) {
        var rows = workoutMapper.findLines(seqUserId, id, null, null);
        if (rows.isEmpty()) {
            throw new WorkoutException("運動記録が見つかりません。");
        }
        var first = rows.getFirst();
        var groups = rows.stream().collect(Collectors.groupingBy(WorkoutLine::exerciseNo,
                LinkedHashMap::new, Collectors.toList()));
        var entries = groups.values().stream().map(this::restore).toList();
        return new WorkoutRecord(id, new WorkoutInput(first.date(), first.memo(), entries));
    }

    /**
     * 同期間の運動実績と日別最終計測をまとめる。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param from
     *     初日
     * @param to
     *     末日
     * @return 運動と体組成の分析結果
     * @throws WorkoutException
     *     指定期間が集計対象外の場合
     */
    public WorkoutAnalysis analyze(long seqUserId, LocalDate from, LocalDate to) {
        if (from.getYear() < 1001 || to.isBefore(from) || to.isAfter(DateTimeUtil.getSysDate().toLocalDate())
                || to.toEpochDay() - from.toEpochDay() >= 366) {
            throw new WorkoutException("今日までの366日以内の期間を指定してください。");
        }
        var rows = workoutMapper.findLines(seqUserId, null, from, to);
        var measurements = healthInfoMapper.findDailyMeasurements(seqUserId, from, to.plusDays(1), from, from);
        return WorkoutCalculator.analyze(from, to, rows, measurements);
    }

    /**
     * 参照可能なマスタで全入力を検証する。
     *
     * @param seqUserId
     *     認証済みの利用者ID
     * @param input
     *     入力した実績
     * @return 保存用の親行
     */
    private Workout validate(long seqUserId, WorkoutInput input) {
        var available = exerciseMtMapper.findAvailable(seqUserId).stream()
                .collect(Collectors.toMap(ExerciseDefinition::exerciseId, Function.identity()));
        WorkoutValidator.validate(input, available, DateTimeUtil.getSysDate().toLocalDate());
        return new Workout(seqUserId, input.date(), input.memo());
    }

    /**
     * クライアントに依存せず、種目・セットの順序を1から採番する。
     *
     * @param id
     *     対象の実績ID
     * @param input
     *     入力した実績
     */
    private void insertDetails(long id, WorkoutInput input) {
        int exerciseNo = 0;
        for (var entry : input.exercises()) {
            exerciseNo++;
            checkWrite(workoutExerciseMapper.insert(new WorkoutExercise(id, exerciseNo, entry.exerciseId(),
                    entry.minutes(), entry.distanceKm(), entry.steps(), entry.calories(), entry.calorieSource())));
            if (entry.sets() != null) {
                int setNo = 0;
                for (var set : entry.sets()) {
                    checkWrite(workoutSetMapper.insert(new WorkoutSet(id, exerciseNo, ++setNo,
                            set.weightKg(), set.repetitions(), set.restSeconds())));
                }
            }
        }
    }

    /**
     * 外部結合の未実施セットを取り除いて種目を復元する。
     *
     * @param rows
     *     同じ実施種目のセット順の行
     * @return 実施内容
     */
    private ExerciseInput restore(List<WorkoutLine> rows) {
        var entry = rows.getFirst();
        var sets = rows.stream().filter(row -> row.setNo() != null)
                .map(row -> new SetInput(row.weightKg(), row.repetitions(), row.restSeconds())).toList();
        return new ExerciseInput(entry.exerciseId(), entry.minutes(), entry.distanceKm(), entry.steps(),
                entry.calories(), entry.calorieSource(), sets);
    }

    /**
     * 所有者の不一致・削除済みを区別せず変更を取り消す。
     *
     * @param count
     *     更新件数
     * @throws WorkoutException
     *     期待した行を更新できない場合
     */
    private void checkWrite(int count) {
        if (count != 1) {
            throw new WorkoutException("運動記録を保存できませんでした。履歴を確認してください。");
        }
    }
}
