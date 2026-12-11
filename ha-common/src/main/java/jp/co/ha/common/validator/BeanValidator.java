package jp.co.ha.common.validator;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ValidationException;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.metadata.PropertyDescriptor;

import org.springframework.util.ReflectionUtils;

import jp.co.ha.common.exception.SystemRuntimeException;
import jp.co.ha.common.util.BeanUtil;
import jp.co.ha.common.validator.ValidateErrorResult.ValidateError;
import jp.co.ha.common.validator.annotation.Flag;
import jp.co.ha.common.validator.annotation.Length;
import jp.co.ha.common.validator.annotation.Pattern;
import jp.co.ha.common.validator.annotation.ValidateIgnore;

/**
 * Jakarta Validationのプロパティ検証結果を、既存のAPIと取込処理で使うエラー形式に変換する。
 *
 * @version 1.0.0
 */
public class BeanValidator {

    /** 同じフィールドで複数の違反が発生した場合の優先順。 */
    private static final List<Class<? extends Annotation>> CONSTRAINT_ORDER = List.of(
            NotNull.class, NotBlank.class, NotEmpty.class, Length.class, Pattern.class, PositiveOrZero.class,
            Flag.class);

    /** Spring Bootが構成したJakarta Validator。 */
    private final Validator validator;

    /**
     * プロパティ制約の評価に使用するバリデーターを受け取る。
     *
     * @param validator
     *     Jakarta Validator
     */
    public BeanValidator(Validator validator) {
        this.validator = validator;
    }

    /**
     * 除外指定を適用したうえで、入力のプロパティ制約を既定グループで検証する。
     *
     * @param bean
     *     検証対象の入力
     * @param ignore
     *     この呼び出しで検証を省略するプロパティ名
     * @return フィールド宣言順および制約の優先順で並べたエラー
     * @throws SystemRuntimeException
     *     Jakarta Validatorで制約を評価できなかった場合
     */
    public ValidateErrorResult validate(Object bean, String... ignore) {
        Class<?> type = bean.getClass();
        List<String> ignoredNames = Arrays.asList(ignore);
        try {
            List<ConstraintViolation<Object>> violations = validator.getConstraintsForClass(type)
                    .getConstrainedProperties().stream()
                    .map(PropertyDescriptor::getPropertyName)
                    .filter(name -> !ignoredNames.contains(name) && !isIgnored(type, name))
                    .flatMap(name -> validator.validateProperty(bean, name).stream())
                    .toList();
            return toResult(type, violations);
        } catch (ValidationException e) {
            throw new SystemRuntimeException(e);
        }
    }

    /**
     * フィールド上の恒久的な検証除外指定を確認する。
     *
     * @param type
     *     入力の型
     * @param name
     *     Jakarta Validationが検出したプロパティ名
     * @return 除外アノテーションが付いたフィールドの場合はtrue
     */
    private boolean isIgnored(Class<?> type, String name) {
        Field field = ReflectionUtils.findField(type, name);
        return field != null && field.isAnnotationPresent(ValidateIgnore.class);
    }

    /**
     * 先頭のエラーを使う呼び出し元に合わせ、複数の違反を従来の順に整える。
     *
     * @param type
     *     入力の型
     * @param violations
     *     Jakarta Validatorが返した違反
     * @return エラーにフィールド名、メッセージ、入力値を保持した検証結果
     */
    private ValidateErrorResult toResult(Class<?> type, List<ConstraintViolation<Object>> violations) {
        var ordered = violations.stream();
        if (violations.size() > 1) {
            Map<String, Integer> fieldOrder = new HashMap<>();
            // 検証自体にはフィールド走査を使わず、複数のエラーを並べるときだけ宣言順を参照する。
            for (Field field : BeanUtil.getFieldList(type)) {
                fieldOrder.putIfAbsent(field.getName(), fieldOrder.size());
            }
            ordered = ordered.sorted(Comparator
                    .comparingInt((ConstraintViolation<Object> violation) -> fieldOrder
                            .getOrDefault(violation.getPropertyPath().toString(), Integer.MAX_VALUE))
                    .thenComparing(violation -> violation.getPropertyPath().toString())
                    .thenComparingInt(this::constraintOrder)
                    .thenComparing(ConstraintViolation::getMessageTemplate));
        }
        List<ValidateError> errors = ordered.map(violation -> new ValidateError(
                violation.getPropertyPath().toString(), violation.getMessageTemplate(),
                Objects.toString(violation.getInvalidValue(), ""))).toList();
        return new ValidateErrorResult(errors);
    }

    /**
     * 既存の制約を優先し、追加された制約をその後ろに並べる。
     *
     * @param violation
     *     順位を求める制約違反
     * @return 同じプロパティ内での制約の順位
     */
    private int constraintOrder(ConstraintViolation<?> violation) {
        int index = CONSTRAINT_ORDER.indexOf(violation.getConstraintDescriptor().getAnnotation().annotationType());
        return index < 0 ? CONSTRAINT_ORDER.size() : index;
    }
}
