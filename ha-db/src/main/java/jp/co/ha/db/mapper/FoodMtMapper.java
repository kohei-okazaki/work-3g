package jp.co.ha.db.mapper;

import java.util.List;

import jp.co.ha.db.dto.FoodComparison;
import jp.co.ha.db.entity.FoodMt;

import org.apache.ibatis.annotations.Param;

/**
 * 食品の登録と公開済みの食品番号による照会を担う。
 *
 * @version 1.0.0
 */
public interface FoodMtMapper {

    /**
     * 分析連携用に同じ版の食品を主キー順で取得する。
     *
     * @param versionId
     *     成分表版ID
     * @return 指定した版の食品一覧
     */
    List<FoodMt> findByVersion(@Param("versionId") Long versionId);

    /**
     * 未公開版の行を一括登録する。
     *
     * @param rows
     *     登録対象の空でない一覧
     * @return 登録件数
     */
    int insert(@Param("rows") List<FoodMt> rows);

    /**
     * 未公開版の食品を旧版と突合し、食品別成分を含めて同一の食品を数える。
     *
     * @param currentId
     *     登録済みの未公開版ID
     * @param previousId
     *     比較元の公開版ID
     * @return 食品番号単位の突合結果
     */
    FoodComparison compare(@Param("currentId") Long currentId, @Param("previousId") Long previousId);

    /**
     * 指定版に収録された食品を取得する。
     *
     * @param versionId
     *     成分表版ID
     * @param foodNo
     *     先頭ゼロを含む食品番号
     * @return 食品。公開実績がない場合や未収録の場合は null
     */
    FoodMt findReleased(@Param("versionId") Long versionId, @Param("foodNo") String foodNo);

    /**
     * 公開先で確定した版を分類と正規化済みの名称で絞り込む。
     *
     * @param versionId
     *     公開版ID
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
    List<FoodMt> search(@Param("versionId") long versionId, @Param("name") String name,
            @Param("category") String category, @Param("offset") long offset, @Param("limit") int limit);
}
