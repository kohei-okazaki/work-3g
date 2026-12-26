package jp.co.ha.dashboard.login.auth;

import java.io.IOException;
import java.util.Collections;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

import jp.co.ha.common.aws.AwsS3Component.AwsS3Key;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.DashboardSession;
import jp.co.ha.dashboard.security.MultiSubmitToken;

/**
 * 健康管理ダッシュボード認証成功時のハンドラークラス
 *
 * @version 1.0.0
 */
@Component
public class DashboardAuthenticationSuccessHandler
        extends SavedRequestAwareAuthenticationSuccessHandler {

    /** 入力や例外本文を含めずに認証結果を記録する。 */
    private static final Logger logger = LoggerFactory.getLogger(DashboardAuthenticationSuccessHandler.class);

    /** ログイン済みのユーザIDを保持するセッション属性名 */
    public static final String SESSION_KEY_SEQ_USER_ID = "seqUserId";

    /** 認証済みのユーザIDをセッションに保存するコンポーネント */
    private final SessionComponent sessionComponent;

    /**
     * ログイン成功時にダッシュボードのトップ画面へ遷移するよう設定する。
     *
     * @param sessionComponent
     *     認証済みのユーザIDをセッションに保存するコンポーネント
     */
    DashboardAuthenticationSuccessHandler(SessionComponent sessionComponent) {
        this.sessionComponent = sessionComponent;
        setAlwaysUseDefaultTargetUrl(true);
        setDefaultTargetUrl("/top");
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
            HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {

        if (authentication.getPrincipal() instanceof DashboardAuthInfo authInfo) {
            // 同じブラウザで再ログインしても前の利用者の確認内容を引き継がない。
            var session = request.getSession();
            synchronized (WebUtils.getSessionMutex(session)) {
                Collections.list(session.getAttributeNames()).stream()
                        .filter(key -> key.startsWith(MultiSubmitToken.TOKEN_NAME + "."))
                        .forEach(session::removeAttribute);
            }
            session.removeAttribute(DashboardSession.RECOVERY_SESSION);
            session.removeAttribute(DashboardAuthenticationFailureHandler.LOGIN_ERROR_MESSAGE_KEY);
            if (session.getAttribute(SESSION_KEY_SEQ_USER_ID) instanceof Long previousId) {
                session.removeAttribute(AwsS3Key.HEALTHINFO_FILE_REGIST.getValue() + "/" + previousId);
            }
            session.removeAttribute("userSettingForm");
            session.removeAttribute("healthInfoForm");
            session.removeAttribute("healthInfoReferenceDto");
            session.removeAttribute("inquiryForm");
            session.removeAttribute("userRegistForm");
            sessionComponent.setValue(session, SESSION_KEY_SEQ_USER_ID,
                    authInfo.getSeqUserId());
        }
        logger.info("event=dashboard_login result=success");
        super.onAuthenticationSuccess(request, response, authentication);
    }

}
