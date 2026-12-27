package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.db.dto.FavoriteFoodItem;
import jp.co.ha.db.entity.FavoriteFood;

/**
 * よく利用する食品を管理する。
 *
 * @version 1.0.0
 */
public interface FavoriteFoodMapper {

    /**
     * 登録済みの場合は登録時の版と日時を維持する。
     *
     * @param favorite
     *     よく利用する食品
     */
    void register(FavoriteFood favorite);

    /**
     * 本人の登録と現在の選択候補を登録順に取得する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param versionId
     *     食品成分表の版ID
     * @param offset
     *     先頭からの件数
     * @param limit
     *     取得上限
     * @return 取得結果
     */
    List<FavoriteFoodItem> findPage(@Param("seqUserId") long seqUserId, @Param("versionId") long versionId,
            @Param("offset") long offset, @Param("limit") int limit);

    /**
     * 該当する本人の登録だけ解除する。
     *
     * @param seqUserId
     *     認証済みの一般利用者ID
     * @param foodNo
     *     食品番号
     * @return 処理件数
     */
    int delete(@Param("seqUserId") long seqUserId, @Param("foodNo") String foodNo);
}
