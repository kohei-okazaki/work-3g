package jp.co.ha.business.healthinfo.service;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.HealthInfoFileSettingSearchService;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.dto.HealthInfoReferenceDto;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.type.CommonFlag;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.dto.CompositeHealthInfo;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;

/**
 * 本人の健康情報の照会、件数と出力対象の確認。
 *
 * @version 1.0.0
 */
@Service
public class HealthHistoryService {

    /** 健康情報検索 */
    private final HealthInfoSearchService healthInfoSearchService;
    /** ユーザの健康情報ファイル設定 */
    private final HealthInfoFileSettingSearchService healthInfoFileSettingSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthInfoSearchService
     *     健康情報検索
     * @param healthInfoFileSettingSearchService
     *     ユーザの健康情報ファイル設定
     */
    public HealthHistoryService(HealthInfoSearchService healthInfoSearchService,
            HealthInfoFileSettingSearchService healthInfoFileSettingSearchService) {
        this.healthInfoSearchService = healthInfoSearchService;
        this.healthInfoFileSettingSearchService = healthInfoFileSettingSearchService;
    }

    /**
     * 前回の登録を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 最新の健康情報
     */
    public Optional<HealthInfo> latest(Long seqUserId) {
        return healthInfoSearchService.findLatestBySeqUserId(seqUserId);
    }

    /**
     * ユーザの健康情報ファイル設定を取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 健康情報ファイル設定
     */
    public HealthInfoFileSetting settings(Long seqUserId) {
        return healthInfoFileSettingSearchService.findById(seqUserId).get();
    }

    /**
     * 健康情報IDと所有者のユーザIDを指定して健康情報を取得する。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param seqUserId
     *     ユーザID
     * @return 該当する健康情報
     */
    public CompositeHealthInfo detail(Long seqHealthInfoId, Long seqUserId) {
        return healthInfoSearchService.findHealthInfoDetail(seqHealthInfoId, seqUserId);
    }

    /**
     * 本人が登録した出力対象を検証する。
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param seqUserId
     *     ユーザID
     * @return 出力対象
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public List<HealthInfo> forDownload(Long seqHealthInfoId, Long seqUserId) throws BaseException {
        List<HealthInfo> healthInfoList = healthInfoSearchService
                .findByHealthInfoIdAndSeqUserId(seqHealthInfoId, seqUserId);
        if (CollectionUtil.isEmpty(healthInfoList)) {
            throw new BusinessException(ILLEGAL_ACCESS_ERROR, "session情報が不正です");
        }
        return healthInfoList;
    }

    /**
     * 健康情報IDまたは健康情報作成日時の範囲で本人の健康情報を検索する。
     *
     * @param searchCriteria
     *     検索条件
     * @param seqUserId
     *     ユーザID
     * @param selectOption
     *     並び順と取得範囲
     * @return 照会結果
     */
    public List<HealthInfo> find(HealthInfoReferenceDto searchCriteria, Long seqUserId, SelectOption selectOption) {
        if (searchCriteria.getSeqHealthInfoId() != null) {
            return healthInfoSearchService
                    .findByHealthInfoIdAndSeqUserId(searchCriteria.getSeqHealthInfoId(), seqUserId);
        }
        return healthInfoSearchService.findBySeqUserIdBetweenHealthInfoRegDate(seqUserId,
                DateTimeUtil.getStartDay(searchCriteria.getFromHealthInfoRegDate()),
                end(searchCriteria), selectOption);
    }

    /**
     * 一覧と同じ健康情報ID・健康情報作成日時の条件で集計する。
     *
     * @param searchCriteria
     *     検索条件
     * @param seqUserId
     *     ユーザID
     * @return 本人の登録件数
     */
    public long count(HealthInfoReferenceDto searchCriteria, Long seqUserId) {
        if (searchCriteria.getSeqHealthInfoId() != null) {
            return healthInfoSearchService
                    .countByHealthInfoIdAndSeqUserId(searchCriteria.getSeqHealthInfoId(), seqUserId);
        }
        return healthInfoSearchService.countBySeqUserIdBetweenHealthInfoRegDate(seqUserId,
                DateTimeUtil.getStartDay(searchCriteria.getFromHealthInfoRegDate()), end(searchCriteria));
    }

    /**
     * 単日指定では開始日の終端を使用する。
     *
     * @param searchCriteria
     *     検索条件
     * @return 検索期間の終端
     */
    private LocalDateTime end(HealthInfoReferenceDto searchCriteria) {
        LocalDate end = CommonFlag.TRUE.is(searchCriteria.getHealthInfoRegDateSelectFlag())
                ? searchCriteria.getFromHealthInfoRegDate() : searchCriteria.getToHealthInfoRegDate();
        return DateTimeUtil.getEndDay(end);
    }
}
