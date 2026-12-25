package jp.co.ha.db.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.db.dto.CompositeInquiry;
import jp.co.ha.db.dto.RecentInquiry;
import jp.co.ha.db.entity.InquiryManagement;

/**
 * 問い合わせの件数取得・登録・更新を行う。
 *
 * @version 1.0.0
 */
public interface InquiryManagementMapper {

    /**
     * 全列を指定して登録する。
     *
     * @param row
     *     登録する行
     * @return 登録件数
     */
    int insert(InquiryManagement row);

    /**
     * 主キーで指定した行のうち値が設定された列だけを更新する。
     *
     * @param row
     *     更新後の値
     * @return 更新件数
     */
    int updateByPrimaryKeySelective(InquiryManagement row);

    /**
     * 未削除の問い合わせを数える。IDがnullなら全件を対象とする。
     *
     * @param seqInquiryMngId
     *     問い合わせID
     * @return 該当件数
     */
    long countActive(@Param("seqInquiryMngId") Long seqInquiryMngId);

    /**
     * 指定した状態の未削除の問い合わせを数える。
     *
     * @param statuses
     *     対象ステータス
     * @return 該当件数
     */
    long countActiveByStatuses(@Param("statuses") List<String> statuses);

    /**
     * 未削除の問い合わせを登録日時と管理 ID の降順で取得する。
     *
     * @param limit
     *     最大件数
     * @return ステータス名を含む問い合わせの一覧
     */
    List<RecentInquiry> findRecentActive(@Param("limit") int limit);

    /**
     * 未削除の一覧を関連情報とともに取得する。
     *
     * @param option
     *     検索時の並び順と取得範囲
     * @return 検索結果の一覧
     */
    List<CompositeInquiry> findActiveDetails(@Param("option") SelectOption option);
}
