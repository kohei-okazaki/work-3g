package jp.co.ha.business.api.healthinfoapp.service.impl;

import static jp.co.ha.common.exception.CommonErrorCode.DB_NO_DATA;

import java.math.BigDecimal;

import org.springframework.stereotype.Service;

import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.api.healthinfoapp.service.CommonService;
import jp.co.ha.business.api.healthinfoapp.service.HealthInfoRegistService;
import jp.co.ha.business.api.node.request.BasicHealthInfoCalcApiRequest;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse.BasicHealthInfo;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.component.BasicHealthInfoCalcApiComponent;
import jp.co.ha.business.component.UserComponent;
import jp.co.ha.business.db.crud.create.HealthInfoCreateService;
import jp.co.ha.business.db.crud.read.BmiRangeMtSearchService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.HealthInfo;

/**
 * 健康情報登録APIで受け付けた身長・体重を基に基礎健康情報を計算し、登録結果を返す。
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoRegistServiceImpl extends CommonService
        implements HealthInfoRegistService {

    /** 入力と計算結果を健康情報として保存するサービス */
    private final HealthInfoCreateService healthInfoCreateService;
    /** 計算したBMIの区分を健康情報に設定するための参照サービス */
    private final BmiRangeMtSearchService bmiRangeMtSearchService;
    /** 登録処理から起動する計算APIのログに使うトランザクションIDを採番するコンポーネント */
    private final ApiLogComponent apiLogComponent;
    /** 登録対象の身長・体重からBMIと標準体重を計算するAPIの呼び出しを担う処理 */
    private final BasicHealthInfoCalcApiComponent basicHealthInfoCalcApiComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param userComponent
     *     API利用が有効なアカウントの検索に使用するコンポーネント
     * @param healthInfoCreateService
     *     入力と計算結果を健康情報として保存するサービス
     * @param bmiRangeMtSearchService
     *     計算したBMIの区分を健康情報に設定するための参照サービス
     * @param apiLogComponent
     *     登録処理から起動する計算APIのログに使うトランザクションIDを採番するコンポーネント
     * @param basicHealthInfoCalcApiComponent
     *     登録対象の身長・体重からBMIと標準体重を計算するAPIの呼び出しを担う処理
     */
    public HealthInfoRegistServiceImpl(UserComponent userComponent,
            HealthInfoCreateService healthInfoCreateService,
            BmiRangeMtSearchService bmiRangeMtSearchService, ApiLogComponent apiLogComponent,
            BasicHealthInfoCalcApiComponent basicHealthInfoCalcApiComponent) {
        super(userComponent);
        this.healthInfoCreateService = healthInfoCreateService;
        this.bmiRangeMtSearchService = bmiRangeMtSearchService;
        this.apiLogComponent = apiLogComponent;
        this.basicHealthInfoCalcApiComponent = basicHealthInfoCalcApiComponent;
    }

    @Override
    public void checkRequest(HealthInfoRegistApiRequest request) throws BaseException {

        // API利用判定
        checkApiUse(request);
    }

    @Override
    public void execute(HealthInfoRegistApiRequest request,
            HealthInfoRegistApiResponse response) throws BaseException {

        if (request.getTransactionId() == null) {
            // API通信ログ.トランザクションIDを採番
            request.setTransactionId(apiLogComponent.transactionId());
        }

        BasicHealthInfoCalcApiRequest basicHealthInfoCalcRequest = new BasicHealthInfoCalcApiRequest();
        BeanUtil.copy(request, basicHealthInfoCalcRequest);

        // 基礎健康情報計算API実施
        BasicHealthInfoCalcApiResponse basicHealthInfoCalcResponse = basicHealthInfoCalcApiComponent
                .callBasicHealthInfoCalcApi(basicHealthInfoCalcRequest,
                        request.getTransactionId());

        // リクエストをEntityに変換
        HealthInfo entity = toEntity(request,
                basicHealthInfoCalcResponse.getBasicHealthInfo());

        // Entityの登録処理を行う
        healthInfoCreateService.create(entity);

        HealthInfoRegistApiResponse.Account account = new HealthInfoRegistApiResponse.Account();
        account.setSeqUserId(request.getSeqUserId());
        response.setAccount(account);

        HealthInfoRegistApiResponse.HealthInfo healthInfo = new HealthInfoRegistApiResponse.HealthInfo();
        BeanUtil.copy(entity, healthInfo);
        response.setHealthInfo(healthInfo);

    }

    /**
     * 指定した健康情報登録APIリクエスト情報を健康情報Entityに変換する
     *
     * @param request
     *     健康情報登録APIリクエスト情報
     * @param basicHealthInfo
     *     基礎健康情報計算APIレスポンス
     * @return 健康情報Entity
     * @throws BaseException
     *     計算結果のBMIに該当する区分がマスタに存在しない場合
     */
    private HealthInfo toEntity(HealthInfoRegistApiRequest request,
            BasicHealthInfo basicHealthInfo) throws BaseException {

        Long seqUserId = request.getSeqUserId();
        BigDecimal bmi = basicHealthInfo.getBmi();

        BmiRangeMt bmiRangeMt = bmiRangeMtSearchService.findAll().stream()
                .filter(e -> e.getRangeMin().intValue() <= bmi.intValue()
                        && bmi.intValue() < e.getRangeMax().intValue())
                .findFirst()
                .orElseThrow(() -> new BusinessException(DB_NO_DATA,
                        "BMI範囲マスタが取得失敗しました。BMI範囲マスタを確認してください"));

        HealthInfo entity = new HealthInfo();
        BeanUtil.copy(request, entity);
        entity.setSeqUserId(seqUserId);
        entity.setBmi(bmi);
        entity.setStandardWeight(basicHealthInfo.getStandardWeight());
        entity.setSeqBmiRangeMtId(bmiRangeMt.getSeqBmiRangeMtId());
        entity.setHealthInfoRegDate(DateTimeUtil.getSysDate());
        entity.setDeleteFlag(false);

        return entity;

    }

}
