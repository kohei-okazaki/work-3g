package jp.co.ha.business.food.service;

import static jp.co.ha.business.food.FoodSelectionException.Reason.INVALID;
import static jp.co.ha.business.food.FoodSelectionException.Reason.STALE_MEAL;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.calculator.MealCalculator;
import jp.co.ha.business.food.dto.FoodCatalog.Food;
import jp.co.ha.business.food.dto.FoodCatalog.Nutrient;
import jp.co.ha.business.food.dto.FoodCatalog.Serving;
import jp.co.ha.business.food.dto.MealRecord;
import jp.co.ha.business.food.dto.MealRecord.Candidate;
import jp.co.ha.business.food.dto.MealRecord.Draft;
import jp.co.ha.business.food.dto.MealRecord.Favorite;
import jp.co.ha.business.food.dto.MealRecord.Favorites;
import jp.co.ha.business.food.dto.MealRecord.History;
import jp.co.ha.business.food.dto.MealRecord.Input;
import jp.co.ha.business.food.dto.MealRecord.Item;
import jp.co.ha.business.food.dto.MealRecord.Saved;
import jp.co.ha.business.food.dto.MealRecord.Selection;
import jp.co.ha.db.dto.FoodVersionInfo;
import jp.co.ha.db.dto.MealItem;
import jp.co.ha.db.entity.FavoriteFood;
import jp.co.ha.db.entity.Meal;
import jp.co.ha.db.entity.MealDetail;
import jp.co.ha.db.entity.MealNutrition;
import jp.co.ha.db.mapper.FavoriteFoodMapper;
import jp.co.ha.db.mapper.FoodPublicationMapper;
import jp.co.ha.db.mapper.FoodVersionMapper;
import jp.co.ha.db.mapper.MealDetailMapper;
import jp.co.ha.db.mapper.MealMapper;
import jp.co.ha.db.mapper.MealNutritionMapper;

/**
 * 本人の食事・よく利用する食品の参照版、所有権と保存単位を管理する。
 *
 * @version 1.0.0
 */
@Service
@Transactional(readOnly = true)
public class MealService {

    /** 1ページの親件数 */
    private static final int PAGE_SIZE = 20;
    /** 記録可能な食事区分 */
    private static final Set<String> TYPES = Set.of("BREAKFAST", "LUNCH", "DINNER", "SNACK");

    /** 食事と更新世代 */
    private final MealMapper mealMapper;
    /** 食品と重量 */
    private final MealDetailMapper mealDetailMapper;
    /** 確定した成分値 */
    private final MealNutritionMapper mealNutritionMapper;
    /** 本人の選択候補 */
    private final FavoriteFoodMapper favoriteFoodMapper;
    /** 公開切替との排他 */
    private final FoodPublicationMapper foodPublicationMapper;
    /** 版ごとの出典 */
    private final FoodVersionMapper foodVersionMapper;
    /** 共通の重量換算 */
    private final FoodReferenceService foodReferenceService;

    /**
     * 食事の保存と照会に必要な処理を受け取る。
     *
     * @param mealMapper
     *     食事の永続化
     * @param mealDetailMapper
     *     明細の永続化
     * @param mealNutritionMapper
     *     保存成分の永続化
     * @param favoriteFoodMapper
     *     よく利用する食品の永続化
     * @param foodPublicationMapper
     *     公開版のロック
     * @param foodVersionMapper
     *     出典の照会
     * @param foodReferenceService
     *     食品の版別照会と重量換算
     */
    MealService(MealMapper mealMapper, MealDetailMapper mealDetailMapper, MealNutritionMapper mealNutritionMapper,
            FavoriteFoodMapper favoriteFoodMapper, FoodPublicationMapper foodPublicationMapper,
            FoodVersionMapper foodVersionMapper, FoodReferenceService foodReferenceService) {
        this.mealMapper = mealMapper;
        this.mealDetailMapper = mealDetailMapper;
        this.mealNutritionMapper = mealNutritionMapper;
        this.favoriteFoodMapper = favoriteFoodMapper;
        this.foodPublicationMapper = foodPublicationMapper;
        this.foodVersionMapper = foodVersionMapper;
        this.foodReferenceService = foodReferenceService;
    }

    /**
     * 本人の食事を日付と区分で絞り、親を確定してから明細を取得する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param from
     *     開始日
     * @param to
     *     終了日
     * @param mealType
     *     区分。全区分ならnull
     * @param page
     *     0始まりのページ番号
     * @return 食事履歴
     */
    public History history(long seqUserId, LocalDate from, LocalDate to, String mealType, int page) {
        require(seqUserId > 0 && page >= 0 && validDate(from) && validDate(to)
                && !to.isBefore(from) && to.isBefore(from.plusDays(366))
                && (mealType == null || TYPES.contains(mealType)));
        var rows = mealMapper.history(seqUserId, from, to, mealType, (long) page * PAGE_SIZE, PAGE_SIZE + 1);
        return new History(load(seqUserId, rows.stream().limit(PAGE_SIZE).toList()), page, rows.size() > PAGE_SIZE);
    }

    /**
     * 本人の未削除の食事を当時の版と値で取得する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param mealId
     *     食事ID
     * @return 食事と全明細
     */
    public MealRecord detail(long seqUserId, long mealId) {
        return load(seqUserId, List.of(owned(seqUserId, mealId))).getFirst();
    }

    /**
     * 表示用に全明細を再照合し、確定前の値を返す。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param mealId
     *     編集時の食事ID。新規ならnull
     * @param revision
     *     編集時の世代。新規ならnull
     * @param input
     *     入力内容
     * @return 食事の確認内容
     */
    public MealRecord preview(long seqUserId, Long mealId, Long revision, Input input) {
        return prepare(seqUserId, mealId, revision, input, false).result();
    }

    /**
     * 再利用を含む新規の食事と全成分を一括登録する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param input
     *     入力内容
     * @return 採番結果
     */
    @Transactional
    public Saved create(long seqUserId, Input input) {
        var plan = prepare(seqUserId, null, null, input, true);
        var meal = new Meal(null, seqUserId, input.date(), input.mealType(), input.memo(), 1);
        written(mealMapper.insert(meal), 1);
        persist(meal, plan);
        return new Saved(meal.getMealId(), 1);
    }

    /**
     * 明細の所属と更新世代を確認し、変更分だけを反映する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param mealId
     *     食事ID
     * @param revision
     *     更新世代
     * @param input
     *     入力内容
     * @return 更新後の世代
     */
    @Transactional
    public Saved update(long seqUserId, long mealId, long revision, Input input) {
        var plan = prepare(seqUserId, mealId, revision, input, true);
        var meal = new Meal(mealId, seqUserId, input.date(), input.mealType(), input.memo(), revision);
        checkRevision(mealMapper.update(meal) == 1);
        persist(meal, plan);
        return new Saved(mealId, revision + 1);
    }

    /**
     * 本人と世代が一致した親を論理削除する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param mealId
     *     食事ID
     * @param revision
     *     更新世代
     */
    @Transactional
    public void delete(long seqUserId, long mealId, long revision) {
        require(revision > 0);
        checkRevision(owned(seqUserId, mealId).getRevision() == revision);
        checkRevision(mealMapper.delete(seqUserId, mealId, revision) == 1);
    }

    /**
     * 元の記録を変更せず、現在の版で再利用の下書きを作る。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param mealId
     *     食事ID
     * @param date
     *     食事日
     * @param mealType
     *     食事区分
     * @return 現行版の候補と廃止分
     */
    public Draft reuse(long seqUserId, long mealId, LocalDate date, String mealType) {
        validateHeader(date, mealType);
        return draft(detail(seqUserId, mealId), date, mealType);
    }

    /**
     * 画面では元の区分を引き継ぎ、比較する新旧の値を同一トランザクションで決める。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param mealId
     *     食事ID
     * @return 当日分の下書き
     */
    public Draft reuseToday(long seqUserId, long mealId) {
        var original = detail(seqUserId, mealId);
        return draft(original, LocalDate.now(ZoneId.of("Asia/Tokyo")), original.mealType());
    }

    /**
     * 登録時の名称と現行版で選択できる食品を取得する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param page
     *     0始まりのページ番号
     * @return 本人の登録一覧
     */
    public Favorites favorites(long seqUserId, int page) {
        require(seqUserId > 0 && page >= 0);
        var version = foodReferenceService.current(null);
        var rows = favoriteFoodMapper.findPage(seqUserId, version.versionId(), (long) page * PAGE_SIZE, PAGE_SIZE + 1);
        var items = rows.stream().limit(PAGE_SIZE).map(row -> {
            Food food = row.foodName() == null ? null : new Food(row.foodNo(), row.foodName(), row.categoryCode(),
                    row.categoryName(), row.cookingState(), row.baseWeightG(), version.versionId());
            return new Favorite(row.foodNo(), row.registeredName(), food != null, food);
        }).toList();
        return new Favorites(version, items, page, rows.size() > PAGE_SIZE);
    }

    /**
     * 選択した版が公開中の食品だけを重複なく登録する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param foodNo
     *     食品番号
     * @param versionId
     *     食品成分表の版ID
     */
    @Transactional
    public void register(long seqUserId, String foodNo, long versionId) {
        require(seqUserId > 0 && validNumber(foodNo) && versionId > 0);
        foodPublicationMapper.lock();
        foodReferenceService.current(versionId);
        require(foodReferenceService.findAtVersion(versionId, foodNo).isPresent());
        favoriteFoodMapper.register(new FavoriteFood(seqUserId, foodNo, versionId));
    }

    /**
     * 廃止後も本人の登録だけを解除する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param foodNo
     *     食品番号
     */
    @Transactional
    public void unregister(long seqUserId, String foodNo) {
        require(seqUserId > 0 && validNumber(foodNo));
        require(favoriteFoodMapper.delete(seqUserId, foodNo) == 1);
    }

    /**
     * 日本時間で食事を記録できる日か判定する。
     *
     * @param date
     *     食事日
     * @return 有効な日付ならtrue
     */
    public static boolean validDate(LocalDate date) {
        return date != null && date.getYear() >= 1001 && !date.isAfter(LocalDate.now(ZoneId.of("Asia/Tokyo")));
    }

    /**
     * 確定前の内容と差分判定用の元明細。
     *
     * @param result
     *     処理結果
     * @param original
     *     元の明細IDと保存値
     * @version 1.0.0
     */
    private record Plan(MealRecord result, Map<Long, Item> original) {
    }

    /**
     * 当時の重量で公開版を換算する。
     *
     * @param original
     *     本人の元の食事
     * @param date
     *     食事日
     * @param mealType
     *     食事区分
     * @return 廃止分を含む下書き
     */
    private Draft draft(MealRecord original, LocalDate date, String mealType) {
        var version = foodReferenceService.current(null);
        var candidates = original.items().stream().map(item -> {
            var food = item.food();
            var current = foodReferenceService.servingAt(version, food.foodNo(), item.weightG());
            return new Candidate(food.foodNo(), item.weightG(), food.versionId(), food.foodName(),
                    item.nutrients().stream().filter(n -> "ENERC_KCAL".equals(n.code())).findFirst().orElse(null),
                    current.isPresent(),
                    current.map(Serving::food).orElse(null), current.map(Serving::nutrients).orElse(List.of()));
        }).toList();
        return new Draft(date, mealType, version, candidates);
    }

    /**
     * 全明細を検証し、編集対象外の明細IDや食品の差し替えを拒否する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param mealId
     *     元の食事ID。新規ならnull
     * @param revision
     *     元の更新世代。新規ならnull
     * @param input
     *     入力内容
     * @param writing
     *     保存時は公開切替を待たせる
     * @return 確認済みの保存内容
     * @throws FoodSelectionException
     *     更新世代や明細が不正な場合
     */
    private Plan prepare(long seqUserId, Long mealId, Long revision, Input input, boolean writing) {
        validateHeader(input.date(), input.mealType());
        String memo = input.memo();
        require(seqUserId > 0 && (memo == null || memo.codePointCount(0, memo.length()) <= 500)
                && !input.items().isEmpty() && input.items().size() <= 30);
        // MySQLの一貫性読み取りを開始する前に公開管理行を確保する。
        if (writing && input.items().stream().anyMatch(item -> item.detailId() == null)) {
            foodPublicationMapper.lock();
        }
        Map<Long, Item> original = Map.of();
        if (mealId != null) {
            if (revision == null || revision <= 0) {
                throw new FoodSelectionException(INVALID);
            }
            var previous = detail(seqUserId, mealId);
            checkRevision(previous.revision() == revision);
            original = previous.items().stream().collect(Collectors.toMap(Item::detailId, Function.identity()));
        }
        var seen = new HashSet<Long>();
        var items = new ArrayList<Item>();
        for (var selection : input.items()) {
            require(validNumber(selection.foodNo()) && selection.versionId() != null && selection.versionId() > 0
                    && FoodReferenceService.validWeight(selection.weightG()));
            if (selection.detailId() == null) {
                var serving = foodReferenceService.serving(selection.foodNo(), selection.versionId(), selection.weightG());
                items.add(new Item(null, serving.food(), serving.weightG(), serving.nutrients()));
            } else {
                require(seen.add(selection.detailId()));
                items.add(retained(original.get(selection.detailId()), selection));
            }
        }
        var meal = new Meal(mealId, seqUserId, input.date(), input.mealType(), memo, revision == null ? 0 : revision);
        return new Plan(recordOf(meal, items, new HashMap<>()), original);
    }

    /**
     * 同じ重量なら保存値を返し、変更時だけ当時の版で再換算する。
     *
     * @param previous
     *     本人の食事内で一致した明細
     * @param selection
     *     今回の入力
     * @return 確認済みの明細
     * @throws FoodSelectionException
     *     元の明細と食品番号または参照版が一致しない場合
     */
    private Item retained(Item previous, Selection selection) {
        if (previous == null || !previous.food().foodNo().equals(selection.foodNo())
                || previous.food().versionId() != selection.versionId()) {
            throw new FoodSelectionException(INVALID);
        }
        if (previous.weightG().compareTo(selection.weightG()) == 0) {
            return previous;
        }
        var version = foodVersionMapper.findReleased(selection.versionId());
        var serving = foodReferenceService.servingAt(version, selection.foodNo(), selection.weightG())
                .orElseThrow(() -> new FoodSelectionException(INVALID));
        return new Item(selection.detailId(), previous.food(), selection.weightG(), serving.nutrients());
    }

    /**
     * 確定した親の下で除去・並べ替え・重量変更と追加を反映する。
     *
     * @param meal
     *     食事
     * @param plan
     *     照合済みの内容
     */
    private void persist(Meal meal, Plan plan) {
        var removed = new HashSet<>(plan.original().keySet());
        int position = 0;
        for (var item : plan.result().items()) {
            var food = item.food();
            var row = new MealDetail(item.detailId(), meal.getMealId(), ++position, food.versionId(),
                    food.foodNo(), food.foodName(), food.cookingState(), item.weightG());
            if (item.detailId() == null) {
                written(mealDetailMapper.insert(row), 1);
            } else {
                removed.remove(item.detailId());
                written(mealDetailMapper.update(meal.getSeqUserId(), row), 1);
                var before = plan.original().get(item.detailId());
                if (before.weightG().compareTo(item.weightG()) == 0) {
                    continue;
                }
                written(mealNutritionMapper.delete(meal.getSeqUserId(), meal.getMealId(), item.detailId()),
                        before.nutrients().size());
            }
            var rows = new ArrayList<MealNutrition>();
            for (var n : item.nutrients()) {
                rows.add(new MealNutrition(meal.getMealId(), row.getDetailId(), n.code(), n.name(), n.unit(),
                        n.scale(), rows.size() + 1, n.value(), n.status(), n.noteMark(), n.energyUsed()));
            }
            written(mealNutritionMapper.insert(rows), rows.size());
        }
        for (long id : removed) {
            written(mealDetailMapper.delete(meal.getSeqUserId(), meal.getMealId(), id), 1);
        }
    }

    /**
     * 存在しない食事と別の所有者を区別せずに拒否する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param mealId
     *     食事ID
     * @return 本人の食事
     */
    private Meal owned(long seqUserId, long mealId) {
        require(seqUserId > 0 && mealId > 0);
        var meal = mealMapper.find(seqUserId, mealId);
        require(meal != null);
        return meal;
    }

    /**
     * 親の順序を維持して明細・保存成分を一括で復元する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param meals
     *     本人の食事
     * @return 食事ごとの保存内容
     */
    private List<MealRecord> load(long seqUserId, List<Meal> meals) {
        if (meals.isEmpty()) {
            return List.of();
        }
        var ids = meals.stream().map(Meal::getMealId).toList();
        var details = mealDetailMapper.findItems(seqUserId, ids).stream().collect(Collectors.groupingBy(MealItem::mealId));
        var nutrients = mealNutritionMapper.findValues(seqUserId, ids).stream()
                .collect(Collectors.groupingBy(MealNutrition::detailId, Collectors.mapping(n -> new Nutrient(
                        n.code(), n.name(), n.unit(), n.scale(), n.value(), n.status(), n.noteMark(), n.energyUsed()),
                        Collectors.toList())));
        var versions = new HashMap<Long, FoodVersionInfo>();
        return meals.stream().map(meal -> {
            var items = details.get(meal.getMealId()).stream().map(row -> new Item(row.detailId(),
                    new Food(row.foodNo(), row.foodName(), row.categoryCode(), row.categoryName(), row.cookingState(),
                            row.baseWeightG(), row.versionId()), row.weightG(), nutrients.get(row.detailId()))).toList();
            return recordOf(meal, items, versions);
        }).toList();
    }

    /**
     * 保存値から合計し、登場順に版の出典をまとめる。
     *
     * @param meal
     *     食事
     * @param items
     *     入力順の明細
     * @param versions
     *     ページ内の出典
     * @return 明細と合計を含む食事
     */
    private MealRecord recordOf(Meal meal, List<Item> items, Map<Long, FoodVersionInfo> versions) {
        var sources = items.stream().map(item -> item.food().versionId()).distinct()
                .map(id -> versions.computeIfAbsent(id, foodVersionMapper::findReleased)).toList();
        return new MealRecord(meal.getMealId(), meal.getRevision(), meal.getDate(), meal.getMealType(), meal.getMemo(),
                items, MealCalculator.totals(items), sources);
    }

    /**
     * 日付と区分を検証する。
     *
     * @param date
     *     食事日
     * @param mealType
     *     食事区分
     */
    private void validateHeader(LocalDate date, String mealType) {
        require(validDate(date) && mealType != null && TYPES.contains(mealType));
    }

    /**
     * 先頭ゼロを含む食品番号の形式を確認する。
     *
     * @param foodNo
     *     食品番号
     * @return 形式が正しければtrue
     */
    private boolean validNumber(String foodNo) {
        return foodNo != null && foodNo.matches("[0-9]{5}");
    }

    /**
     * 処理件数が不足したときは食事全体をロールバックさせる。
     *
     * @param actual
     *     反映件数
     * @param expected
     *     予定件数
     * @throws IllegalStateException
     *     書込件数が期待と異なる場合
     */
    private void written(int actual, int expected) {
        if (actual != expected) {
            throw new IllegalStateException("食事の保存件数が一致しません");
        }
    }

    /**
     * 本人の編集競合だけを再取得対象にする。
     *
     * @param matches
     *     世代の一致
     * @throws FoodSelectionException
     *     他の操作で世代が進んだ場合
     */
    private void checkRevision(boolean matches) {
        if (!matches) {
            throw new FoodSelectionException(STALE_MEAL);
        }
    }

    /**
     * 入力や所有者の不一致を記録内容を含めずに通知する。
     *
     * @param valid
     *     検証結果
     * @throws FoodSelectionException
     *     入力または所属が不正な場合
     */
    private void require(boolean valid) {
        if (!valid) {
            throw new FoodSelectionException(INVALID);
        }
    }
}
