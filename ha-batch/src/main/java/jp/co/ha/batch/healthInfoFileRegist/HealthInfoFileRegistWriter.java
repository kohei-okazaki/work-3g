package jp.co.ha.batch.healthInfoFileRegist;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.listener.StepExecutionListener;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.stereotype.Component;

import jp.co.ha.business.api.healthinfoapp.HealthInfoRegistApi;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.api.slack.SlackApiComponent;
import jp.co.ha.business.api.slack.SlackApiComponent.ContentType;
import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.dto.ApiLogQueuePayload;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.business.healthinfo.service.HealthApiKeyService;
import jp.co.ha.common.util.CollectionUtil;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.common.web.api.ApiConnectInfo;

/**
 * 明細ごとに登録専用の一時キーを発行して健康情報を登録し、通信ログをキューへ送る。
 *
 * @version 1.0.0
 */
@Component
@StepScope
public class HealthInfoFileRegistWriter
        implements ItemWriter<HealthInfoRegistApiRequest>, StepExecutionListener {

    /** 健康情報を登録するAPIクライアント */
    private HealthInfoRegistApi api;
    /** 登録専用の一時キーを発行するサービス */
    private HealthApiKeyService healthApiKeyService;
    /** 健康情報登録APIの接続先を取得するための設定 */
    private HealthInfoProperties prop;
    /** 登録APIの通信ログを組み立ててキューへ登録するコンポーネント */
    private ApiLogComponent apiLogComponent;
    /** 登録できた健康情報IDをステップ終了時に通知するコンポーネント */
    private SlackApiComponent slack;
    /** ステップ終了時に通知する登録済みの健康情報ID */
    private List<Long> seqHealthInfoIdList = new ArrayList<>();

    /**
     * 登録APIの呼び出し、通信ログの保存、登録結果の通知に使う依存先を受け取る。
     *
     * @param api
     *     健康情報登録API
     * @param healthApiKeyService
     *     登録専用の一時キーを発行するサービス
     * @param prop
     *     健康情報登録APIの接続先を取得するための設定
     * @param apiLogComponent
     *     登録APIの通信ログを組み立ててキューへ登録するコンポーネント
     * @param slack
     *     登録できた健康情報IDをステップ終了時に通知するコンポーネント
     */
    public HealthInfoFileRegistWriter(HealthInfoRegistApi api,
            HealthApiKeyService healthApiKeyService, HealthInfoProperties prop,
            ApiLogComponent apiLogComponent,
            SlackApiComponent slack) {
        this.api = api;
        this.healthApiKeyService = healthApiKeyService;
        this.prop = prop;
        this.apiLogComponent = apiLogComponent;
        this.slack = slack;
    }

    @Override
    public void write(Chunk<? extends HealthInfoRegistApiRequest> chunk)
            throws Exception {

        for (HealthInfoRegistApiRequest request : chunk.getItems()) {

            ApiConnectInfo connectInfo = new ApiConnectInfo()
                    .withHeader(ApiConnectInfo.X_API_KEY, healthApiKeyService.issueRegistration(request.getSeqUserId()))
                    .withUrlSupplier(() -> prop.healthInfoApiUrl()
                            + request.getSeqUserId() + "/healthinfo");

            HealthInfoRegistApiResponse response = api.callApi(request, connectInfo);
            if (response != null && response.getHealthInfo() != null) {
                seqHealthInfoIdList.add(response.getHealthInfo().getSeqHealthInfoId());
            }

            ApiLogQueuePayload payload = apiLogComponent
                    .getPayload4AppApi(api, connectInfo, request, response,
                            request.getTransactionId());
            apiLogComponent.registQueue(payload);
        }
    }

    @Override
    public ExitStatus afterStep(StepExecution stepExecution) {

        if (!CollectionUtil.isEmpty(seqHealthInfoIdList)) {
            StringJoiner sj = new StringJoiner(StringUtil.NEW_LINE);
            seqHealthInfoIdList
                    .forEach(seqHealthInfoId -> sj.add(seqHealthInfoId.toString()));
            slack.send(ContentType.BATCH, sj.toString());
        }
        return stepExecution.getExitStatus();
    }

}
