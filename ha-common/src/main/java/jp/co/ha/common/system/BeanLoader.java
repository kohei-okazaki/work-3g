package jp.co.ha.common.system;

import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.NoUniqueBeanDefinitionException;
import org.springframework.context.ApplicationContext;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.support.RequestContextUtils;

import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.BeanUtil;

/**
 * Bean読込クラス
 *
 * @version 1.0.0
 */
public class BeanLoader {

    /** Beanの検索失敗や候補の重複を記録するロガー。 */
    private static final Logger LOG = LoggerFactory.getLogger(BeanLoader.class);

    /** 型または名前でBeanを検索するSpringのコンテキスト。 */
    private static ApplicationContext context;

    /**
     * プライベートコンストラクタ
     */
    private BeanLoader() {
    }

    /**
     * Beanを取得
     *
     * @param <T>
     *     検索するBeanの型
     * @param clazz
     *     Beanの実装クラス
     * @return 型に該当するBean。取得できない場合は{@code null}
     */
    public static <T> T getBean(Class<T> clazz) {
        try {
            return getContext().getBean(clazz);
        } catch (NoUniqueBeanDefinitionException e) {
            LOG.warn("同一のBeanが登録されています" + clazz.getName(), e);
            return null;
        } catch (NoSuchBeanDefinitionException e) {
            LOG.warn(clazz.getName() + "のBeanの取得に失敗しました", e);
            return null;
        }
    }

    /**
     * ApplicationContextを返す
     *
     * @return Beanの検索に使用するSpringのコンテキスト
     */
    private static ApplicationContext getContext() {

        if (BeanUtil.notNull(context)) {
            return context;
        }
        ServletRequestAttributes sra = (ServletRequestAttributes) RequestContextHolder
                .currentRequestAttributes();
        context = RequestContextUtils.findWebApplicationContext(sra.getRequest());
        return context;
    }

    /**
     * ApplicationContextを設定する
     *
     * @param context
     *     Beanを検索するためのSpringのコンテキスト
     */
    public static void setContext(ApplicationContext context) {
        BeanLoader.context = context;
    }
}
