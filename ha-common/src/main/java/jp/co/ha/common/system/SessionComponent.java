package jp.co.ha.common.system;

import java.util.Enumeration;
import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

/**
 * HTTPセッションの属性の登録・取得・削除とセッションIDの取得を行う。
 *
 * @version 1.0.0
 */
@Component
public class SessionComponent {

    /**
     * 指定した<code>key</code>の情報を<code>{@linkplain HttpSession}</code>から削除する
     *
     * @param session
     *     属性を操作するHTTPセッション
     * @param key
     *     セッションに登録されているキー
     */
    public void removeValue(HttpSession session, String key) {
        session.removeAttribute(key);
    }

    /**
     * 指定した<code>key</code>と<code>value</code>のペアを<code>{@linkplain HttpSession}</code>に登録する
     *
     * @param session
     *     属性を操作するHTTPセッション
     * @param key
     *     セッションに登録されているキー
     * @param value
     *     セッションに登録する値
     */
    public void setValue(HttpSession session, String key, Object value) {
        session.setAttribute(key, value);
    }

    /**
     * <code>{@linkplain HttpSession}</code>に登録されているデータをすべて削除する
     *
     * @param session
     *     属性を操作するHTTPセッション
     */
    public void removeValues(HttpSession session) {
        Enumeration<String> enm = session.getAttributeNames();
        while (enm.hasMoreElements()) {
            this.removeValue(session, enm.nextElement());
        }
    }

    /**
     * HTTPセッションに保存された属性を名前で取得する。
     *
     * @param <T>
     *     セッションに保存された属性の型
     * @param session
     *     属性を操作するHTTPセッション
     * @param key
     *     セッションキー
     * @param clazz
     *     呼び出し側が期待する属性の型を指定するクラス
     * @return 指定された属性を格納した{@link Optional}。属性が存在しない場合は空
     */
    @SuppressWarnings("unchecked")
    public <T> Optional<T> getValue(HttpSession session, String key, Class<T> clazz) {
        return Optional.ofNullable((T) session.getAttribute(key));
    }

    /**
     * 指定した{@linkplain HttpServletRequest}よりセッションIDを返す<br>
     * {@linkplain WebUtils#getSessionId}のラッパーメソッド
     *
     * @param request
     *     現在処理中のHTTPリクエスト
     * @return セッションID
     */
    public String getSessionId(HttpServletRequest request) {
        return WebUtils.getSessionId(request);
    }

}
