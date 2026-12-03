package jp.co.ha.common.aws;

import static jp.co.ha.common.exception.CommonErrorCode.*;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UnsupportedEncodingException;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.SystemException;
import jp.co.ha.common.exception.SystemRuntimeException;
import jp.co.ha.common.log.Logger;
import jp.co.ha.common.log.LoggerFactory;
import jp.co.ha.common.type.BaseEnum;
import jp.co.ha.common.type.Charset;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.Delete;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ObjectCannedACL;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Object;

/**
 * 設定されたS3バケットに対して、オブジェクトの登録・取得・一覧取得・削除を行う。
 *
 * @version 1.0.0
 */
@Component
public class AwsS3Component {

    /** S3へ送信する文字列をバイト列へ変換できなかった場合に記録するロガー。 */
    private static final Logger LOG = LoggerFactory.getLogger(AwsS3Component.class);
    /** 文字列をS3へ送信するときに使用するUTF-8の文字コード名。 */
    private static final String UTF_8 = Charset.UTF_8.getValue();

    /** 対象バケット、リージョン、S3クライアントのタイムアウト設定。 */
    @Autowired
    private AwsProperties awsProps;
    /** 実行環境に対応するS3クライアントの認証情報を取得するコンポーネント。 */
    @Autowired
    private AwsAuthComponent auth;

    /**
     * 入力ストリームの内容を、設定されたS3バケットの指定キーにアップロードする。
     *
     * @param key 保存先のオブジェクトキー
     * @param length アップロードするデータのバイト数
     * @param is アップロードするオブジェクトのデータを読み出すストリーム
     * @throws BaseException S3クライアントの初期化またはアップロードに失敗した場合
     */
    public void putFile(String key, long length, InputStream is)
            throws BaseException {

        try {
            S3Client s3 = getS3Client();
            s3.putObject(
                    PutObjectRequest.builder()
                            .bucket(awsProps.backet())
                            .key(key)
                            .acl(ObjectCannedACL.BUCKET_OWNER_FULL_CONTROL)
                            .build(),
                    RequestBody.fromInputStream(is, length));
        } catch (Exception e) {
            throw new SystemException(AWS_S3_UPLOAD_ERROR, e);
        }
    }

    /**
     * HTTPリクエストで受信したファイルをS3の指定キーにアップロードする。
     *
     * @param key 保存先のオブジェクトキー
     * @param multipartFile HTTPリクエストで受信したファイル
     * @throws BaseException ファイルの読み込みやストリームの終了、またはS3へのアップロードに失敗した場合
     * @see #putFile(String, long, InputStream)
     */
    public void putFile(String key, MultipartFile multipartFile) throws BaseException {

        try (InputStream is = multipartFile.getInputStream()) {
            putFile(key, multipartFile.getSize(), is);
        } catch (IOException e) {
            throw new SystemException(e);
        }
    }

    /**
     * 文字列をUTF-8でエンコードし、S3の指定キーにアップロードする。
     *
     * @param key 保存先のオブジェクトキー
     * @param strData オブジェクトの内容として保存する文字列
     * @throws BaseException S3クライアントの初期化またはアップロードに失敗した場合
     * @see #putFile(String, long, InputStream)
     */
    public void putFile(String key, String strData) throws BaseException {
        try {
            byte[] b = strData.getBytes(UTF_8);
            InputStream is = new ByteArrayInputStream(b);
            putFile(key, b.length, is);
        } catch (UnsupportedEncodingException e) {
            // UTF-8指定のため、発生しない
            LOG.warn("文字コードの指定が不正です", e);
        }
    }

    /**
     * ローカルファイルの内容をS3の指定キーにアップロードする。
     *
     * @param key 保存先のオブジェクトキー
     * @param file アップロード元のローカルファイル
     * @throws BaseException ファイルの読み込みやストリームの終了、またはS3へのアップロードに失敗した場合
     * @see #putFile(String, long, InputStream)
     */
    public void putFile(String key, File file) throws BaseException {

        try (InputStream is = new FileInputStream(file)) {
            putFile(key, file.length(), is);
        } catch (IOException e) {
            throw new SystemException(e);
        }
    }

    /**
     * ローカルファイルの内容を、定義済みのキーでS3にアップロードする。
     *
     * @param key 保存先のオブジェクトキーを表す列挙定数
     * @param file アップロード元のローカルファイル
     * @throws BaseException ファイルの読み込みやストリームの終了、またはS3へのアップロードに失敗した場合
     * @see #putFile(String, File)
     */
    public void putFile(AwsS3Key key, File file) throws BaseException {
        putFile(key.getValue(), file);
    }

    /**
     * 入力ストリームの内容を、定義済みのキーでS3にアップロードする。
     *
     * @param key 保存先のオブジェクトキーを表す列挙定数
     * @param length アップロードするデータのバイト数
     * @param is アップロードするオブジェクトのデータを読み出すストリーム
     * @throws BaseException S3クライアントの初期化またはアップロードに失敗した場合
     * @see #putFile(String, long, InputStream)
     */
    public void putFile(AwsS3Key key, long length, InputStream is)
            throws BaseException {
        putFile(key.getValue(), length, is);
    }

    /**
     * 指定されたキーからファイルのInputStreamを返す<br>
     * 必要に応じて呼び出し側で#close()
     *
     * @param key
     *     キー
     * @return S3から取得したオブジェクトを読み出すストリーム
     * @throws BaseException
     *     S3からファイルダウンロードエラー
     */
    public InputStream getS3ObjectByKey(String key) throws BaseException {

        S3Client s3 = getS3Client();
        try {
            GetObjectRequest request = GetObjectRequest.builder()
                    .bucket(awsProps.backet())
                    .key(key)
                    .build();

            return s3.getObject(request);

        } catch (Exception e) {
            throw new SystemException(AWS_S3_DOWNLOAD_ERROR, e);
        }
    }

    /**
     * 指定されたキーからファイルのInputStreamを返す
     *
     * @param key
     *     キー
     * @return S3から取得したオブジェクトを読み出すストリーム
     * @throws BaseException
     *     S3からファイルダウンロードエラー
     * @see #getS3ObjectByKey(String)
     */
    public InputStream getS3ObjectByKey(AwsS3Key key) throws BaseException {
        return getS3ObjectByKey(key.getValue());
    }

    /**
     * 設定されたS3バケットからオブジェクト一覧を1回取得する。
     *
     * @return S3から返された1ページ分のオブジェクト情報
     * @throws BaseException S3クライアントの初期化または一覧取得に失敗した場合
     */
    public List<S3Object> getS3ObjectList() throws BaseException {

        S3Client s3 = getS3Client();
        try {
            ListObjectsV2Request request = ListObjectsV2Request.builder()
                    .bucket(awsProps.backet())
                    .build();

            return s3.listObjectsV2(request).contents();

        } catch (Exception e) {
            throw new SystemException(AWS_S3_DOWNLOAD_ERROR, e);
        }
    }

    /**
     * 指定されたS3キーのファイルを削除する
     *
     * @param keys
     *     S3キー
     * @throws BaseException
     *     S3クライアントを初期化できなかった場合
     * @throws SystemRuntimeException S3オブジェクトの削除に失敗した場合
     */
    public void removeS3ObjectByKeys(String... keys) throws BaseException {

        S3Client s3 = getS3Client();

        try {
            DeleteObjectsRequest deleteRequest = DeleteObjectsRequest.builder()
                    .bucket(awsProps.backet())
                    .delete(Delete.builder()
                            .objects(
                                    Arrays.stream(keys)
                                            .map(key -> ObjectIdentifier.builder()
                                                    .key(key)
                                                    .build())
                                            .collect(Collectors.toList()))
                            .build())
                    .build();

            s3.deleteObjects(deleteRequest);
        } catch (Exception e) {
            throw new SystemRuntimeException(AWS_S3_DELETE_ERROR, e);
        }
    }

    /**
     * S3用の接続・ソケットタイムアウトを設定したクライアントを生成する
     *
     * @return 接続とソケットのタイムアウトを設定したS3クライアント
     * @throws BaseException
     *     AWSクライアント接続エラー
     */
    private S3Client getS3Client() throws BaseException {

        try {

            Apache5HttpClient.Builder httpClientBuilder = Apache5HttpClient.builder()
                    .connectionTimeout(
                            Duration.ofMillis(awsProps.s3ConnnectionTimeout()))
                    .socketTimeout(Duration.ofMillis(awsProps.s3SocketTimeout()));

            return S3Client.builder()
                    .region(awsProps.region())
                    .credentialsProvider(auth.getProvider())
                    .httpClientBuilder(httpClientBuilder)
                    .build();

        } catch (Exception e) {
            throw new SystemException(AWS_CLIENT_CONNECT_ERROR, e);
        }
    }

    /**
     * 業務データの保存先として使用するS3オブジェクトキーを定義する。
     *
     * @version 1.0.0
     */
    public static enum AwsS3Key implements BaseEnum {

        /** 健康情報一括登録CSVファイル配置キー */
        HEALTHINFO_FILE_REGIST("healthinfo-file-regist"),
        /** 健康情報照会CSVファイルの配置キー */
        HEALTHINFO_FILE_REFERENCE("healthinfo-file-reference"),
        /** お知らせ一覧JSONファイルの配置キー */
        NEWS_JSON("news"),
        /** 月次健康情報集計CSV配置キー */
        MONTHLY_HEALTHINFO_SUMMARY("monthly/healthinfo"),
        /** 日次データ分析連携CSV配置キー */
        DAILY_ANALYSIS("analysis"),
        /** メモ情報配置キー */
        NOTE_FILE("note"),
        /** 問い合わせキー */
        INQUIRY("inquiry");

        /**
         * 保存先のS3オブジェクトキーを定義する。
         *
         * @param value バケット内のオブジェクトキー
         */
        private AwsS3Key(String value) {
            this.value = value;
        }

        /** S3オブジェクトキーとして使用する値。 */
        private String value;

        @Override
        public String getValue() {
            return this.value;
        }

    }

}
