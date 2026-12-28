package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.FoodMt;

/**
 * 食品の登録と食品番号による照会を担う。
 *
 * @version 1.0.0
 */
public interface FoodMtMapper {

    /**
     * 分析連携用に食品を主キー順で取得する。
     *
     * @return 食品一覧
     */
    List<FoodMt> findAll();

    /**
     * 行を一括登録する。
     *
     * @param rows
     *     登録対象の空でない一覧
     * @return 登録件数
     */
    int insert(@Param("rows") List<FoodMt> rows);

    /**
     * 指定した食品番号の食品を取得する。
     *
     * @param foodNo
     *     先頭ゼロを含む食品番号
     * @return 食品。マスタ未登録の場合や未収録の場合は null
     */
    FoodMt findByFoodNo(@Param("foodNo") String foodNo);

    /**
     * 現在の食品を分類と正規化済みの名称で絞り込む。
     *
     * @param name
     *     文字どおりに検索する部分文字列。指定なしならnull
     * @param category
     *     食品群コード。指定なしならnull
     * @param offset
     *     先頭から読み飛ばす食品数
     * @param limit
     *     後続確認用の1件を含めた件数
     * @return 食品番号昇順の食品
     */
    List<FoodMt> search(@Param("name") String name,
            @Param("category") String category, @Param("offset") long offset, @Param("limit") int limit);

    /**
     * 全件洗い替え専用。検証済み原本の登録と同じトランザクションで実行する。
     *
     * @return 削除件数
     */
    int deleteAll();
}
