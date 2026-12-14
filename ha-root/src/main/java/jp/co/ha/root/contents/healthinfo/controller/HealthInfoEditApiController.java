package jp.co.ha.root.contents.healthinfo.controller;

import static jp.co.ha.common.exception.CommonErrorCode.DB_NO_DATA;

import java.math.BigDecimal;

import jakarta.validation.Valid;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jp.co.ha.business.api.node.request.BasicHealthInfoCalcApiRequest;
import jp.co.ha.business.api.node.response.BasicHealthInfoCalcApiResponse;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.component.BasicHealthInfoCalcApiComponent;
import jp.co.ha.business.db.crud.read.BmiRangeMtSearchService;
import jp.co.ha.business.db.crud.read.HealthInfoSearchService;
import jp.co.ha.business.db.crud.update.HealthInfoUpdateService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.db.entity.BmiRangeMt;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.root.base.BaseRootApiController;
import jp.co.ha.root.config.ApplicationProperties;
import jp.co.ha.root.contents.healthinfo.request.HealthInfoEditApiRequest;
import jp.co.ha.root.contents.healthinfo.response.HealthInfoEditApiResponse;

/**
 * 健康情報編集APIコントローラ
 *
 * @version 1.0.0
 */
@RestController
public class HealthInfoEditApiController extends
        BaseRootApiController<HealthInfoEditApiRequest, HealthInfoEditApiResponse> {

    /** 基礎健康情報計算 API に渡す通信ログ用のトランザクション ID を採番するコンポーネント */
    private final ApiLogComponent apiLogComponent;
    /** 入力された身長と体重から BMI と標準体重を算出するコンポーネント */
    private final BasicHealthInfoCalcApiComponent basicHealthInfoCalcApiComponent;
    /** 算出した BMI の判定区分を決めるため、区分ごとの数値範囲を取得するサービス */
    private final BmiRangeMtSearchService bmiRangeMtSearchService;
    /** 編集対象が指定した利用者の健康情報に存在することを確認するサービス */
    private final HealthInfoSearchService healthInfoSearchService;
    /** 入力値と計算し直した BMI および標準体重を保存するサービス */
    private final HealthInfoUpdateService healthInfoUpdateService;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param applicationProperties
     *     一覧 API ごとの 1 ページあたりの表示件数を供給する設定
     * @param slack
     *     管理 API で発生した異常を Slack に通知するためのコンポーネント
     * @param apiLogComponent
     *     基礎健康情報計算 API に渡す通信ログ用のトランザクション ID を採番するコンポーネント
     * @param basicHealthInfoCalcApiComponent
     *     入力された身長と体重から BMI と標準体重を算出するコンポーネント
     * @param bmiRangeMtSearchService
     *     算出した BMI の判定区分を決めるため、区分ごとの数値範囲を取得するサービス
     * @param healthInfoSearchService
     *     編集対象が指定した利用者の健康情報に存在することを確認するサービス
     * @param healthInfoUpdateService
     *     入力値と計算し直した BMI および標準体重を保存するサービス
     */
    public HealthInfoEditApiController(ApplicationProperties applicationProperties,
            SlackApiComponent slack, ApiLogComponent apiLogComponent,
            BasicHealthInfoCalcApiComponent basicHealthInfoCalcApiComponent,
            BmiRangeMtSearchService bmiRangeMtSearchService,
            HealthInfoSearchService healthInfoSearchService,
            HealthInfoUpdateService healthInfoUpdateService) {
        super(applicationProperties, slack);
        this.apiLogComponent = apiLogComponent;
        this.basicHealthInfoCalcApiComponent = basicHealthInfoCalcApiComponent;
        this.bmiRangeMtSearchService = bmiRangeMtSearchService;
        this.healthInfoSearchService = healthInfoSearchService;
        this.healthInfoUpdateService = healthInfoUpdateService;
    }

    /**
     * 健康情報編集
     *
     * @param seqHealthInfoId
     *     健康情報ID
     * @param request
     *     健康情報編集APIリクエスト
     * @return 健康情報編集APIレスポンス
     * @throws BaseException
     *     API呼び出しに失敗した場合
     */
    @PutMapping(value = "healthinfo/{seq_health_info_id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<HealthInfoEditApiResponse> edit(
            @PathVariable(name = "seq_health_info_id", required = true) Long seqHealthInfoId,
            @Valid @RequestBody HealthInfoEditApiRequest request) throws BaseException {

        if (healthInfoSearchService.countByHealthInfoIdAndSeqUserId(seqHealthInfoId,
                request.getSeqUserId()) == 0L) {
            // 健康情報IDとユーザIDの組み合わせが存在しない場合
            return ResponseEntity.badRequest()
                    .body(getErrorResponse("health_info is not found"));
        }

        // API通信ログ.トランザクションIDを採番
        String transactionId = apiLogComponent.transactionId();

        // 基礎健康情報計算API実施
        BasicHealthInfoCalcApiRequest basicHealthInfoCalcRequest = new BasicHealthInfoCalcApiRequest();
        BeanUtil.copy(request, basicHealthInfoCalcRequest);

        BasicHealthInfoCalcApiResponse basicHealthInfoCalcResponse = basicHealthInfoCalcApiComponent
                .callBasicHealthInfoCalcApi(basicHealthInfoCalcRequest,
                        transactionId);

        BigDecimal bmi = basicHealthInfoCalcResponse.getBasicHealthInfo().getBmi();
        BmiRangeMt bmiRangeMt = bmiRangeMtSearchService.findAll().stream()
                .filter(e -> bmi.compareTo(BigDecimal.valueOf(e.getRangeMin())) >= 0 &&
                        bmi.compareTo(BigDecimal.valueOf(e.getRangeMax())) < 0)
                .findFirst()
                .orElseThrow(() -> new BusinessException(DB_NO_DATA,
                        "BMI範囲マスタの取得に失敗しました。データを確認してください。"));

        HealthInfo healthInfo = new HealthInfo();
        BeanUtil.copy(basicHealthInfoCalcResponse.getBasicHealthInfo(), healthInfo);
        healthInfo.setSeqHealthInfoId(seqHealthInfoId);
        healthInfo.setSeqBmiRangeMtId(bmiRangeMt.getSeqBmiRangeMtId());
        healthInfoUpdateService.update(healthInfo);

        return ResponseEntity.ok(getSuccessResponse());
    }

    @Override
    protected HealthInfoEditApiResponse getResponse() {
        return new HealthInfoEditApiResponse();
    }

}
