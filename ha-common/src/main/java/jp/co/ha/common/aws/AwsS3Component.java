package jp.co.ha.common.aws;

import static jp.co.ha.common.exception.CommonErrorCode.AWS_CLIENT_CONNECT_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.AWS_S3_DELETE_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.AWS_S3_DOWNLOAD_ERROR;
import static jp.co.ha.common.exception.CommonErrorCode.AWS_S3_UPLOAD_ERROR;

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
 * 設定されたS3バケットのオブジェクトをアップロード、取得、一覧取得、削除する共通コンポーネント。
 *
 * @version 1.0.0
 */
@Component
public class AwsS3Component {

    /** アップロード用の文字列をUTF-8に変換できなかった場合の警告を記録するロガー。 */
    private static final Logger logger = LoggerFactory.getLogger(AwsS3Component.class);
    /** 文字列をS3へ送信するときに使用するUTF-8の文字コード名。 */
    private static final String UTF_8 = Charset.UTF_8.getValue();

    /** 対象バケット名、リージョン、S3クライアントのタイムアウトを提供するAWS設定。 */
    private final AwsProperties awsProps;
    /** 実行環境に対応するS3クライアントの認証情報を取得するコンポーネント。 */
    private final AwsAuthComponent awsAuthComponent;

    /**
     * 処理に必要な依存関係を初期化する。
     *
     * @param awsProps
     *     対象バケット名、リージョン、S3クライアントのタイムアウトを提供するAWS設定。
     * @param awsAuthComponent
     *     実行環境に対応するS3クライアントの認証情報を取得するコンポーネント。
     */
    public AwsS3Component(AwsProperties awsProps, AwsAuthComponent awsAuthComponent) {
        this.awsProps = awsProps;
        this.awsAuthComponent = awsAuthComponent;
    }

    /**
     * 入力ストリームの内容を、設定されたS3バケットの指定キーにアップロードする。
     *
     * @param key
     *     保存先のオブジェクトキー
     * @param length
     *     アップロードするデータのバイト数
     * @param is
     *     アップロードするデータを読み出す入力ストリーム
     * @throws BaseException
     *     S3クライアントの初期化またはアップロードに失敗した場合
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
     * @param key
     *     保存先のオブジェクトキー
     * @param multipartFile
     *     HTTPリクエストで受信したファイル
     * @throws BaseException
     *     入力ストリームの取得やクローズ、またはS3へのアップロードに失敗した場合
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
     * @param key
     *     保存先のオブジェクトキー
     * @param strData
     *     オブジェクトの内容として保存する文字列
     * @throws BaseException
     *     S3クライアントの初期化またはアップロードに失敗した場合
     * @see #putFile(String, long, InputStream)
     */
    public void putFile(String key, String strData) throws BaseException {
        try {
            byte[] b = strData.getBytes(UTF_8);
            InputStream is = new ByteArrayInputStream(b);
            putFile(key, b.length, is);
        } catch (UnsupportedEncodingException e) {
            // UTF-8はJavaの標準文字セットのため、通常この例外は発生しない。
            logger.warn("文字コードの指定が不正です", e);
        }
    }

    /**
     * ローカルファイルの内容をS3の指定キーにアップロードする。
     *
     * @param key
     *     保存先のオブジェクトキー
     * @param file
     *     アップロード元のローカルファイル
     * @throws BaseException
     *     ファイルを開く処理やストリームのクローズ、またはS3へのアップロードに失敗した場合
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
     * @param key
     *     保存先のオブジェクトキーを表す列挙定数
     * @param file
     *     アップロード元のローカルファイル
     * @throws BaseException
     *     ファイルを開く処理やストリームのクローズ、またはS3へのアップロードに失敗した場合
     * @see #putFile(String, File)
     */
    public void putFile(AwsS3Key key, File file) throws BaseException {
        putFile(key.getValue(), file);
    }

    /**
     * 入力ストリームの内容を、定義済みのキーでS3にアップロードする。
     *
     * @param key
     *     保存先のオブジェクトキーを表す列挙定数
     * @param length
     *     アップロードするデータのバイト数
     * @param is
     *     アップロードするデータを読み出す入力ストリーム
     * @throws BaseException
     *     S3クライアントの初期化またはアップロードに失敗した場合
     * @see #putFile(String, long, InputStream)
     */
    public void putFile(AwsS3Key key, long length, InputStream is)
            throws BaseException {
        putFile(key.getValue(), length, is);
    }

    /**
     * 設定されたS3バケットから、指定されたキーのオブジェクトを取得する。<br>
     * 呼び出し元は、使用後に入力ストリームをクローズする。
     *
     * @param key
     *     取得対象のオブジェクトキー
     * @return S3から取得したオブジェクトを読み出す入力ストリーム
     * @throws BaseException
     *     S3クライアントの初期化またはオブジェクトの取得に失敗した場合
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
     * 設定されたS3バケットから、定義済みのキーでオブジェクトを取得する。<br>
     * 呼び出し元は、使用後に入力ストリームをクローズする。
     *
     * @param key
     *     取得対象のオブジェクトキーを表す列挙定数
     * @return S3から取得したオブジェクトを読み出す入力ストリーム
     * @throws BaseException
     *     S3クライアントの初期化またはオブジェクトの取得に失敗した場合
     * @see #getS3ObjectByKey(String)
     */
    public InputStream getS3ObjectByKey(AwsS3Key key) throws BaseException {
        return getS3ObjectByKey(key.getValue());
    }

    /**
     * 設定されたS3バケットからオブジェクト一覧の先頭ページを取得する。
     *
     * @return S3から返された1ページ分のオブジェクト情報
     * @throws BaseException
     *     S3クライアントの初期化または一覧取得に失敗した場合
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
     * 設定されたS3バケットに、指定されたキーのオブジェクトを一括削除するリクエストを送信する。<br>
     * S3が応答に含めるキー単位の削除結果は呼び出し元へ返さない。
     *
     * @param keys
     *     削除対象のオブジェクトキー
     * @throws BaseException
     *     S3クライアントを初期化できなかった場合
     * @throws SystemRuntimeException
     *     一括削除リクエストの作成または実行中に例外が発生した場合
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
     * 設定されたリージョンと実行環境の認証情報を使用し、S3クライアントを生成する。
     *
     * @return 接続とソケットのタイムアウトを設定したS3クライアント
     * @throws BaseException
     *     S3クライアントを初期化できなかった場合
     */
    private S3Client getS3Client() throws BaseException {

        try {

            Apache5HttpClient.Builder httpClientBuilder = Apache5HttpClient.builder()
                    .connectionTimeout(
                            Duration.ofMillis(awsProps.s3ConnnectionTimeout()))
                    .socketTimeout(Duration.ofMillis(awsProps.s3SocketTimeout()));

            return S3Client.builder()
                    .region(awsProps.region())
                    .credentialsProvider(awsAuthComponent.getProvider())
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

        /** 健康情報を一括登録するCSVファイルの配置キー。 */
        HEALTHINFO_FILE_REGIST("healthinfo-file-regist"),
        /** 健康情報照会用CSVファイルの配置キー。 */
        HEALTHINFO_FILE_REFERENCE("healthinfo-file-reference"),
        /** お知らせ一覧のJSONファイルの配置キー。 */
        NEWS_JSON("news"),
        /** 月次の健康情報を集計したCSVファイルの配置キー。 */
        MONTHLY_HEALTHINFO_SUMMARY("monthly/healthinfo"),
        /** 日次データ分析の連携用CSVファイルの配置キー。 */
        DAILY_ANALYSIS("analysis"),
        /** メモ情報の配置キー。 */
        NOTE_FILE("note"),
        /** 問い合わせ情報の配置キー。 */
        INQUIRY("inquiry");

        /**
         * 業務データの配置先を表す列挙定数にオブジェクトキーを設定する。
         *
         * @param value
         *     バケット内のオブジェクトキー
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
