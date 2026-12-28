package jp.co.ha.common.aws;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.web.multipart.MultipartFile;

import jp.co.ha.common.aws.AwsS3Component.AwsS3Key;
import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.exception.SystemRuntimeException;

import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;

/**
 * S3のオブジェクト操作とストリームの所有権を検証する。
 *
 * @version 1.0.0
 */
public class AwsS3ComponentTest {

    /** 通信を行わないクライアント。 */
    private S3Client client;
    /** クライアント生成処理。 */
    private S3ClientBuilder builder;
    /** SDKの差し替え範囲。 */
    private MockedStatic<S3Client> clients;

    /** オブジェクト操作の検証対象。 */
    private AwsS3Component s3;

    /** SDKの生成をテストごとに差し替える。 */
    @BeforeEach
    void setUp() {
        client = mock(S3Client.class);
        builder = mock(S3ClientBuilder.class, RETURNS_SELF);
        var settings = new AwsProperties(Region.AP_NORTHEAST_1, "unit-bucket",
                1000, 1000, 1000, 1000, false, "unit", 1000, 1000, 1000, 1000);
        s3 = new AwsS3Component(settings, mock(AwsAuthComponent.class));
        clients = mockStatic(S3Client.class);
        clients.when(S3Client::builder).thenReturn(builder);
        when(builder.build()).thenReturn(client);
    }

    /** 次のテストにモックを持ち越さない。 */
    @AfterEach
    void tearDown() {
        clients.close();
    }

    /**
     * ファイルと呼び出し側のストリームから同じバイト列を送信できる。
     *
     * @param directory
     *     作業ディレクトリ
     * @throws Exception
     *     ファイル操作または送信失敗時
     */
    @Test
    void uploadsBinaryContent(@TempDir Path directory) throws Exception {
        byte[] bytes = { 0, 127, -1 };
        var file = Files.write(directory.resolve("news.bin"), bytes);
        when(client.putObject(any(PutObjectRequest.class), any(RequestBody.class))).thenAnswer(invocation -> {
            PutObjectRequest request = invocation.getArgument(0);
            RequestBody body = invocation.getArgument(1);
            assertEquals("news", request.key());
            assertEquals("unit-bucket", request.bucket());
            assertEquals(bytes.length, body.optionalContentLength().orElseThrow());
            assertArrayEquals(bytes, body.contentStreamProvider().newStream().readAllBytes());
            return PutObjectResponse.builder().eTag("unit").build();
        });
        s3.putFile(AwsS3Key.NEWS_JSON, file.toFile());
        var input = spy(new ByteArrayInputStream(bytes));
        s3.putFile(AwsS3Key.NEWS_JSON, bytes.length, input);
        verify(input, never()).close();
        verify(client, times(2)).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    /**
     * 通信失敗時にもMultipartのストリームを閉じ、読込失敗の原因を保持する。
     *
     * @throws IOException
     *     入力操作失敗時
     */
    @Test
    void closesMultipartOnFailure() throws IOException {
        var input = spy(new ByteArrayInputStream(new byte[0]));
        var file = mock(MultipartFile.class);
        var failure = SdkClientException.create("offline");
        when(file.getInputStream()).thenReturn(input).thenThrow(new IOException("unreadable"));
        when(client.putObject(any(PutObjectRequest.class), any(RequestBody.class))).thenThrow(failure);
        var error = assertThrows(BaseException.class, () -> s3.putFile("empty", file));
        assertEquals(CommonErrorCode.AWS_S3_UPLOAD_ERROR, error.getErrorCode());
        assertSame(failure, error.getCause());
        verify(input).close();
        assertInstanceOf(IOException.class, assertThrows(BaseException.class,
                () -> s3.putFile("empty", file)).getCause());
    }

    /**
     * 存在しないファイルを送信しない。
     *
     * @param directory
     *     空ディレクトリ
     */
    @Test
    void rejectsMissingFile(@TempDir Path directory) {
        assertInstanceOf(FileNotFoundException.class, assertThrows(BaseException.class,
                () -> s3.putFile("missing", directory.resolve("missing").toFile())).getCause());
        verifyNoInteractions(client);
    }

    /**
     * 取得したストリームは呼び出し側で読み終えてから閉じる。
     *
     * @throws Exception
     *     取得または読込失敗時
     */
    @Test
    void downloadsByKey() throws Exception {
        var input = spy(new ByteArrayInputStream(new byte[] { 42 }));
        when(client.getObject(GetObjectRequest.builder().bucket("unit-bucket").key("news").build()))
                .thenReturn(new ResponseInputStream<>(GetObjectResponse.builder().build(), input));
        try (var stream = s3.getS3ObjectByKey(AwsS3Key.NEWS_JSON)) {
            verify(input, never()).close();
            assertEquals(42, stream.read());
            assertEquals(-1, stream.read());
        }
        verify(input).close();
    }

    /**
     * 空の一覧と通常の一覧を扱い、指定したキーのみ削除する。
     *
     * @throws BaseException
     *     一覧取得または削除失敗時
     */
    @Test
    void listsAndDeletesObjects() throws BaseException {
        var object = S3Object.builder().key("keep").build();
        when(client.listObjectsV2(ListObjectsV2Request.builder().bucket("unit-bucket").build()))
                .thenReturn(ListObjectsV2Response.builder().build(), ListObjectsV2Response.builder().contents(object).build());
        assertTrue(s3.getS3ObjectList().isEmpty());
        assertEquals(List.of(object), s3.getS3ObjectList());
        s3.removeS3ObjectByKeys("one", "two");
        var request = ArgumentCaptor.forClass(DeleteObjectsRequest.class);
        verify(client).deleteObjects(request.capture());
        assertEquals("unit-bucket", request.getValue().bucket());
        assertEquals(List.of("one", "two"), request.getValue().delete().objects().stream()
                .map(ObjectIdentifier::key).toList());
    }

    /** SDKの障害を取得・削除・接続のエラーに変換する。 */
    @Test
    void translatesStorageFailures() {
        var failure = S3Exception.builder().statusCode(403).build();
        when(client.getObject(any(GetObjectRequest.class))).thenThrow(failure);
        when(client.listObjectsV2(any(ListObjectsV2Request.class))).thenThrow(failure);
        when(client.deleteObjects(any(DeleteObjectsRequest.class))).thenThrow(failure);
        assertEquals(CommonErrorCode.AWS_S3_DOWNLOAD_ERROR,
                assertThrows(BaseException.class, () -> s3.getS3ObjectByKey("one")).getErrorCode());
        assertEquals(CommonErrorCode.AWS_S3_DOWNLOAD_ERROR,
                assertThrows(BaseException.class, s3::getS3ObjectList).getErrorCode());
        var error = assertThrows(SystemRuntimeException.class, () -> s3.removeS3ObjectByKeys("one"));
        assertEquals(CommonErrorCode.AWS_S3_DELETE_ERROR, error.getErrorCode());
        assertSame(failure, error.getCause());
    }

    /** 利用しなかったバッチでは終了処理を含めて接続を生成しない。 */
    @Test
    void skipsUnusedClient() {
        s3.close();
        assertThrows(IllegalArgumentException.class, () -> s3.findObjectETag(""));
        verifyNoInteractions(builder, client);
    }

    /** 初回接続の失敗は共通の接続エラーで返す。 */
    @Test
    void translatesClientCreationFailure() {
        when(builder.build()).thenThrow(SdkClientException.create("offline"));
        assertEquals(CommonErrorCode.AWS_CLIENT_CONNECT_ERROR,
                assertThrows(BaseException.class, s3::getS3ObjectList).getErrorCode());
    }

    /**
     * 初回だけ接続し、キーだけでの取得後にストリーム、終了時にクライアントを解放する。
     *
     * @throws Exception
     *     取得失敗時
     */
    @Test
    void readsCurrentObjectAndClosesResources() throws Exception {
        verifyNoInteractions(builder);
        var bytes = new byte[] { 1, 2 };
        var input = spy(new ByteArrayInputStream(bytes));
        var response = GetObjectResponse.builder().versionId("A+/=.1").contentLength(2L).build();
        var request = GetObjectRequest.builder().bucket("unit-bucket").key("key").build();
        when(client.getObject(request)).thenReturn(new ResponseInputStream<>(response, input));
        assertArrayEquals(bytes, s3.getS3ObjectByKey("key", 2));
        verify(client).getObject(request);
        verify(input).close();
        when(client.listObjectsV2(any(ListObjectsV2Request.class))).thenReturn(ListObjectsV2Response.builder().build());
        s3.getS3ObjectList();
        verify(builder).build();
        verify(client, never()).close();
        s3.close();
        verify(client).close();
    }

    /**
     * 宣言サイズが欠落・範囲外・実読込量と不一致なら通信を中止する。
     *
     * @throws IOException
     *     ストリームの解放を検証できない場合
     */
    @Test
    void rejectsInvalidLengths() throws IOException {
        assertThrows(IllegalArgumentException.class, () -> s3.getS3ObjectByKey("key", -1));
        verifyNoInteractions(builder);
        var request = GetObjectRequest.builder().bucket("unit-bucket").key("key").build();
        for (var metadata : List.of(GetObjectResponse.builder().build(),
                GetObjectResponse.builder().contentLength(-1L).build(),
                GetObjectResponse.builder().contentLength(3L).build(),
                GetObjectResponse.builder().contentLength(0L).build(),
                GetObjectResponse.builder().contentLength(1L).build())) {
            var stream = spy(new ResponseInputStream<>(metadata, new ByteArrayInputStream(new byte[2])));
            when(client.getObject(request)).thenReturn(stream);
            assertEquals(CommonErrorCode.AWS_S3_DOWNLOAD_ERROR, assertThrows(BaseException.class,
                    () -> s3.getS3ObjectByKey("key", 2)).getErrorCode());
            verify(stream).abort();
            verify(stream).close();
        }
        verify(client, times(5)).getObject(request);
        verifyNoMoreInteractions(client);
    }

    /** 未存在、権限不足、認証失敗を握りつぶさず、原因を保持する。 */
    @Test
    void preservesReadFailures() {
        var request = GetObjectRequest.builder().bucket("unit-bucket").key("key").build();
        for (var cause : List.of(S3Exception.builder().statusCode(404).build(),
                S3Exception.builder().statusCode(403).build(), SdkClientException.create("credentials"))) {
            doThrow(cause).when(client).getObject(request);
            var error = assertThrows(BaseException.class, () -> s3.getS3ObjectByKey("key", 2));
            assertEquals(CommonErrorCode.AWS_S3_DOWNLOAD_ERROR, error.getErrorCode());
            assertSame(cause, error.getCause());
        }
        verify(client, times(3)).getObject(request);
        verifyNoMoreInteractions(client);
    }

    /**
     * 検索を対象キーで始まる先頭1件に限定し、アクセス拒否と未存在を区別する。
     *
     * @throws BaseException
     *     検索失敗時
     */
    @Test
    void findsExactKeyAndPropagatesForbidden() throws BaseException {
        var request = ListObjectsV2Request.builder().bucket("unit-bucket").prefix("key").maxKeys(1).build();
        when(client.listObjectsV2(request)).thenReturn(ListObjectsV2Response.builder().build())
                .thenReturn(ListObjectsV2Response.builder().contents(S3Object.builder().key("key.tmp").build()).build())
                .thenReturn(ListObjectsV2Response.builder().contents(S3Object.builder().key("key").eTag("tag").build()).build())
                .thenThrow(S3Exception.builder().statusCode(403).build());
        assertNull(s3.findObjectETag("key"));
        assertNull(s3.findObjectETag("key"));
        assertEquals("tag", s3.findObjectETag("key"));
        assertThrows(BaseException.class, () -> s3.findObjectETag("key"));
        verify(client, times(4)).listObjectsV2(request);
    }

    /**
     * 新規作成と ETag による条件付き更新では ACL を追加せず、競合時に再送しない。
     *
     * @throws BaseException
     *     アップロード失敗時
     */
    @Test
    void writesConditionallyWithoutAcl() throws BaseException {
        byte[] bytes = { 1, 2 };
        s3.putObjectConditionally("key", bytes, "application/gzip", "tag");
        verify(client).putObject(eq(PutObjectRequest.builder().bucket("unit-bucket").key("key")
                .ifMatch("tag").contentType("application/gzip").build()), any(RequestBody.class));
        var create = PutObjectRequest.builder().bucket("unit-bucket").key("json").ifNoneMatch("*")
                .contentType("application/json").build();
        s3.putObjectConditionally("json", bytes, "application/json", null);
        when(client.putObject(eq(create), any(RequestBody.class))).thenThrow(S3Exception.builder().statusCode(412).build());
        var error = assertThrows(BaseException.class,
                () -> s3.putObjectConditionally("json", bytes, "application/json", null));
        assertEquals(CommonErrorCode.AWS_S3_UPLOAD_ERROR, error.getErrorCode());
        verify(client, times(2)).putObject(eq(create), any(RequestBody.class));
        verifyNoMoreInteractions(client);
    }

    /**
     * 現行版の長さと末尾を含めて内容を照合する。
     *
     * @throws BaseException
     *     照合失敗時
     */
    @Test
    void comparesEntireObject() throws BaseException {
        byte[] bytes = { 1, 2 };
        var request = GetObjectRequest.builder().bucket("unit-bucket").key("key").build();
        when(client.getObject(request)).thenAnswer(call -> new ResponseInputStream<>(
                GetObjectResponse.builder().contentLength(2L).build(), new ByteArrayInputStream(bytes)));
        assertTrue(s3.matchesObject("key", bytes));
        assertFalse(s3.matchesObject("key", new byte[] { 1, 3 }));
        assertFalse(s3.matchesObject("key", new byte[3]));
    }
}
