package jp.co.ha.db.mapper;

import java.util.List;
import jp.co.ha.db.entity.InquiryTypeMt;
import jp.co.ha.db.entity.InquiryTypeMtExample;

/**
 * 問い合わせ種別マスタの検索を行う。
 *
 * @version 1.0.0
 */
public interface InquiryTypeMtMapper {

    /**
     * 条件に合う行を取得する。
     *
     * @param example
     *     対象行の条件
     * @return 検索結果
     */
    List<InquiryTypeMt> selectByExample(InquiryTypeMtExample example);
}
