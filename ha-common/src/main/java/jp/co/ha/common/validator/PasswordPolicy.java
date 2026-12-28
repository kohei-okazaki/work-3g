package jp.co.ha.common.validator;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 新規設定の強度検査と既存パスワードの照合前検査を共通化する。
 *
 * @version 1.0.0
 */
public final class PasswordPolicy {

    /** 新規設定時の最小コードポイント数 */
    private static final int MIN_LENGTH = 15;
    /** 旧管理者パスワードの最大長も許容する上限 */
    private static final int MAX_LENGTH = 72;
    /** 連番、キーボード配列、頻出語に数字や記号を足しただけの値 */
    private static final Pattern PREDICTABLE = Pattern.compile(
            "(?:password|p@ssw[0o]rd|qwerty|admin|letmein|welcome|healthapp)[\\d\\p{Punct}]*"
                    + "|(.{1,12})\\1+");
    /** 連続した数字・英字の一部分も拒否する。 */
    private static final String NUMBERS = "0123456789".repeat(9);
    /** 英字の順列 */
    private static final String LETTERS = "abcdefghijklmnopqrstuvwxyz".repeat(4);
    /** 頻出・漏えいリストの比較用ダイジェスト */
    private static final Set<String> BLOCKED = loadBlocklist();

    /** インスタンス化を禁止する。 */
    private PasswordPolicy() {
    }

    /**
     * 照合前に不正なUTF-16と長すぎる入力を除く。
     *
     * @param value
     *     入力値
     * @return 欠落や置換なしに照合できる場合はtrue
     */
    public static boolean canVerify(String value) {
        return value != null && !value.isEmpty() && value.length() <= MAX_LENGTH * 2
                && value.codePointCount(0, value.length()) <= MAX_LENGTH
                && StandardCharsets.UTF_8.newEncoder().canEncode(value);
    }

    /**
     * 新規設定できるか判定する。大文字小文字と前後の空白を無視するのは拒否判定に限る。
     *
     * @param value
     *     入力値
     * @return 新規設定できる場合はtrue
     */
    public static boolean accepts(String value) {
        if (!canVerify(value) || value.codePointCount(0, value.length()) < MIN_LENGTH
                || value.codePoints().anyMatch(Character::isISOControl)) {
            return false;
        }
        String candidate = value.strip().toLowerCase(Locale.ROOT);
        return !candidate.isEmpty() && !isSequence(candidate)
                && !isSequence(new StringBuilder(candidate).reverse().toString())
                && !PREDICTABLE.matcher(candidate).matches()
                && !BLOCKED.contains(fingerprint(candidate));
    }

    /**
     * 数字または英字の連番を判定する。
     *
     * @param value
     *     比較用の入力値
     * @return 連番であればtrue
     */
    private static boolean isSequence(String value) {
        return NUMBERS.contains(value) || LETTERS.contains(value);
    }

    /**
     * 拒否リストの読み込み失敗時は検証を継続しない。
     *
     * @return 照合用ダイジェスト集合
     * @throws UncheckedIOException
     *     リストを読み取れない場合
     */
    private static Set<String> loadBlocklist() {
        try (var reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(
                PasswordPolicy.class.getResourceAsStream("/password-blocklist.sha256")),
                StandardCharsets.US_ASCII))) {
            return reader.lines().collect(Collectors.toUnmodifiableSet());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * 保存用のハッシュと分離してリスト照合用の指紋を作成する。
     *
     * @param value
     *     比較用の入力値
     * @return SHA-256の16進表現
     * @throws IllegalStateException
     *     SHA-256が使用できない場合
     */
    private static String fingerprint(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
