package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.entity.InquiryTypeMt;

/**
 * 問い合わせ種別マスタの検索を行う。
 *
 * @version 1.0.0
 */
public interface InquiryTypeMtMapper {

    /**
     * 未削除の問い合わせ種別を取得する。
     *
     * @param option
     *     検索時の並び順と取得範囲
     * @return 検索結果の一覧
     */
    List<InquiryTypeMt> findActive(@Param("option") SelectOption option);
}
