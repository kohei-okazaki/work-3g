package jp.co.ha.db.aspect;

import static jp.co.ha.common.exception.CommonErrorCode.UNEXPECTED_ERROR;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

import jp.co.ha.common.db.EntityCrypter;
import jp.co.ha.common.db.annotation.Entity;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.exception.SystemRuntimeException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.util.DateTimeUtil;

/**
 * マッパーの操作に応じて日時の設定、エンティティの暗号化・復号、およびログ出力を行う。
 *
 * @version 1.0.0
 */
@Aspect
@Component
public class DataBaseCommonAspect {

    /** マッパーの入出力に含まれるエンティティをデバッグ時に記録するロガー。 */
    private static final Logger logger = LoggerFactory.getLogger(DataBaseCommonAspect.class);

    /** 暗号化対象としてマークされたフィールドを変換するコンポーネント。 */
    private final EntityCrypter entityCrypter;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param entityCrypter
     *     暗号化対象としてマークされたフィールドを変換するコンポーネント。
     */
    public DataBaseCommonAspect(EntityCrypter entityCrypter) {
        this.entityCrypter = entityCrypter;
    }

    /**
     * 更新処理の共通処理を行う
     * <ul>
     * <li>更新日時の更新</li>
     * <li>暗号化カラムの暗号化</li>
     * </ul>
     *
     * @param jp
     *     更新対象エンティティを引数に持つマッパー呼び出し
     * @throws BaseException
     *     更新前の共通処理に失敗した場合
     * @throws SystemRuntimeException
     *     更新日時の設定または暗号化対象フィールドの読み取り・更新に失敗した場合
     */
    @Before("@annotation(jp.co.ha.common.db.annotation.Update)")
    public void update(JoinPoint jp) throws BaseException {
        try {
            for (Object entity : jp.getArgs()) {
                if (isEntity(entity)) {
                    for (Method m : entity.getClass().getDeclaredMethods()) {
                        if ("setUpdateDate".equals(m.getName())) {
                            // 更新日時の設定
                            m.invoke(entity, DateTimeUtil.getSysDate());
                        }
                    }
                    entityCrypter.encrypt(entity);
                    logger.debugBean(entity);
                }
            }
        } catch (IllegalAccessException | IllegalArgumentException
                | InvocationTargetException e) {
            throw new SystemRuntimeException(UNEXPECTED_ERROR, "setterの実行に失敗しました", e);
        }
    }

    /**
     * 登録処理の共通処理を行う
     * <ul>
     * <li>更新日時の設定</li>
     * <li>登録日時の設定</li>
     * <li>暗号化カラムの暗号化</li>
     * </ul>
     *
     * @param jp
     *     登録対象エンティティを引数に持つマッパー呼び出し
     * @throws BaseException
     *     登録日時または更新日時の設定に失敗した場合
     * @throws SystemRuntimeException
     *     暗号化対象フィールドの読み取り・更新に失敗した場合
     */
    @Before("@annotation(jp.co.ha.common.db.annotation.Insert)")
    public void insert(JoinPoint jp) throws BaseException {
        try {
            for (Object entity : jp.getArgs()) {
                if (isEntity(entity)) {
                    for (Method m : entity.getClass().getDeclaredMethods()) {
                        if ("setRegDate".equals(m.getName())
                                || "setUpdateDate".equals(m.getName())) {
                            // 登録日時/更新日時の設定
                            m.invoke(entity, DateTimeUtil.getSysDate());
                        }
                    }
                    entityCrypter.encrypt(entity);
                    logger.debugBean(entity);
                }
            }
        } catch (IllegalAccessException | IllegalArgumentException
                | InvocationTargetException e) {
            throw new SystemException(UNEXPECTED_ERROR, "setterの実行に失敗しました", e);
        }
    }

    /**
     * 検索処理の共通処理を行う
     * <ul>
     * <li>暗号化カラムの復号</li>
     * </ul>
     *
     * @param pjp
     *     実行対象の検索マッパー呼び出し
     * @return 検索結果。エンティティが含まれる場合は暗号化対象フィールドを復号した結果
     * @throws Throwable
     *     検索マッパーの実行、または暗号化対象フィールドの復号に失敗した場合
     */
    @SuppressWarnings("unchecked")
    @Around("@annotation(jp.co.ha.common.db.annotation.Select)")
    public Object select(ProceedingJoinPoint pjp) throws Throwable {

        Object o = pjp.proceed();
        if (BeanUtil.isNull(o)) {
            // select結果がない場合
            return o;
        }
        if (o instanceof List) {
            List<Object> list = (List<Object>) o;
            for (Object entity : list) {
                if (isEntity(entity)) {
                    entityCrypter.decrypt(entity);
                    logger.debugBean(entity);
                }
            }
        } else {
            if (isEntity(o)) {
                entityCrypter.decrypt(o);
                logger.debugBean(o);
            } else if (o instanceof Optional<?>) {
                if (((Optional<Object>) o).isPresent()
                        && isEntity(((Optional<Object>) o).get())) {
                    Object object = ((Optional<Object>) o).get();
                    entityCrypter.decrypt(object);
                    logger.debugBean(object);
                }
            }
        }
        return o;
    }

    /**
     * 削除処理の引数に含まれるエンティティをデバッグログに記録する。
     *
     * @param jp
     *     削除対象エンティティを引数に持つマッパー呼び出し
     */
    @Before("@annotation(jp.co.ha.common.db.annotation.Delete)")
    public void delete(JoinPoint jp) {
        Stream.of(jp.getArgs()).filter(e -> isEntity(e)).forEach(e -> logger.debugBean(e));
    }

    /**
     * 指定したentityがEntityかどうか判定する<br>
     * <ul>
     * <li>Entityの場合、true</li>
     * <li>それ以外の場合、false</li>
     * </ul>
     *
     * @param entity
     *     検査Entity
     * @return 判定結果
     */
    private boolean isEntity(Object entity) {
        return entity.getClass().isAnnotationPresent(Entity.class);
    }

}
