package jp.co.ha.dashboard.login.auth;

import static jp.co.ha.business.exception.DashboardErrorCode.MULTI_SUBMIT_ERROR;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.ModelAndView;

import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.io.encodeanddecode.HashEncoder;
import jp.co.ha.common.io.encodeanddecode.annotation.Sha256;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.StringUtil;
import jp.co.ha.common.web.interceptor.BaseWebInterceptor;
import jp.co.ha.dashboard.security.MultiSubmitToken;

/**
 * ダッシュボードの多重送信を防ぐため、セッション上のトークンを検証・更新する。
 *
 * @version 1.0.0
 */
@Component
public class DashboardAuthInterceptor extends BaseWebInterceptor {

    /** 多重送信トークンをHTTPセッションで読み書きするコンポーネント */
    private final SessionComponent sessionComponent;
    /** 多重送信トークンを生成する際に使用するSHA-256ハッシュ処理 */
    private final HashEncoder encoder;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param sessionComponent
     *     多重送信トークンをHTTPセッションで読み書きするコンポーネント
     * @param encoder
     *     多重送信トークンを生成する際に使用するSHA-256ハッシュ処理
     */
    DashboardAuthInterceptor(SessionComponent sessionComponent,
            @Sha256 HashEncoder encoder) {
        this.sessionComponent = sessionComponent;
        this.encoder = encoder;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
            Object handler) throws Exception {

        if (isStaticResource(handler)) {
            // 静的リソースの場合は認証不要
            return true;
        }

        if (isMultiSubmitTokenCheck(handler)) {
            // 多重送信トークンチェックを行う
            String multiSubmitToken = sessionComponent
                    .getValue(request.getSession(), MultiSubmitToken.TOKEN_NAME,
                            String.class)
                    .orElseThrow(() -> new SystemException(MULTI_SUBMIT_ERROR,
                            "不正リクエストエラーです"));
            if (StringUtil.isEmpty(multiSubmitToken)) {
                throw new SystemException(MULTI_SUBMIT_ERROR, "不正リクエストエラーです");
            }
        }
        return true;
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response,
            Object handler, ModelAndView modelAndView) throws Exception {

        if (isStaticResource(handler)) {
            // 静的リソースの場合は認証不要
            return;
        }

        if (isMultiSubmitTokenCheck(handler)) {
            // 多重送信トークンチェック後、トークンを削除する
            var session = request.getSession(false);
            if (session != null) {
                sessionComponent.removeValue(session, MultiSubmitToken.TOKEN_NAME);
            }
        }

        if (isMultiSubmitTokenFactory(handler)) {
            // 多重送信トークンを作成する
            String multiSubmitToken = encoder.encode(StringUtil.getRandamStr(10), "");
            sessionComponent.setValue(request.getSession(), MultiSubmitToken.TOKEN_NAME,
                    multiSubmitToken);
        }
    }

    /**
     * 多重送信チェックを行うかどうかを返す
     *
     * @param handler
     *     ハンドラー
     * @return 判定結果
     */
    private boolean isMultiSubmitTokenCheck(Object handler) {
        MultiSubmitToken multiSubmitToken = ((HandlerMethod) handler).getMethod()
                .getAnnotation(MultiSubmitToken.class);
        if (BeanUtil.isNull(multiSubmitToken)) {
            return false;
        }
        return multiSubmitToken.check();
    }

    /**
     * 多重送信トークンを作成するかどうかを返す
     *
     * @param handler
     *     ハンドラー
     * @return 判定結果
     */
    private boolean isMultiSubmitTokenFactory(Object handler) {
        MultiSubmitToken multiSubmitToken = ((HandlerMethod) handler).getMethod()
                .getAnnotation(MultiSubmitToken.class);
        if (BeanUtil.isNull(multiSubmitToken)) {
            return false;
        }
        return multiSubmitToken.factory();
    }

}
