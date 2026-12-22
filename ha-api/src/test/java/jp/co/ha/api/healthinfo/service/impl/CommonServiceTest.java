package jp.co.ha.api.healthinfo.service.impl;

import static org.springframework.beans.BeanUtils.*;
import static jp.co.ha.business.exception.ApiErrorCode.*;
import static jp.co.ha.business.exception.DashboardErrorCode.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.HexFormat;
import java.util.Optional;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import jp.co.ha.api.healthinfo.service.BaseAppApiService;
import jp.co.ha.business.api.healthinfoapp.request.BaseAppApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoReferenceApiRequest;
import jp.co.ha.business.api.healthinfoapp.request.HealthInfoRegistApiRequest;
import jp.co.ha.business.db.crud.DashboardUserInfoSearchService;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.healthinfo.calculator.HealthMeasurementCalculator;
import jp.co.ha.business.healthinfo.service.impl.HealthApiAccessServiceImpl;
import jp.co.ha.business.healthinfo.service.impl.HealthRecordServiceImpl;
import jp.co.ha.business.healthinfo.service.impl.HealthRegistrationServiceImpl;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.business.user.service.impl.DashboardUserServiceImpl;
import jp.co.ha.common.exception.ApiException;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.db.entity.DashboardUserInfo;
import jp.co.ha.db.mapper.HealthApiKeyMapper;
import jp.co.ha.business.healthinfo.service.impl.HealthApiKeyDigest;

/**
 * 登録・照会の双方がAPI利用可能ユーザの検索結果を使って利用判定することを確認する。
 *
 * @version 1.0.0
 */
public class CommonServiceTest {

    /** 利用可能なテストユーザに設定する64桁のAPIキー。 */
    private static final String API_KEY = "0123456789abcdef".repeat(4);

    /**
     * API利用可能なユーザの検索結果が空の場合、一般利用者エラーになることを確認する。
     *
     * @param apiType
     *     利用判定を実行するAPIの種別
     */
    @ParameterizedTest
    @EnumSource(ApiType.class)
    void rejectsUsersExcludedByTheApiEligibilitySearch(ApiType apiType) {
        DashboardUserInfoSearchService search = mock(DashboardUserInfoSearchService.class);
        when(search.findApiUsableById(1L)).thenReturn(Optional.empty());
        BaseAppApiService<?, ?> service = service(apiType, search);

        BusinessException error = assertThrows(BusinessException.class,
                () -> checkRequest(apiType, service, API_KEY));

        assertEquals(DASHBOARD_USER_ILLEGAL, error.getErrorCode());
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
        DashboardUserInfoSearchService search = searchWithEligibleUser();

        assertDoesNotThrow(
                () -> checkRequest(apiType, service(apiType, search), API_KEY));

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
        DashboardUserInfoSearchService search = searchWithEligibleUser();

        ApiException error = assertThrows(ApiException.class,
                () -> checkRequest(apiType, service(apiType, search), "f".repeat(64)));

        assertEquals(API_EXEC_ERROR, error.getErrorCode());
    }

    /**
     * 決められたAPIキーを持つユーザを返すように検索サービスを設定する。
     *
     * @return 利用可能なユーザを返す検索サービスのモック
     */
    private DashboardUserInfoSearchService searchWithEligibleUser() {
        DashboardUserInfoSearchService search = mock(DashboardUserInfoSearchService.class);
        DashboardUserInfo user = new DashboardUserInfo();
        user.setSeqUserId(1L);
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
    private BaseAppApiService<?, ?> service(ApiType apiType, DashboardUserInfoSearchService search) {
        var keys = mock(HealthApiKeyMapper.class);
        when(keys.findExternalDigest(1L)).thenReturn(HexFormat.of().formatHex(HealthApiKeyDigest.of(API_KEY)));
        DashboardUserService component =
                new DashboardUserServiceImpl(null, null, search, null, null, null, null, null, null);
        var access = instantiateClass(getResolvableConstructor(HealthApiAccessServiceImpl.class),
                component, keys);
        return apiType == ApiType.REGIST
                ? new HealthInfoRegistApiServiceImpl(access,
                        new HealthRegistrationServiceImpl(null,
                                new HealthMeasurementCalculator(null, null), null))
                : new HealthInfoReferenceApiServiceImpl(access,
                        new HealthRecordServiceImpl(null));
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
    private void checkRequest(ApiType apiType, BaseAppApiService<?, ?> service, String apiKey)
            throws BaseException {
        BaseAppApiRequest request = apiType == ApiType.REGIST
                ? new HealthInfoRegistApiRequest()
                : new HealthInfoReferenceApiRequest();
        request.setSeqUserId(1L);
        request.setApiKey(apiKey);
        if (apiType == ApiType.REGIST) {
            ((HealthInfoRegistApiServiceImpl) service)
                    .checkRequest((HealthInfoRegistApiRequest) request);
        } else {
            ((HealthInfoReferenceApiServiceImpl) service)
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
