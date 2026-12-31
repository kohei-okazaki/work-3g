package jp.co.ha.business.component;

import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import jp.co.ha.business.exception.BusinessErrorCode;
import jp.co.ha.common.exception.BaseRuntimeException;

/**
 * 利用者と管理者の関連レコードをまとめて書き込み、処理中とコミット時の失敗を呼び出し元に伝える。
 *
 * @version 1.0.0
 */
@Component
public class UserWriteTransaction {

    /** ユーザ関連の書き込みに共通する伝播属性と分離レベルを持つテンプレート。 */
    private final TransactionTemplate transactionTemplate;

    /**
     * ユーザ書き込み用の設定をコピーし、このコンポーネントで使うテンプレートを初期化する。
     *
     * @param transactionTemplate
     *     利用者と管理者の関連レコードをまとめて書き込むテンプレート
     */
    public UserWriteTransaction(
            @Qualifier("userWriteTransactionTemplate") TransactionTemplate transactionTemplate) {
        this.transactionTemplate = new TransactionTemplate(
                transactionTemplate.getTransactionManager(), transactionTemplate);
    }

    /**
     * 関連レコードの書き込みを実行し、処理中やコミット時の失敗原因を呼び出し元へ伝える。
     *
     * @param <T>
     *     処理結果の型
     * @param work
     *     同じトランザクションで実行する処理
     * @return 処理結果
     * @throws WriteFailure
     *     処理中またはコミット時に失敗した場合
     */
    @SuppressWarnings("unused")
    public <T> T execute(Callable<T> work) {
        var readyToCommit = new AtomicBoolean();
        try {
            return transactionTemplate.execute(status -> {
                try {
                    T result = work.call();
                    readyToCommit.set(true);
                    return result;
                } catch (Exception e) {
                    // チェック例外でもSpringがロールバックできるようにする。
                    throw new WriteFailure(e);
                }
            });
        } catch (RuntimeException e) {
            // 開始・ロールバック自体の失敗は従来どおり共通例外処理に伝える。
            if (readyToCommit.get()) {
                throw new WriteFailure(e);
            }
            throw e;
        }
    }

    /**
     * 書き込み処理中またはコミット時の失敗を、業務エラーに変換するために通知する例外。
     *
     * @version 1.0.0
     */
    public static class WriteFailure extends BaseRuntimeException {

        /** シリアルバージョンUID。 */
        private static final long serialVersionUID = 1L;

        /**
         * 業務エラー変換に使う元の例外を保持する。
         *
         * @param cause
         *     書き込み処理またはコミットの失敗原因
         */
        private WriteFailure(Exception cause) {
            super(BusinessErrorCode.USER_WRITE_ERROR, "ユーザ情報の保存に失敗しました", cause);
        }

        @Override
        public Exception getCause() {
            return (Exception) super.getCause();
        }
    }
}
