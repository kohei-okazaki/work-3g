package jp.co.ha.business.exception;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import jp.co.ha.business.food.FoodSelectionException;
import jp.co.ha.business.food.FoodSelectionException.Reason;
import jp.co.ha.business.recovery.RecoveryDeniedException;
import jp.co.ha.business.user.exception.InvalidRootUserInput;
import jp.co.ha.business.workout.WorkoutException;
import jp.co.ha.common.exception.BaseRuntimeException;
import jp.co.ha.common.exception.CommonErrorCode;

/**
 * 業務例外のエラー情報と、呼び出し元が利用するメッセージ・理由の互換性を検証する。
 *
 * @version 1.0.0
 */
public class BusinessExceptionContractTest {

    /** 運動と管理者入力では、利用者に伝える固定文言だけをメッセージとして返す。 */
    @Test
    void preservesInputMessages() {
        var cause = new IllegalArgumentException("変換元の詳細");
        BaseRuntimeException workout = new WorkoutException("記録内容を入力してください。", cause);
        assertSame(CommonErrorCode.VALIDATE_ERROR, workout.getErrorCode());
        assertSame(cause, workout.getCause());
        assertEquals("記録内容を入力してください。", workout.getDetail());
        assertEquals(workout.getDetail(), workout.getMessage());

        var invalid = new InvalidRootUserInput("password does not meet policy");
        assertSame(CommonErrorCode.VALIDATE_ERROR, invalid.getErrorCode());
        assertEquals("password does not meet policy", invalid.getDetail());
        assertEquals(invalid.getDetail(), invalid.getMessage());
    }

    /** 食品選択の理由は入力値や変換例外の本文と分離する。 */
    @Test
    void preservesFoodSelectionReasons() {
        for (var reason : Reason.values()) {
            var selection = new FoodSelectionException(reason);
            assertSame(reason, selection.reason());
            assertSame(CommonErrorCode.VALIDATE_ERROR, selection.getErrorCode());
            assertEquals(reason.name(), selection.getDetail());
            assertNull(selection.getMessage());
        }
        var cause = new IllegalArgumentException("変換元の詳細");
        var failure = new FoodSelectionException(Reason.INVALID, cause);
        assertSame(cause, failure.getCause());
        assertEquals("INVALID", failure.getDetail());
        assertNull(failure.getMessage());
    }

    /** 回復拒否は個別の理由、入力値、認証情報を返さない。 */
    @Test
    void keepsRecoveryDenialGeneric() {
        var denied = new RecoveryDeniedException();
        assertSame(DashboardErrorCode.ILLEGAL_ACCESS_ERROR, denied.getErrorCode());
        assertEquals("再設定を続けられません。", denied.getDetail());
        assertNull(denied.getMessage());
        assertNull(denied.getCause());
    }

    /** 日次回数と月間予算は、既存メッセージと上限種別を保ったまま別のコードで通知する。 */
    @Test
    void distinguishesAnalysisLimits() {
        var daily = new AiHealthLimitException(false);
        assertFalse(daily.monthly());
        assertSame(BusinessErrorCode.AI_HEALTH_DAILY_LIMIT, daily.getErrorCode());
        assertEquals("利用枠または試行の更新条件が一致しません", daily.getMessage());
        assertEquals(daily.getMessage(), daily.getDetail());
        var monthly = new AiHealthLimitException(true);
        assertTrue(monthly.monthly());
        assertSame(BusinessErrorCode.AI_HEALTH_MONTHLY_BUDGET, monthly.getErrorCode());
        assertEquals("月間予算を確保できません", monthly.getMessage());
        assertEquals(monthly.getMessage(), monthly.getDetail());
    }

    /** 新旧の業務エラーコードを内部値から復元し、API固有の値は業務コードとして扱わない。 */
    @Test
    void resolvesBusinessCodesByValue() {
        for (var code : BusinessErrorCode.values()) {
            assertSame(code, BusinessErrorCode.of(code.getValue()));
        }
        assertNull(BusinessErrorCode.of(ApiErrorCode.API_EXEC_ERROR.getValue()));
    }
}
