package jp.co.ha.business.db.crud;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.db.condition.CompositeHealthInfoKey;
import jp.co.ha.db.condition.HealthInfoCountCondition;
import jp.co.ha.db.condition.HealthInfoPeriodCondition;
import jp.co.ha.db.dto.CompositeHealthInfo;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.mapper.HealthInfoMapper;

/**
 * 健康情報検索サービス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoSearchService {

    /** 健康情報Mapper */
    private final HealthInfoMapper mapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param mapper
     *     健康情報Mapper
     */
    HealthInfoSearchService(HealthInfoMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * 指定されたユーザIDと指定された健康情報作成日時の期間内の健康情報を検索する
     *
     * @param seqUserId
     *     ユーザID(nullを指定した場合、ユーザIDをwhere句に含めない)
     * @param fromHealthInfoRegDate
     *     健康情報作成日時(開始)
     * @param toHealthInfoRegDate
     *     健康情報作成日時(終了)
     * @param selectOption
     *     並び順や取得件数を指定する検索オプション
     * @return 健康情報リスト
     */
    @Select
    @Transactional(readOnly = true)
    public List<HealthInfo> findBySeqUserIdBetweenHealthInfoRegDate(Long seqUserId,
            LocalDateTime fromHealthInfoRegDate, LocalDateTime toHealthInfoRegDate,
            SelectOption selectOption) {
        if (fromHealthInfoRegDate == null || toHealthInfoRegDate == null) {
            return List.of();
        }
        var period = new HealthInfoPeriodCondition(seqUserId, fromHealthInfoRegDate, toHealthInfoRegDate);
        return mapper.findActiveInPeriod(period, selectOption);
    }

    /**
     * 指定されたユーザIDと指定された健康情報作成日時の期間内の健康情報リストの件数を返す
     *
     * @param seqUserId
     *     ユーザID
     * @param fromHealthInfoRegDate
     *     健康情報作成日時(開始)
     * @param toHealthInfoRegDate
     *     健康情報作成日時(終了)
     * @return 健康情報リストの件数
     */
    @Select
    @Transactional(readOnly = true)
    public long countBySeqUserIdBetweenHealthInfoRegDate(Long seqUserId,
            LocalDateTime fromHealthInfoRegDate, LocalDateTime toHealthInfoRegDate) {
        if (fromHealthInfoRegDate == null || toHealthInfoRegDate == null) {
            return 0L;
        }
        return mapper.countActiveInPeriod(
                new HealthInfoPeriodCondition(seqUserId, fromHealthInfoRegDate, toHealthInfoRegDate));
    }

    /**
     * 指定された健康情報IDとユーザIDと一致する健康情報を検索する
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param seqUserId
     *     ユーザID
     * @return 健康情報リスト
     */
    @Select
    @Transactional(readOnly = true)
    public List<HealthInfo> findByHealthInfoIdAndSeqUserId(Long seqHealthInfoId,
            Long seqUserId) {
        return mapper.findActiveByIdAndUser(seqHealthInfoId, seqUserId);
    }

    /**
     * 指定された健康情報IDとユーザIDと一致する健康情報の件数を返す
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param seqUserId
     *     ユーザID
     * @return 健康情報リストの件数
     */
    @Select
    @Transactional(readOnly = true)
    public long countByHealthInfoIdAndSeqUserId(Long seqHealthInfoId,
            Long seqUserId) {
        return mapper.countActive(new HealthInfoCountCondition(seqHealthInfoId, seqUserId));
    }

    /**
     * 指定されたユーザIDで健康情報を検索する<br>
     * 以下の検索オプションを実行する
     * <ul>
     * <li>ソート処理</li>
     * <li>検索上限</li>
     * </ul>
     *
     * @param seqUserId
     *     ユーザID
     * @param selectOption
     *     並び順や取得件数を指定する検索オプション
     * @return 健康情報リスト
     */
    @Select
    @Transactional(readOnly = true)
    public List<HealthInfo> findBySeqUserId(Long seqUserId,
            SelectOption selectOption) {
        return mapper.findActiveBySeqUserId(seqUserId, selectOption);
    }

    /**
     * 指定されたユーザの削除されていない健康情報を健康情報ID降順で1件検索する
     *
     * @param seqUserId
     *     ユーザID
     * @return 前回の健康情報。該当しない場合は空
     */
    @Select
    @Transactional(readOnly = true)
    public Optional<HealthInfo> findLatestBySeqUserId(Long seqUserId) {
        return Optional.ofNullable(mapper.findLatestActiveBySeqUserId(seqUserId));
    }

    /**
     * 指定された健康情報IDとユーザIDより健康情報とBMI範囲マスタの複合Entityを検索する
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param seqUserId
     *     ユーザID
     * @return 健康情報とBMI範囲マスタの複合Entity
     */
    @Select
    @Transactional(readOnly = true)
    public CompositeHealthInfo findHealthInfoDetail(Long seqHealthInfoId,
            Long seqUserId) {

        if (seqHealthInfoId == null || seqUserId == null) {
            return null;
        }
        return mapper.findActiveDetail(new CompositeHealthInfoKey(seqHealthInfoId, seqUserId));
    }

    /**
     * 健康情報とBMI範囲マスタの複合Entityを検索する
     *
     * @param selectOption
     *     検索オプション
     * @return 健康情報とBMI範囲マスタの複合Entityリスト
     */
    @Select
    @Transactional(readOnly = true)
    public List<CompositeHealthInfo> findHealthInfoDetailList(SelectOption selectOption) {
        return mapper.findActiveDetails(selectOption);
    }

    /**
     * 対象月の健康情報の登録件数を日別に集計する。
     *
     * @param from
     *     健康情報作成日時(from)
     * @param to
     *     健康情報作成日時(to)
     * @return 日別登録件数
     */
    @Select
    @Transactional(readOnly = true)
    public List<CompositeMonthlyRegData> findMonthly(LocalDateTime from,
            LocalDateTime to) {
        return mapper.selectDailyHealthInfoCounts(from, to);
    }

    /**
     * 指定したユーザの有効な健康情報から、健康情報IDが上限より小さいレコードを検索する。
     *
     * @param seqHealthInfoId
     *     検索対象に含めない健康情報IDの上限
     * @param seqUserId
     *     検索対象のユーザID
     * @param selectOption
     *     並び順や取得件数を指定する検索オプション
     * @return 検索結果の先頭レコード。該当する健康情報がない場合は {@code null}
     */
    @Select
    @Transactional(readOnly = true)
    public HealthInfo findBySeqUserIdAndLowerSeqHealthInfoId(Long seqHealthInfoId,
            Long seqUserId, SelectOption selectOption) {
        return mapper.findPreviousActiveBySeqUserId(seqHealthInfoId, seqUserId, selectOption).stream()
                .findFirst().orElse(null);
    }

}
