package jp.co.ha.root.contents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

import jp.co.ha.business.component.InquiryComponent.Status;
import jp.co.ha.root.contents.healthinfo.request.HealthInfoEditApiRequest;
import jp.co.ha.root.contents.inquiry.request.InquiryEditApiRequest;
import jp.co.ha.root.contents.news.request.NewsEditApiRequest;
import jp.co.ha.root.contents.news.request.NewsEntryApiRequest;
import jp.co.ha.root.contents.note.request.NoteDeleteApiRequest;
import jp.co.ha.root.contents.note.request.NoteEntryApiRequest;
import jp.co.ha.root.contents.user.request.UserEditApiRequest;
import jp.co.ha.root.type.RootApiResult;
import jp.co.ha.root.type.RootRoleType;

/**
 * 管理者APIのJSON入力名、ロールコード、主要な制約を検証する。
 *
 * @version 1.0.0
 */
public class RootRequestContractTest {

    /** 管理者APIのJSON入出力を再現するためのJacksonマッパー */
    private final JsonMapper MAPPER = JsonMapper.builder().build();

    /**
     * 管理者編集のロールコード、フラグ、日付を既存のJSONから読み取る。
     */
    @Test
    void bindsRoleCodesAndPasswordExpiry() {
        UserEditApiRequest request = MAPPER.readValue("""
                {"roles":["00","01","02"],"delete_flag":true,
                 "password_expire":"2027/01/03","remarks":"fixture","future_field":42}
                """, UserEditApiRequest.class);

        assertEquals(List.of(RootRoleType.ADMIN, RootRoleType.REF, RootRoleType.ENTRY),
                request.getRoles());
        assertTrue(request.isDeleteFlag());
        assertEquals(LocalDate.of(2027, 1, 3), request.getPasswordExpire());
        assertEquals("fixture", request.getRemarks());
        assertNull(RootRoleType.of("99"));
    }

    /** ロールの空リストを拒否し、未送信の削除フラグは既存どおりfalseとする。 */
    @Test
    void rejectsEmptyRolesWhileAllowingOmittedDeleteFlag() {
        String expiry = LocalDate.now().plusDays(1).format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        UserEditApiRequest request = MAPPER.readValue("""
                {"roles":[],"password_expire":"%s"}
                """.formatted(expiry),
                UserEditApiRequest.class);

        assertEquals(List.of(), request.getRoles());
        assertFalse(request.isDeleteFlag());
        assertEquals(Set.of("roles is required"), validationMessages(request));
    }

    /**
     * 結果コードが成功と失敗にそれぞれ対応することを確認する。
     *
     * @param code
     *     APIの結果コード
     * @param expected
     *     対応する結果
     */
    @ParameterizedTest
    @CsvSource({ "0,SUCCESS", "1,FAILURE" })
    void resolvesResultCode(String code, RootApiResult expected) {
        assertEquals(expected, RootApiResult.of(code));
        assertNull(RootApiResult.of("99"));
    }

    /**
     * 健康情報の小数が値を保持し、負数の身長が制約違反となることを確認する。
     */
    @Test
    void preservesDecimalInputAndValidatesPositiveHeight() {
        HealthInfoEditApiRequest request = MAPPER.readValue("""
                {"seq_user_id":42,"height":-0.1,"weight":69.75}
                """, HealthInfoEditApiRequest.class);

        assertEquals(42L, request.getSeqUserId());
        assertEquals(new BigDecimal("69.75"), request.getWeight());
        assertEquals(Set.of("height is positive"), validationMessages(request));
    }

    /**
     * 有効な問い合わせステータスを受け付け、未知のコードは必須制約で拒否する。
     */
    @Test
    void validatesInquiryStatusCode() {
        InquiryEditApiRequest valid = MAPPER.readValue("""
                {"status":"01","seq_login_id":42}
                """, InquiryEditApiRequest.class);
        InquiryEditApiRequest invalid = MAPPER.readValue("""
                {"status":"99","seq_login_id":42}
                """, InquiryEditApiRequest.class);

        assertEquals(Status.IN_PROGRESS, valid.getStatus());
        assertEquals(42L, valid.getSeqRootLoginInfoId());
        assertTrue(validationMessages(valid).isEmpty());
        assertEquals(Set.of("status is required"), validationMessages(invalid));
    }

    /**
     * 30バイトちょうどのタイトルを受け付け、超過すると制約エラーとなる。
     *
     * @param size
     *     ASCIIタイトルのバイト長
     * @param valid
     *     タイトルが有効かどうか
     */
    @ParameterizedTest
    @CsvSource({ "30,true", "31,false" })
    void validatesNoteTitleAtByteBoundary(int size, boolean valid) {
        NoteEntryApiRequest request = MAPPER.readValue("""
                {"seq_login_id":42,"title":"%s","detail":"fixture"}
                """.formatted("a".repeat(size)), NoteEntryApiRequest.class);

        assertEquals(42L, request.getSeqRootLoginInfoId());
        assertEquals(valid ? Set.of() : Set.of("title must be at most 30 UTF-8 bytes"),
                validationMessages(request));
    }

    /**
     * URIで対象を指定するメモ削除用モデルは追加フィールドを許容する。
     */
    @Test
    void allowsForwardCompatibleFieldsForNoteDeletionModel() {
        assertNotNull(MAPPER.readValue("""
                {"future_field":42}
                """, NoteDeleteApiRequest.class));
    }

    /**
     * 登録時のタグに必須項目を求め、編集時は既存のタグ入力形式を受け付ける。
     */
    @Test
    void validatesRequiredFieldsInNewNewsTag() {
        String input = """
                {"title":"お知らせ","date":"2026/01/02","detail":"fixture",
                 "tag":{"color":"blue","future_field":42}}
                """;
        NewsEntryApiRequest entry = MAPPER.readValue(input, NewsEntryApiRequest.class);
        NewsEditApiRequest edit = MAPPER.readValue(input, NewsEditApiRequest.class);

        assertEquals("blue", entry.getTag().getColor());
        assertEquals("blue", edit.getTag().getColor());
        assertEquals(Set.of("name is required"), validationMessages(entry));
        assertTrue(validationMessages(edit).isEmpty());
    }

    /**
     * バリデーション実装が返したメッセージを順序に依存せず照合できる形にする。
     *
     * @param request
     *     検証するAPIリクエスト
     * @return 検証違反のメッセージの集合
     */
    private Set<String> validationMessages(Object request) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            return factory.getValidator().validate(request).stream()
                    .map(ConstraintViolation::getMessage)
                    .collect(Collectors.toSet());
        }
    }
}
