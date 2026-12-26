package jp.co.ha.common.web.api.aspect;

import java.util.Arrays;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.web.api.BaseApi;
import jp.co.ha.common.web.form.BaseApiRequest;
import jp.co.ha.common.web.form.BaseApiResponse;

/**
 * API通信共通クラス
 *
 * @version 1.0.0
 */
@Aspect
@Component
public class ApiConnectAspect {

    /** API接続処理の引数と戻り値を記録するロガー。 */
    private static final Logger logger = LoggerFactory.getLogger(ApiConnectAspect.class);

    /**
     * APIのリクエスト/レスポンスログ(正常系)を出力する
     *
     * @param pjp
     *     API接続処理を実行する結合点
     * @return APIレスポンス
     * @throws Throwable
     *     実行時のエラー
     */
    @Around("execution(* jp.co.ha.common.web.api.BaseApi.callApi(..))")
    public Object outApiLog(ProceedingJoinPoint pjp) throws Throwable {

        if (pjp.getTarget() instanceof BaseApi<?, ?> api && !api.isPayloadLoggingEnabled()) {
            return pjp.proceed();
        }

        // Requestログ出力
        Arrays.stream(pjp.getArgs()).filter(e -> e instanceof BaseApiRequest)
                .forEach(e -> logger.infoBean(e));

        Object object = pjp.proceed();

        // Responseログ出力
        if (object instanceof BaseApiResponse) {
            logger.infoBean(object);
        }

        return object;
    }

}
