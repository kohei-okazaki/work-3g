package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.entity.NutrientMt;

/**
 * 現在の成分定義の登録と照合を担う。
 *
 * @version 1.0.0
 */
public interface NutrientMtMapper {

    /**
     * 行を一括登録する。
     *
     * @param rows
     *     登録対象の空でない一覧
     * @return 登録件数
     */
    int insert(@Param("rows") List<NutrientMt> rows);

    /**
     * 取込定義と照合するため全成分を返す。
     *
     * @return 成分定義一覧
     */
    List<NutrientMt> findAll();

    /**
     * 全件洗い替え専用。検証済み原本の登録と同じトランザクションで実行する。
     *
     * @return 削除件数
     */
    int deleteAll();
}
