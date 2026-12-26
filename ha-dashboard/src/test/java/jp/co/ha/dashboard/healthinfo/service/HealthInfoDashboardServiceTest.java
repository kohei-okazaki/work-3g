package jp.co.ha.dashboard.healthinfo.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.beans.BeanUtils.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.data.domain.PageRequest;
import org.springframework.ui.ExtendedModelMap;

import jp.co.ha.business.api.healthinfoapp.response.BaseAppApiResponse.DashboardUserResponse;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse.HealthInfo;
import jp.co.ha.business.api.healthinfoapp.response.HealthInfoRegistApiResponse;
import jp.co.ha.business.db.crud.HealthInfoSearchService;
import jp.co.ha.business.dto.HealthInfoReferenceDto;
import jp.co.ha.business.exception.BusinessException;
import jp.co.ha.business.exception.DashboardErrorCode;
import jp.co.ha.business.healthinfo.dto.HealthInfoDto;
import jp.co.ha.business.healthinfo.dto.HealthInfoRefDetailDto;
import jp.co.ha.business.healthinfo.service.impl.HealthHistoryServiceImpl;
import jp.co.ha.business.healthinfo.service.impl.HealthInfoCalcServiceImpl;
import jp.co.ha.business.healthinfo.service.impl.HealthSubmissionServiceImpl;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.business.user.service.DashboardUserService;
import jp.co.ha.common.aws.AwsSesComponent.MailTemplateKey;
import jp.co.ha.common.aws.AwsSesComponent;
import jp.co.ha.common.db.SelectOption;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.validator.BeanValidator;
import jp.co.ha.dashboard.healthinfo.dto.HealthInfoCsvUploadModel;
import jp.co.ha.dashboard.healthinfo.service.impl.HealthInfoFileRegistServiceImpl;
import jp.co.ha.dashboard.healthinfo.service.impl.HealthInfoMailServiceImpl;
import jp.co.ha.dashboard.healthinfo.service.impl.HealthInfoRefDetailServiceImpl;
import jp.co.ha.dashboard.healthinfo.service.impl.HealthInfoReferenceServiceImpl;
import jp.co.ha.dashboard.healthinfo.service.impl.HealthInfoRegistServiceImpl;
import jp.co.ha.db.dto.CompositeHealthInfo;
import jp.co.ha.db.entity.DashboardUserInfo;

/**
 * 健康情報の画面、CSV、検索と通知用のサービス契約を検証する。
 *
 * @version 1.0.0
 */
public class HealthInfoDashboardServiceTest {

    /** このテストの検証に使うファクトリー。 */
    private ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();

    /** テスト実行後にバリデーションのリソースを解放する。 */
    @AfterEach
    void closeValidatorFactory() {
        validatorFactory.close();
    }

    /**
     * 体重変化の大きさとステータスを登録完了画面へ渡すことを確認する。
     */
    @Test
    void addsWeightChangeToTheRegistrationModel() {
        HealthInfoRegistService service =
                instantiateClass(getResolvableConstructor(HealthInfoRegistServiceImpl.class),
                        null, new HealthInfoCalcServiceImpl(),
                        new HealthSubmissionServiceImpl(null, null, null, null), null, null, null);
        var previous = new jp.co.ha.db.entity.HealthInfo();
        previous.setWeight(new BigDecimal("70.0"));
        var current = new HealthInfoDto(new BigDecimal("170"), new BigDecimal("68.5"));
        var model = new ExtendedModelMap();

        service.addModel(model, current, previous);

        assertEquals(new BigDecimal("70.0"), model.getAttribute("beforeWeight"));
        var difference = assertInstanceOf(BigDecimal.class,
                model.getAttribute("diffWeight"));
        assertEquals(new BigDecimal("1.5"), difference);
        assertEquals("10", model.getAttribute("resultMessage"));
    }

    /**
     * 詳細検索が健康情報IDとユーザIDを使い、取得した日時を画面向けに変換することを確認する。
     */
    @Test
    void returnsFormattedDetailOrEmptyWhenMissing() {
        var search = mock(HealthInfoSearchService.class);
        HealthInfoRefDetailService service =
                instantiateClass(getResolvableConstructor(HealthInfoRefDetailServiceImpl.class),
                        new HealthHistoryServiceImpl(search, null));
        var query = new HealthInfoRefDetailDto();
        query.setSeqUserId(4L);
        query.setSeqHealthInfoId(17L);
        assertTrue(service.getHealthInfoRefDetailDto(query).isEmpty());

        var detail = new CompositeHealthInfo(17L, 4L, null, null, null, null,
                LocalDateTime.of(2026, 1, 2, 3, 4, 5), null, null, null, null, null, null, null);
        when(search.findHealthInfoDetail(17L, 4L)).thenReturn(detail);
        var result = service.getHealthInfoRefDetailDto(query).orElseThrow();

        assertEquals(17L, result.getSeqHealthInfoId());
        assertEquals("2026/01/02 03:04:05", result.getHealthInfoRegDate());
    }

    /**
     * 日付単独指定を同日の開始時刻と終了時刻に広げ、件数取得と一覧取得で共有することを確認する。
     *
     * @throws BaseException
     *     照会に失敗した場合
     */
    @Test
    void usesTheSameWholeDayForCountAndPagedSearch() throws BaseException {
        var search = mock(HealthInfoSearchService.class);
        HealthInfoReferenceService service =
                instantiateClass(getResolvableConstructor(HealthInfoReferenceServiceImpl.class),
                        new HealthHistoryServiceImpl(search, null),
                        null, null, null, null, null, null);
        var query = new HealthInfoReferenceDto();
        query.setHealthInfoRegDateSelectFlag("1");
        LocalDate date = LocalDate.of(2026, 1, 2);
        query.setFromHealthInfoRegDate(date);
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = date.atTime(23, 59, 59);

        when(search.countBySeqUserIdBetweenHealthInfoRegDate(4L, start, end))
                .thenReturn(1L);
        jp.co.ha.db.entity.HealthInfo row = new jp.co.ha.db.entity.HealthInfo();
        row.setSeqHealthInfoId(17L);
        row.setHealthInfoRegDate(date.atTime(10, 20, 30));
        when(search.findBySeqUserIdBetweenHealthInfoRegDate(eq(4L), eq(start), eq(end),
                any(SelectOption.class))).thenReturn(List.of(row));

        assertEquals(1L, service.getCount(query, 4L));
        var result = service.getHealthInfoResponseList(query, 4L, PageRequest.of(0, 10))
                .getFirst();
        assertEquals(17L, result.getSeqHealthInfoId());
        assertEquals("2026/01/02 10:20:30", result.getHealthInfoRegDate());
        assertEquals(date, result.getFromHealthInfoRegDate());
    }

    /**
     * 本人の行はすべて受け入れ、異なるユーザIDがあれば最初の行番号を返す。
     *
     * @param first
     *     先頭行のユーザID
     * @param second
     *     中間行のユーザID
     * @param third
     *     最終行のユーザID
     * @param invalidLine
     *     最初の不正行番号。全行が本人なら0
     * @throws BaseException
     *     本人の行の検証に失敗した場合
     */
    @ParameterizedTest
    @CsvSource({ "4,4,4,0", "9,4,4,1", "4,9,4,2", "4,4,9,3", "4,9,8,2" })
    void checksCsvOwnersInOrder(String first, String second, String third, int invalidLine)
            throws BaseException {
        HealthInfoFileRegistService service =
                instantiateClass(getResolvableConstructor(HealthInfoFileRegistServiceImpl.class),
                        new HealthSubmissionServiceImpl(null, null, null, null),
                        new BeanValidator(validatorFactory.getValidator()), null, null);
        var rows = List.of(first, second, third).stream().map(id -> {
            var input = new HealthInfoCsvUploadModel();
            input.setSeqUserId(id);
            input.setHeight("170.0");
            input.setWeight("65.0");
            return input;
        }).toList();

        if (invalidLine == 0) {
            service.formatCheck(rows, 4L);
            return;
        }
        var error = assertThrows(BusinessException.class,
                () -> service.formatCheck(rows, 4L));
        assertEquals(DashboardErrorCode.ILLEGAL_ACCESS_ERROR, error.getErrorCode());
        assertEquals(invalidLine + "行目のユーザIDが不正です", error.getDetail());
    }

    /**
     * 公開 URL の未設定時は宛先を取得せずメールも送信しない。
     *
     * @throws BaseException
     *     メールの準備処理に失敗した場合
     */
    @Test
    void skipsMailWithoutDashboardUrl() throws BaseException {
        var users = mock(DashboardUserService.class);
        var ses = mock(AwsSesComponent.class);
        var properties = mock(HealthInfoProperties.class);
        when(properties.healthInfoDashboardUrl()).thenReturn("");
        new HealthInfoMailServiceImpl(users, ses, properties).sendHealthInfoMail(new HealthInfoRegistApiResponse());
        verifyNoInteractions(users, ses);
    }

    /**
     * 登録応答から宛先、計測値と詳細のURLをメールテンプレートに設定することを確認する。
     *
     * @throws BaseException
     *     メール送信の準備に失敗した場合
     */
    @Test
    void passesRegistrationValuesToTheEmailTemplate() throws BaseException {
        var userComponent = mock(DashboardUserService.class);
        var ses = mock(AwsSesComponent.class);
        var properties = mock(HealthInfoProperties.class);
        HealthInfoMailService service = new HealthInfoMailServiceImpl(userComponent, ses, properties);
        var user = new DashboardUserInfo();
        user.setMailAddress("member@example.test");
        when(userComponent.findById(4L)).thenReturn(Optional.of(user));
        when(properties.healthInfoDashboardUrl())
                .thenReturn("https://example.test/healthinfo");

        var response = new HealthInfoRegistApiResponse();
        response.setDashboardUserResponse(new DashboardUserResponse(4L));
        var info = new HealthInfo();
        info.setSeqHealthInfoId(17L);
        info.setHeight(new BigDecimal("170.5"));
        info.setWeight(new BigDecimal("65.2"));
        info.setBmi(new BigDecimal("22.4"));
        info.setStandardWeight(new BigDecimal("64.0"));
        info.setHealthInfoRegDate(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        response.setHealthInfo(info);

        service.sendHealthInfoMail(response);

        verify(ses).sendMail(eq(user.getMailAddress()), startsWith("健康情報登録完了メール"),
                eq(MailTemplateKey.HEALTHINFO_REGIST_TEMPLATE),
                eq(Map.of("userId", "4", "seqHealthInfoId", "17", "height", "170.5cm",
                        "weight", "65.2kg", "bmi", "22.4", "standardWeight", "64.0kg",
                        "healthInfoRegDate", "2026/01/02 03:04:05",
                        "url", "https://example.test/healthinfo")));
    }
}
