package jp.co.ha.batch.healthcheck;

import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.item.ExecutionContext;

import jp.co.ha.business.component.ApiLogComponent;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.aws.AwsSesComponent.MailTemplateKey;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;

/**
 * ヘルスチェックの実行結果を共有するキーと、リクエストのトランザクションIDを解決する処理を提供する。
 * 
 * @version 1.0.0
 */
public abstract class BaseHealthCheckApiTasklet implements Tasklet {

    /** キー名:トランザクションID */
    public static final String KEY_TRANSACTION_ID = "transactionId";
    /** キー名:レスポンスタイプ */
    public static final String KEY_RESPONSE_TYPE = "response_type";
    /** キー名:健康管理APIのヘルスチェック失敗有無 */
    public static final String KEY_APP_API_FAILED = "appApiFailed";
    /** キー名:管理者用APIのヘルスチェック失敗有無 */
    public static final String KEY_ROOT_API_FAILED = "rootApiFailed";
    /** キー名:API名 */
    public static final String KEY_API_NAME = "apiName";
    /** キー名:メール件名 */
    public static final String KEY_TITLE_TEXT = "titleText";
    /** ヘルスチェックAPIメールテンプレートID */
    protected static final MailTemplateKey TEMPLATE_ID = MailTemplateKey.HEALTHINFO_CHECK_TEMPLATE;

    /** ヘルスチェックに使用するトランザクションIDを記録するロガー */
    protected final Logger logger = LoggerFactory.getLogger(BaseHealthCheckApiTasklet.class);
    /** トランザクションIDの採番とAPI通信ログの送信に使用するコンポーネント */
    protected final ApiLogComponent apiLogComponent;
    /** ヘルスチェック対象APIの接続先設定 */
    protected final HealthInfoProperties healthInfoProperties;

    /**
     * ヘルスチェックの対象と実行ログを扱うための依存関係を初期化する。
     *
     * @param apiLogComponent
     *     トランザクションIDの採番とAPI通信ログの送信に使用するコンポーネント
     * @param healthInfoProperties
     *     ヘルスチェック対象APIの接続先設定
     */
    protected BaseHealthCheckApiTasklet(ApiLogComponent apiLogComponent,
            HealthInfoProperties healthInfoProperties) {
        this.apiLogComponent = apiLogComponent;
        this.healthInfoProperties = healthInfoProperties;
    }

    /**
     * 実行コンテキストにあるトランザクションIDを取得し、未設定なら採番する。
     *
     * @param executionContext
     *     ヘルスチェックのトランザクションIDを保持する実行コンテキスト
     * @return 再利用または新規採番したトランザクションID
     */
    protected String getTransactionId(ExecutionContext executionContext) {

        String transactionId = executionContext.containsKey(KEY_TRANSACTION_ID)
                ? executionContext.getString(KEY_TRANSACTION_ID)
                : apiLogComponent.transactionId();

        logger.debug("transactionId=%s".formatted(transactionId));

        return transactionId;
    }
}
