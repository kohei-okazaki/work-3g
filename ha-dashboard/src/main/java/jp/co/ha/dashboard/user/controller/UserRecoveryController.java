package jp.co.ha.dashboard.user.controller;

import static jp.co.ha.dashboard.view.DashboardView.ACCOUNT_RECOVERY_CONFIRM;
import static jp.co.ha.dashboard.view.DashboardView.ACCOUNT_RECOVERY_EDIT;
import static jp.co.ha.dashboard.view.DashboardView.ACCOUNT_RECOVERY_INDEX;
import static jp.co.ha.dashboard.view.DashboardView.ERROR;
import static jp.co.ha.dashboard.view.DashboardView.LOGIN;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.view.RedirectView;
import org.springframework.web.util.WebUtils;

import jp.co.ha.business.recovery.AccountRecoveryService;
import jp.co.ha.business.recovery.RecoveryDeniedException;
import jp.co.ha.business.recovery.RecoveryGrant;
import jp.co.ha.business.recovery.RecoveryMailQueueService;
import jp.co.ha.business.recovery.RecoverySecrets;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.web.controller.BaseWebController;
import jp.co.ha.dashboard.user.form.UserRecoveryForm;
import jp.co.ha.dashboard.user.form.UserRecoveryMailAddressInputForm;

/**
 * メール受付、回復セッションの確立、確認画面、更新確定までのパスワード再設定画面を扱う。
 *
 * @version 1.0.0
 */
@Controller
@RequestMapping("/accountrecovery")
public class UserRecoveryController implements BaseWebController {

    /** 回復経路の基盤障害をリクエスト情報なしで記録するロガー */
    private static final Logger LOG = LoggerFactory
            .getLogger(UserRecoveryController.class);
    /** 対象に限定された回復状態を格納するセッション属性名 */
    private static final String RECOVERY_SESSION = UserRecoveryController.class.getName()
            + ".recovery";
    /** 受付フォームの画面モデル名 */
    private static final String MAIL_FORM = "userRecoveryMailAddressInputForm";
    /** 入力した秘密値を保持するフォームの一時バインド名 */
    private static final String PASSWORD_FORM = "userRecoveryForm";

    /** 回復対象とトークンをDBで検証し、パスワードを更新するサービス */
    private final AccountRecoveryService recoveryService;
    /** メール受付の制限と非同期送信依頼を処理するサービス */
    private final RecoveryMailQueueService mailQueue;

    /**
     * 画面処理に必要な回復手続きとメール受付の依存先を設定する。
     *
     * @param recoveryService
     *     回復トークンの照合とパスワード更新
     * @param mailQueue
     *     受付用の共有キューと発行制限
     */
    public UserRecoveryController(AccountRecoveryService recoveryService,
            RecoveryMailQueueService mailQueue) {
        this.recoveryService = recoveryService;
        this.mailQueue = mailQueue;
    }

    /**
     * メールアドレス入力フォームを初期表示する。
     *
     * @param model
     *     入力フォームに渡す表示データ
     * @return 回復メール入力画面
     */
    @GetMapping("/index")
    public String index(Model model) {
        model.addAttribute(MAIL_FORM, new UserRecoveryMailAddressInputForm());
        model.addAttribute("isInputMailAddress", true);
        return getView(model, ACCOUNT_RECOVERY_INDEX);
    }

    /**
     * 本人確認メールの送信依頼を受け付け、登録状況によらず共通の結果を表示する。
     *
     * @param form
     *     利用者が入力したメールアドレス
     * @param binding
     *     メールフォームの検証結果
     * @param request
     *     発行制限の接続元を取得する要求
     * @param response
     *     入力エラー時にステータスを設定する応答
     * @param model
     *     受付画面に渡す表示データ
     * @return メール入力または共通の受付結果のビュー
     */
    @PostMapping("/sendMail")
    public String sendMail(
            @Valid @ModelAttribute(MAIL_FORM) UserRecoveryMailAddressInputForm form,
            BindingResult binding, HttpServletRequest request,
            HttpServletResponse response, Model model) {
        if (binding.hasErrors()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            model.addAttribute("isInputMailAddress", true);
        } else {
            mailQueue.requestMail(form.getMailAddress(), request.getRemoteAddr());
            model.addAttribute("isSendMailAddress", true);
        }
        return getView(model, ACCOUNT_RECOVERY_INDEX);
    }

    /**
     * メールリンクから回復を開始し、クエリを含まない入力URLへ移動する。
     *
     * @param userId
     *     URLの対象ユーザID
     * @param token
     *     メールリンクに付いたトークン。クエリなしの場合はnull
     * @param request
     *     回復セッションを取得または再発行する要求
     * @param model
     *     パスワード入力画面の表示データ
     * @return リンク照合後のリダイレクト、またはパスワード入力ビュー
     * @throws RecoveryDeniedException
     *     発行制限または回復状態の確認に失敗した場合
     */
    @GetMapping("/edit/{seq_user_id}")
    public ModelAndView edit(@PathVariable("seq_user_id") String userId,
            @RequestParam(name = "token", required = false) String token,
            HttpServletRequest request, Model model) {
        long id = parseUserId(userId);
        if (token != null) {
            if (!mailQueue.allowLinkCheck(request.getRemoteAddr())) {
                throw new RecoveryDeniedException();
            }
            RecoveryGrant grant = recoveryService.openLink(id, token);
            HttpSession session = request.getSession();
            synchronized (WebUtils.getSessionMutex(session)) {
                request.changeSessionId();
                session.setAttribute(RECOVERY_SESSION,
                        new RecoverySession(grant, null, null));
            }
            return new ModelAndView(
                    redirect(ACCOUNT_RECOVERY_EDIT.getRedirectPath() + "/" + id));
        }

        HttpSession session = requireSession(request);
        synchronized (WebUtils.getSessionMutex(session)) {
            RecoveryGrant grant = requireState(session, id).grant();
            recoveryService.checkGrant(grant);
            session.setAttribute(RECOVERY_SESSION,
                    new RecoverySession(grant, null, null));
        }
        model.addAttribute("recoveryUserId", id);
        return new ModelAndView(getView(model, ACCOUNT_RECOVERY_EDIT), model.asMap());
    }

    /**
     * 回復対象を再検証してからパスワードを確認し、保存用ハッシュをセッション内に保持する。
     *
     * @param userId
     *     URLの対象ユーザID
     * @param form
     *     新しいパスワードと確認用パスワード
     * @param binding
     *     フォームの入力検証結果
     * @param request
     *     回復セッションが格納された要求
     * @param response
     *     入力エラー時にステータスを設定する応答
     * @param model
     *     入力または確認画面に渡す表示データ
     * @return パスワード入力または確認ビュー
     */
    @PostMapping("/confirm/{seq_user_id}")
    public String confirm(@PathVariable("seq_user_id") String userId,
            @Valid @ModelAttribute(PASSWORD_FORM) UserRecoveryForm form,
            BindingResult binding,
            HttpServletRequest request, HttpServletResponse response, Model model) {
        model.asMap().remove(PASSWORD_FORM);
        model.asMap().remove(BindingResult.MODEL_KEY_PREFIX + PASSWORD_FORM);
        long id = parseUserId(userId);
        HttpSession session = requireSession(request);
        synchronized (WebUtils.getSessionMutex(session)) {
            RecoveryGrant grant = requireState(session, id).grant();
            session.setAttribute(RECOVERY_SESSION,
                    new RecoverySession(grant, null, null));
            model.addAttribute("recoveryUserId", id);
            if (binding.hasErrors()
                    || !Objects.equals(form.getPassword(), form.getConfirmPassword())) {
                recoveryService.checkGrant(grant);
                List<String> errors = binding.hasErrors()
                        ? binding.getAllErrors().stream()
                                .map(ObjectError::getDefaultMessage).distinct().toList()
                        : List.of("パスワードと確認用パスワードが一致しません");
                model.addAttribute("recoveryErrors", errors);
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                return getView(model, ACCOUNT_RECOVERY_EDIT);
            }

            var confirmation = recoveryService.preparePassword(grant, form.getPassword());
            String confirmationId = RecoverySecrets.newToken();
            session.setAttribute(RECOVERY_SESSION,
                    new RecoverySession(grant, confirmationId,
                            confirmation.passwordHash()));
            model.addAttribute("confirmationId", confirmationId);
            model.addAttribute("recoveryMailAddress", confirmation.address());
            return getView(model, ACCOUNT_RECOVERY_CONFIRM);
        }
    }

    /**
     * 確認済みの回復状態を使って更新を確定し、更新後にログイン画面へ遷移する。
     *
     * @param userId
     *     URLの対象ユーザID
     * @param confirmationId
     *     確認画面で発行した確認ID
     * @param request
     *     回復セッションが格納された要求
     * @param response
     *     セキュリティ情報の終了に使用する応答
     * @param redirectAttributes
     *     ログイン画面への完了通知
     * @return クエリを含まないログイン画面へのリダイレクト
     * @throws RecoveryDeniedException
     *     有効な回復状態と確認IDの組み合わせがない場合
     */
    @PostMapping("/complete/{seq_user_id}")
    public RedirectView complete(@PathVariable("seq_user_id") String userId,
            @RequestParam(name = "confirmationId", required = false) String confirmationId,
            HttpServletRequest request,
            HttpServletResponse response, RedirectAttributes redirectAttributes) {
        long id = parseUserId(userId);
        HttpSession session = requireSession(request);
        synchronized (WebUtils.getSessionMutex(session)) {
            RecoverySession state = requireState(session, id);
            if (state.confirmationId() == null
                    || !state.confirmationId().equals(confirmationId)) {
                throw new RecoveryDeniedException();
            }
            recoveryService.resetPassword(state.grant(), state.passwordHash());
            new SecurityContextLogoutHandler().logout(
                    request, response,
                    SecurityContextHolder.getContext().getAuthentication());
        }

        redirectAttributes.addFlashAttribute("isPasswordReset", true);
        return redirect(LOGIN.getRedirectPath());
    }

    /**
     * 回復の認可またはCSRF検証に失敗した場合に共通の再申請案内を表示する。
     *
     * @param model
     *     案内に渡す表示データ
     * @return 共通エラービュー
     */
    @ExceptionHandler(RecoveryDeniedException.class)
    @RequestMapping("/denied")
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String denied(Model model) {
        model.addAttribute("errorMessage", "再設定を続けられません。パスワード再設定を再申請してください。");
        model.addAttribute("recoveryError", true);
        return getView(model, ERROR);
    }

    /**
     * 回復処理の障害を秘密値を含まないイベントとして記録し、再試行を案内する。
     *
     * @param model
     *     案内に渡す表示データ
     * @return 共通エラービュー
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public String unavailable(Model model) {
        LOG.warn("event=account_recovery result=temporarily_unavailable");
        model.addAttribute("errorMessage", "現在パスワードを再設定できません。しばらくしてから再度お試しください。");
        model.addAttribute("recoveryError", true);
        return getView(model, ERROR);
    }

    /**
     * URLで指定された対象が正の64ビット整数であることを確認する。
     *
     * @param value
     *     URLの対象ID
     * @return 解析済みの対象ID
     * @throws RecoveryDeniedException
     *     URLの対象を解析できない場合
     */
    private long parseUserId(String value) {
        try {
            if (value.matches("[0-9]{1,19}")) {
                long id = Long.parseLong(value);
                if (id > 0) {
                    return id;
                }
            }
        } catch (@SuppressWarnings("unused") NumberFormatException e) {
            throw new RecoveryDeniedException();
        }
        throw new RecoveryDeniedException();
    }

    /**
     * 照合済みの状態を保持できる既存のセッションを取得する。
     *
     * @param request
     *     ブラウザからの要求
     * @return 既存のセッション
     * @throws RecoveryDeniedException
     *     対応するセッションがない場合
     */
    private HttpSession requireSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            throw new RecoveryDeniedException();
        }
        return session;
    }

    /**
     * 回復セッションの対象と期限を確認する。
     *
     * @param session
     *     現在のブラウザのセッション
     * @param userId
     *     URLで指定された対象ID
     * @return 対象が一致する回復状態
     * @throws RecoveryDeniedException
     *     回復状態が欠落または期限切れの場合
     */
    private RecoverySession requireState(HttpSession session, long userId) {
        if (session.getAttribute(RECOVERY_SESSION) instanceof RecoverySession state) {
            if (!state.grant().expiresAt().isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
                session.removeAttribute(RECOVERY_SESSION);
            } else if (state.grant().userId() == userId) {
                return state;
            }
        }
        throw new RecoveryDeniedException();
    }

    /**
     * モデルや元のクエリを移動先に含めない303リダイレクトを作る。
     *
     * @param path
     *     アプリ内の固定パス、または対象IDだけを付けたパス
     * @return 画面遷移用のビュー
     */
    private RedirectView redirect(String path) {
        RedirectView view = new RedirectView(path, true);
        view.setStatusCode(HttpStatus.SEE_OTHER);
        view.setExposeModelAttributes(false);
        return view;
    }

    /**
     * サーバ側セッションにおける回復1件の進行状態を表す。
     *
     * @param grant
     *     メールで照合した対象とトークンにひも付く権限
     * @param confirmationId
     *     確認画面を表示した後だけ保持する確認ID
     * @param passwordHash
     *     確認後にサーバ側だけで保持する保存用ハッシュ
     *
     * @version 1.0.0
     */
    public record RecoverySession(RecoveryGrant grant, String confirmationId,
            String passwordHash)
            implements Serializable {
        @Override
        public String toString() {
            return "RecoverySession";
        }
    }
}
