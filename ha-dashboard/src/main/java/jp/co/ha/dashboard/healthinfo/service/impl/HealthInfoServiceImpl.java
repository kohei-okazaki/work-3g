package jp.co.ha.dashboard.healthinfo.service.impl;

import static jp.co.ha.business.exception.BusinessErrorCode.HEALTH_INFO_REGIST_API_CONNECT_ERROR;
import static jp.co.ha.common.util.DateTimeUtil.DateFormatType.YYYYMMDDHHMMSS_NOSEP;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.ui.Model;

import jp.co.ha.business.api.healthinfoapp.HealthInfoRegistApi;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.component.UserComponent;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.business.dto.HealthInfoDto;
import jp.co.ha.business.healthInfo.service.HealthInfoCalcService;
import jp.co.ha.business.io.file.csv.model.HealthInfoCsvDownloadModel;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.io.file.csv.CsvConfig;
import jp.co.ha.common.io.file.csv.CsvConfig.CsvConfigBuilder;
import jp.co.ha.common.io.file.csv.CsvFileChar;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.DateTimeUtil;
import jp.co.ha.common.util.FileUtil.FileExtension;
import jp.co.ha.common.web.api.ApiConnectInfo;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoMailService;
import jp.co.ha.dashboard.healthinfo.service.HealthInfoService;
import jp.co.ha.db.entity.HealthInfo;
import jp.co.ha.db.entity.HealthInfoFileSetting;
import jp.co.ha.db.entity.User;

/**
 * 健康情報登録画面サービス実装クラス
 *
 * @version 1.0.0
 */
@Service
public class HealthInfoServiceImpl implements HealthInfoService {

    /** 健康情報の登録確認メールを送信するサービス */
    private final HealthInfoMailService healthInfoMailService;
    /** BMI の判定区分と前回からの体重差を算出するサービス */
    private final HealthInfoCalcService healthInfoCalcService;
    /** 健康情報登録 API の認証に使用する利用者の API キーを取得するコンポーネント */
    private final UserComponent userComponent;
    /** 健康情報登録の通信ログにトランザクション ID を割り当て、キューに登録するコンポーネント */
    private final ApiLogComponent apiLogComponent;
    /** 健康情報登録API */
    private final HealthInfoRegistApi registApi;
    /** 健康情報登録 API の接続先 URL を供給する設定 */
    private final HealthInfoProperties prop;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param healthInfoMailService
     *     健康情報の登録確認メールを送信するサービス
     * @param healthInfoCalcService
     *     BMI の判定区分と前回からの体重差を算出するサービス
     * @param userComponent
     *     健康情報登録 API の認証に使用する利用者の API キーを取得するコンポーネント
     * @param apiLogComponent
     *     健康情報登録の通信ログにトランザクション ID を割り当て、キューに登録するコンポーネント
     * @param registApi
     *     健康情報登録API
     * @param prop
     *     健康情報登録 API の接続先 URL を供給する設定
     */
    public HealthInfoServiceImpl(HealthInfoMailService healthInfoMailService,
            HealthInfoCalcService healthInfoCalcService, UserComponent userComponent,
            ApiLogComponent apiLogComponent, HealthInfoRegistApi registApi,
            HealthInfoProperties prop) {
        this.healthInfoMailService = healthInfoMailService;
        this.healthInfoCalcService = healthInfoCalcService;
        this.userComponent = userComponent;
        this.apiLogComponent = apiLogComponent;
        this.registApi = registApi;
        this.prop = prop;
    }

    @Override
    public void addModel(Model model, HealthInfoDto dto, HealthInfo lastHealthInfo) {
        model.addAttribute("beforeWeight", lastHealthInfo.getWeight());
        model.addAttribute("diffWeight", getDiffWeight(dto, lastHealthInfo));
        model.addAttribute("resultMessage", getDiffStatus(dto, lastHealthInfo));
    }

    @Override
    public List<HealthInfoCsvDownloadModel> toModelList(List<HealthInfo> healthInfo) {
        return healthInfo.stream().map(e -> {
            HealthInfoCsvDownloadModel model = new HealthInfoCsvDownloadModel();
            BeanUtil.copy(e, model);
            return model;
        }).collect(Collectors.toList());
    }

    @Override
    public HealthInfoRegistApiResponse regist(HealthInfoDto dto, Long seqUserId)
            throws BaseException {

        // ユーザ情報.APIキーを設定
        User user = userComponent.findById(seqUserId).get();

        ApiConnectInfo connectInfo = new ApiConnectInfo()
                .withHeader(ApiConnectInfo.X_API_KEY, user.getApiKey())
                .withUrlSupplier(
                        () -> prop.healthInfoApiUrl() + seqUserId + "/healthinfo");

        // トランザクションIDを採番
        String transactionId = apiLogComponent.transactionId();

        HealthInfoRegistApiRequest request = new HealthInfoRegistApiRequest();
        request.setHeight(dto.height());
        request.setWeight(dto.weight());
        request.setTransactionId(transactionId);

        HealthInfoRegistApiResponse response = registApi.callApi(request,
                connectInfo);

        ApiLogQueuePayload payload = apiLogComponent
                .getPayload4AppApi(registApi, connectInfo, request, response,
                        transactionId);
        apiLogComponent.registQueue(payload);

        if (ResultType.SUCCESS != response.getResultType()) {
            // 健康情報登録APIの処理が成功以外の場合
            throw new ApiException(HEALTH_INFO_REGIST_API_CONNECT_ERROR,
                    response.getErrorInfo().getDetail());
        }

        return response;
    }

    @Override
    public void sendHealthInfoMail(HealthInfoRegistApiResponse apiResponse)
            throws BaseException {
        healthInfoMailService.sendHealthInfoMail(apiResponse);
    }

    @Override
    public CsvConfig getCsvConfig(HealthInfoFileSetting entity) throws BaseException {

        // ファイル名
        String fileName = "healthInfoRegist_" + DateTimeUtil
                .toString(DateTimeUtil.getSysDate(), YYYYMMDDHHMMSS_NOSEP)
                + FileExtension.CSV;
        // ファイル出力先
        String path = null;

        return new CsvConfigBuilder(fileName, path)
                .hasHeader(entity.getHeaderFlag())
                .hasFooter(entity.getFooterFlag())
                .csvFileChar(CsvFileChar.DOUBLE_QUOTE)
                .hasEnclosure(entity.getEnclosureCharFlag())
                .useMask(entity.getMaskFlag())
                .build();
    }

    /**
     * 体重差より健康情報ステータスを返す
     *
     * @param dto
     *     健康情報DTO
     * @param healthInfo
     *     健康情報
     * @return 健康情報ステータス
     */
    private String getDiffStatus(HealthInfoDto dto, HealthInfo healthInfo) {
        return healthInfoCalcService
                .getHealthInfoStatus(dto.weight(), healthInfo.getWeight()).getValue();
    }

    /**
     * 体重差を返す
     *
     * @param dto
     *     健康情報DTO
     * @param healthInfo
     *     健康情報
     * @return 体重差
     */
    private BigDecimal getDiffWeight(HealthInfoDto dto, HealthInfo healthInfo) {
        return healthInfoCalcService.calcDiffWeight(healthInfo.getWeight(),
                dto.weight());
    }

}
