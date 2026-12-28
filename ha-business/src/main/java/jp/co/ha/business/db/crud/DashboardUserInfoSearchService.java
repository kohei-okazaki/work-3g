package jp.co.ha.business.db.crud;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jp.co.ha.common.crypt.Crypter;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.db.annotation.Select;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.dto.CompositeMonthlyRegData;
import jp.co.ha.db.dto.CompositeUser;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.mapper.DashboardUserInfoMapper;

/**
 * ダッシュボード利用者の検索と集計を行い、メールアドレスは暗号化して照合する。
 *
 * @version 1.0.0
 */
@Service
public class DashboardUserInfoSearchService {

    /** メールアドレスを検索条件に設定する際に使うAES暗号化処理 */
    private final Crypter crypter;
    /** ユーザ情報Mapper */
    private final DashboardUserInfoMapper dashboardUserInfoMapper;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param crypter
     *     メールアドレスを検索条件に設定する際に使うAES暗号化処理
     * @param dashboardUserInfoMapper
     *     ユーザ情報Mapper
     */
    DashboardUserInfoSearchService(@Qualifier("aesCrypter") Crypter crypter,
            DashboardUserInfoMapper dashboardUserInfoMapper) {
        this.crypter = crypter;
        this.dashboardUserInfoMapper = dashboardUserInfoMapper;
    }

    /**
     * ユーザIDからユーザ情報を検索する
     *
     * @param seqUserId
     *     ユーザID
     * @return ユーザ情報
     */
    @Select
    @Transactional(readOnly = true)
    public Optional<DashboardUserInfo> findById(Long seqUserId) {
        if (seqUserId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(dashboardUserInfoMapper.findActiveById(seqUserId));
    }

    /**
     * 指定したユーザIDからAPIを利用可能なユーザ情報を検索する<br>
     * 未削除かつパスワード有効期限がシステム日付以降のユーザを対象とする
     *
     * @param seqUserId
     *     ユーザID
     * @return APIを利用可能なユーザ情報
     */
    @Select
    @Transactional(readOnly = true)
    public Optional<DashboardUserInfo> findApiUsableById(Long seqUserId) {
        return Optional.ofNullable(dashboardUserInfoMapper.findApiUsableById(seqUserId,
                DateTimeUtil.getSysDate().toLocalDate()));
    }

    /**
     * 未削除の利用者をファイル出力設定、健康目標と一緒に取得する。
     *
     * @param seqUserId
     *     ユーザID
     * @return 設定を含む利用者情報。該当する利用者がいなければ空
     */
    @Select
    @Transactional(readOnly = true)
    public Optional<CompositeUser> findWithSettingsById(Long seqUserId) {
        return Optional.ofNullable(dashboardUserInfoMapper.findActiveDetail(seqUserId));
    }

    /**
     * メールアドレスからユーザ情報を検索する
     *
     * @param mailAddress
     *     メールアドレス
     * @return ユーザ情報
     */
    @Select
    @Transactional(readOnly = true)
    public Optional<DashboardUserInfo> findByMailAddress(String mailAddress) {
        return Optional.ofNullable(dashboardUserInfoMapper.findActiveByMailAddress(crypter.encrypt(mailAddress)));
    }

    /**
     * 指定したメールアドレスを未削除の利用者が使っているか確認する。
     *
     * @param mailAddress
     *     メールアドレス
     * @return 使用中の場合はtrue
     */
    @Select
    @Transactional(readOnly = true)
    public boolean existsByMailAddress(String mailAddress) {
        return dashboardUserInfoMapper.countActiveByMailAddress(crypter.encrypt(mailAddress)) > 0;
    }

    /**
     * ユーザ情報と健康情報ファイル設定の複合Entityのリストを検索する
     *
     * @param selectOption
     *     並び順や取得件数を指定する検索オプション
     * @return ユーザ情報と健康情報ファイル設定の複合Entityのリスト
     */
    @Select
    @Transactional(readOnly = true)
    public List<CompositeUser> findAll(SelectOption selectOption) {
        return dashboardUserInfoMapper.findActiveDetails(selectOption);
    }

    /**
     * 対象月のダッシュボード利用者の登録件数を日別に集計する。
     *
     * @param from
     *     登録日時(開始)
     * @param to
     *     登録日時(終了)
     * @return 日別登録件数
     */
    @Select
    @Transactional(readOnly = true)
    public List<CompositeMonthlyRegData> findMonthly(LocalDateTime from,
            LocalDateTime to) {
        return dashboardUserInfoMapper.selectUserByRegDate(from, to);
    }

    /**
     * 指定されたユーザIDと一致するユーザ情報の件数を返す
     *
     * @param seqUserId
     *     ユーザID
     * @return ユーザ情報の件数
     */
    @Select
    @Transactional(readOnly = true)
    public long countBySeqUserId(Long seqUserId) {
        return dashboardUserInfoMapper.countActive(seqUserId);
    }

}
