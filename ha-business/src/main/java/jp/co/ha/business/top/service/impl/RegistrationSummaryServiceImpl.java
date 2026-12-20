package jp.co.ha.business.top.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.db.crud.UserSearchService;
import jp.co.ha.business.top.service.RegistrationSummaryService;
import jp.co.ha.db.dto.CompositeMonthlyRegData;

/**
 * 利用者と健康情報の登録件数集計の実装。
 *
 * @version 1.0.0
 */
@Service
public class RegistrationSummaryServiceImpl implements RegistrationSummaryService {

    /** トップ画面に表示するアプリ利用者の月別集計を取得するサービス */
    private final UserSearchService userSearchService;
    /** トップ画面に表示する健康情報の登録件数を月ごとに取得するサービス */
    private final HealthInfoSearchService healthInfoSearchService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param userSearchService
     *     トップ画面に表示するアプリ利用者の月別集計を取得するサービス
     * @param healthInfoSearchService
     *     トップ画面に表示する健康情報の登録件数を月ごとに取得するサービス
     */
    public RegistrationSummaryServiceImpl(UserSearchService userSearchService,
            HealthInfoSearchService healthInfoSearchService) {
        this.userSearchService = userSearchService;
        this.healthInfoSearchService = healthInfoSearchService;
    }

    @Override
    public List<CompositeMonthlyRegData> accounts(LocalDateTime from, LocalDateTime to) {
        return userSearchService.findMonthly(from, to);
    }

    @Override
    public List<CompositeMonthlyRegData> records(LocalDateTime from, LocalDateTime to) {
        return healthInfoSearchService.findMonthly(from, to);
    }
}
