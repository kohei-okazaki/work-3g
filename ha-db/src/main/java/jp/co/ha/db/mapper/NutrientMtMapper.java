package jp.co.ha.db.mapper;

import java.util.List;

import jp.co.ha.db.entity.NutrientMt;

import org.apache.ibatis.annotations.Param;

/**
 * 版に収録する成分定義の登録と照合を担う。
 *
 * @version 1.0.0
 */
public interface NutrientMtMapper {

    /**
     * 未公開版の行を一括登録する。
     *
     * @param rows
     *     登録対象の空でない一覧
     * @return 登録件数
     */
    int insert(@Param("rows") List<NutrientMt> rows);

    /**
     * 取込定義と照合するため版内の全成分を返す。
     *
     * @param versionId
     *     成分表版ID
     * @return 成分定義一覧
     */
    List<NutrientMt> findByVersion(@Param("versionId") Long versionId);
}
