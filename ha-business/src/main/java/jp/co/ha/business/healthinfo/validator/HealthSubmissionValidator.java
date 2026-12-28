package jp.co.ha.business.healthinfo.validator;

import static jp.co.ha.business.exception.DashboardErrorCode.ILLEGAL_ACCESS_ERROR;

import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.ResultType;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.BaseException;

/**
 * 登録対象と登録結果の所有者を確認する。
 *
 * @version 1.0.0
 */
public final class HealthSubmissionValidator {

    /** インスタンス化を禁止する。 */
    private HealthSubmissionValidator() {
    }

    /**
     * 登録結果がログイン中の本人に属することを確認する。
     *
     * @param response
     *     登録結果
     * @param seqUserId
     *     ユーザID
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public static void verifyOwner(HealthInfoRegistApiResponse response, Long seqUserId) throws BaseException {
        if (ResultType.SUCCESS != response.getResultType()
                || response.getDashboardUserResponse() == null
                || !seqUserId.equals(response.getDashboardUserResponse().seqUserId())) {
            throw new BusinessException(ILLEGAL_ACCESS_ERROR, "登録結果の所有者を確認できません");
        }
    }

    /**
     * 一括登録の各行の所有者を検証する。
     *
     * @param csvSeqUserId
     *     ファイルのユーザID
     * @param seqUserId
     *     認証済みのユーザID
     * @param line
     *     1から始まるデータ行番号
     * @throws RowOwnerMismatchException
     *     行のユーザIDが認証済みのユーザIDと一致しない場合
     */
    public static void verifyRow(String csvSeqUserId, Long seqUserId, int line) throws RowOwnerMismatchException {
        if (!String.valueOf(seqUserId).equals(csvSeqUserId)) {
            throw new RowOwnerMismatchException(line);
        }
    }

    /**
     * 一括登録で本人と異なるユーザIDを検出した行番号を、入力値を含めずに伝える。
     *
     * @version 1.0.0
     */
    public static final class RowOwnerMismatchException extends BusinessException {

        /** シリアルバージョンUID */
        private static final long serialVersionUID = 1L;
        /** 1から始まるデータ行番号 */
        private final int line;

        /**
         * 本人と一致しなかった行を記録する。
         *
         * @param line
         *     1から始まるデータ行番号
         */
        private RowOwnerMismatchException(int line) {
            super(ILLEGAL_ACCESS_ERROR, line + "行目のユーザIDが不正です");
            this.line = line;
        }

        /**
         * 本人と一致しなかった行番号を返す。
         *
         * @return 1から始まるデータ行番号
         */
        public int getLine() {
            return line;
        }
    }
}
