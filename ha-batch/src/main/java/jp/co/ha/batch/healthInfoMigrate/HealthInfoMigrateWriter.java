package jp.co.ha.batch.healthInfoMigrate;

import java.util.List;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.stereotype.Component;

import jp.co.ha.business.api.track.HealthInfoMigrateApi;
import jp.co.ha.business.api.track.request.HealthInfoMigrateApiRequest;
import jp.co.ha.business.api.track.response.BaseTrackApiResponse.TrackApiResult;
import jp.co.ha.business.api.track.response.HealthInfoMigrateApiResponse;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 健康情報を連携APIへ送信し、各呼び出しの通信ログをキューへ登録する。
 *
 * @version 1.0.0
 */
@Component
@StepScope
public class HealthInfoMigrateWriter implements ItemWriter<HealthInfoMigrateApiRequest> {

    /** 健康情報連携APIの接続先を取得するための設定 */
    private final HealthInfoProperties prop;
    /** 連携APIの通信ログを組み立ててキューへ登録するコンポーネント */
    private final ApiLogComponent apiLogComponent;
    /** 移行対象の健康情報を送信するAPIクライアント */
    private final HealthInfoMigrateApi api;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param prop
     *     健康情報連携APIの接続先を取得するための設定
     * @param apiLogComponent
     *     連携APIの通信ログを組み立ててキューへ登録するコンポーネント
     * @param api
     *     移行対象の健康情報を送信するAPIクライアント
     */
    public HealthInfoMigrateWriter(HealthInfoProperties prop, ApiLogComponent apiLogComponent,
            HealthInfoMigrateApi api) {
        this.prop = prop;
        this.apiLogComponent = apiLogComponent;
        this.api = api;
    }

    @Override
    public void write(Chunk<? extends HealthInfoMigrateApiRequest> chunk)
            throws Exception {
        sendHealthInfoMirgateApi(chunk.getItems());
    }

    /**
     * 各健康情報の連携要求を送信し、同じトランザクションIDで通信ログを記録する。
     *
     * @param list
     *     連携APIへ送信する健康情報の要求一覧
     * @throws BaseException
     *     通信ログの組み立てやキュー登録に失敗した場合
     * @throws IllegalStateException
     *     連携先から成功応答を取得できなかった場合
     */
    private void sendHealthInfoMirgateApi(
            List<? extends HealthInfoMigrateApiRequest> list) throws BaseException {

        String transactionId = apiLogComponent.transactionId();

        ApiConnectInfo connectInfo = new ApiConnectInfo()
                .withUrlSupplier(() -> prop.trackApiUrl() + "healthinfo/");

        for (HealthInfoMigrateApiRequest request : list) {

            HealthInfoMigrateApiResponse response = api.callApi(request, connectInfo);

            ApiLogQueuePayload payload = apiLogComponent
                    .getPayload4TrackApi(api, connectInfo, request, response,
                            transactionId);
            apiLogComponent.registQueue(payload);
            if (response == null || response.getResult() != TrackApiResult.SUCCESS) {
                throw new IllegalStateException("健康情報連携APIの成功を確認できませんでした。");
            }
        }

    }

}
