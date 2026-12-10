package jp.co.ha.business.api.healthinfoapp.service;

import static jp.co.ha.business.exception.ApiErrorCode.API_EXEC_ERROR;
import static jp.co.ha.business.exception.DashboardErrorCode.ACCOUNT_ILLEGAL;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.transaction.support.DefaultTransactionDefinition;

import jp.co.ha.business.api.healthinfoapp.request.BaseAppApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.api.healthinfoapp.service.impl.HealthInfoReferenceServiceImpl;
import jp.co.ha.business.api.healthinfoapp.service.impl.HealthInfoRegistServiceImpl;
import jp.co.ha.business.component.UserComponent;
import jp.co.ha.business.db.crud.read.UserSearchService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.User;

/**
 * 登録・照会の双方がAPI利用可能ユーザの検索結果を使って利用判定することを確認する。
 *
 * @version 1.0.0
 */
public class CommonServiceTest {

    /** 利用可能なテストユーザに設定する64桁のAPIキー。 */
    private static final String API_KEY = "0123456789abcdef".repeat(4);

    /**
     * API利用可能なユーザの検索結果が空の場合、アカウントエラーになることを確認する。
     *
     * @param apiType
     *     利用判定を実行するAPIの種別
     */
    @ParameterizedTest
    @EnumSource(ApiType.class)
    void rejectsUsersExcludedByTheApiEligibilitySearch(ApiType apiType) {
        UserSearchService search = mock(UserSearchService.class);
        when(search.findApiUsableById(1L)).thenReturn(Optional.empty());
        CommonService service = service(apiType, search);

        BusinessException error = assertThrows(BusinessException.class,
                () -> checkRequest(apiType, service, API_KEY));

        assertEquals(ACCOUNT_ILLEGAL, error.getErrorCode());
        assertEquals("ユーザ情報が存在しません seqUserId:1", error.getDetail());
        verify(search).findApiUsableById(1L);
        verify(search, never()).findById(any());
    }

    /**
     * 利用可能なユーザのAPIキーが一致する場合にリクエストを受け付けることを確認する。
     *
     * @param apiType
     *     利用判定を実行するAPIの種別
     */
    @ParameterizedTest
    @EnumSource(ApiType.class)
    void acceptsMatchingApiKeyForEligibleUser(ApiType apiType) {
        UserSearchService search = searchWithEligibleUser();

        assertDoesNotThrow(() -> checkRequest(apiType, service(apiType, search), API_KEY));

        verify(search).findApiUsableById(1L);
        verify(search, never()).findById(any());
    }

    /**
     * 利用可能なユーザでもAPIキーが一致しなければリクエストを拒否することを確認する。
     *
     * @param apiType
     *     利用判定を実行するAPIの種別
     */
    @ParameterizedTest
    @EnumSource(ApiType.class)
    void rejectsMismatchedApiKeyForEligibleUser(ApiType apiType) {
        UserSearchService search = searchWithEligibleUser();

        ApiException error = assertThrows(ApiException.class,
                () -> checkRequest(apiType, service(apiType, search), "f".repeat(64)));

        assertEquals(API_EXEC_ERROR, error.getErrorCode());
    }

    /**
     * 決められたAPIキーを持つユーザを返すように検索サービスを設定する。
     *
     * @return 利用可能なユーザを返す検索サービスのモック
     */
    private UserSearchService searchWithEligibleUser() {
        UserSearchService search = mock(UserSearchService.class);
        User user = new User();
        user.setSeqUserId(1L);
        user.setApiKey(API_KEY);
        when(search.findApiUsableById(1L)).thenReturn(Optional.of(user));
        return search;
    }

    /**
     * ユーザ検索サービスを注入した登録または照会サービスを用意する。
     *
     * @param apiType
     *     検証対象のAPIの種別
     * @param search
     *     利用可能なユーザを検索するサービス
     * @return 指定したAPI種別のサービス
     */
    private CommonService service(ApiType apiType, UserSearchService search) {
        UserComponent component = new UserComponent(null, null, search, null, null, null,
                null, null, null, null, null, new DefaultTransactionDefinition());
        return apiType == ApiType.REGIST
                ? new HealthInfoRegistServiceImpl(component, null, null, null, null)
                : new HealthInfoReferenceServiceImpl(component, null);
    }

    /**
     * 指定のAPI種別に対応するリクエストを作り、利用判定を実行する。
     *
     * @param apiType
     *     登録または照会の種別
     * @param service
     *     利用判定を行う対象サービス
     * @param apiKey
     *     リクエストに設定するAPIキー
     * @throws BaseException
     *     利用判定でリクエストが拒否された場合
     */
    private void checkRequest(ApiType apiType, CommonService service, String apiKey)
            throws BaseException {
        BaseAppApiRequest request = apiType == ApiType.REGIST
                ? new HealthInfoRegistApiRequest() : new HealthInfoReferenceApiRequest();
        request.setSeqUserId(1L);
        request.setApiKey(apiKey);
        if (apiType == ApiType.REGIST) {
            ((HealthInfoRegistServiceImpl) service)
                    .checkRequest((HealthInfoRegistApiRequest) request);
        } else {
            ((HealthInfoReferenceServiceImpl) service)
                    .checkRequest((HealthInfoReferenceApiRequest) request);
        }
    }

    /**
     * 利用判定の検証対象となる健康情報APIの種別。
     *
     * @version 1.0.0
     */
    private enum ApiType {
        /** 健康情報登録API。 */
        REGIST,
        /** 健康情報照会API。 */
        REFERENCE
    }
}
