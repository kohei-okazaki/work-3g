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
     * @param id
     *     利用者 ID
     * @throws BaseException
     *     業務処理に失敗した場合
     */
    public static void verifyOwner(HealthInfoRegistApiResponse response, Long id) throws BaseException {
        if (ResultType.SUCCESS != response.getResultType()
                || response.getAccount() == null
                || !id.equals(response.getAccount().getSeqUserId())) {
            throw new BusinessException(ILLEGAL_ACCESS_ERROR, "登録結果の所有者を確認できません");
        }
    }

    /**
     * 一括登録の各行の所有者を検証する。
     *
     * @param owner
     *     ファイルのユーザー ID
     * @param id
     *     認証済みのユーザー ID
     * @param line
     *     1から始まるデータ行番号
     * @throws RowOwnerMismatchException
     *     行のユーザIDが認証済みのユーザIDと一致しない場合
     */
    public static void verifyRow(String owner, Long id, int line) throws RowOwnerMismatchException {
        if (!String.valueOf(id).equals(owner)) {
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
