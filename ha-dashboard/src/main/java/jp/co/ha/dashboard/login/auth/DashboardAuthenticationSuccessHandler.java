package jp.co.ha.dashboard.login.auth;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import jp.co.ha.common.aws.AwsS3Component.AwsS3Key;
import jp.co.ha.common.system.SessionComponent;
import jp.co.ha.dashboard.security.DashboardAuthInfo;
import jp.co.ha.dashboard.security.MultiSubmitToken;

/**
 * 健康管理ダッシュボード認証成功時のハンドラークラス
 *
 * @version 1.0.0
 */
@Component
public class DashboardAuthenticationSuccessHandler
        extends SavedRequestAwareAuthenticationSuccessHandler {

    /** ログイン済みの利用者 ID を保持するセッション属性名 */
    public static final String SESSION_KEY_SEQ_USER_ID = "seqUserId";

    /** 認証済みの利用者 ID をセッションに保存するコンポーネント */
    private final SessionComponent sessionComponent;

    /**
     * ログイン成功時にダッシュボードのトップ画面へ遷移するよう設定する。
     *
     * @param sessionComponent
     *     認証済みの利用者 ID をセッションに保存するコンポーネント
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
            session.removeAttribute(MultiSubmitToken.TOKEN_NAME);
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
        super.onAuthenticationSuccess(request, response, authentication);
    }

}
