package jp.co.ha.db.mapper;

import java.util.List;
import jp.co.ha.db.entity.InquiryStatusMt;
import jp.co.ha.db.entity.InquiryStatusMtExample;

/**
 * 問い合わせステータスマスタの検索を行う。
 *
 * @version 1.0.0
 */
public interface InquiryStatusMtMapper {

    /**
     * 条件に合う行を取得する。
     *
     * @param example
     *     対象行の条件
     * @return 検索結果
     */
    List<InquiryStatusMt> selectByExample(InquiryStatusMtExample example);
}
