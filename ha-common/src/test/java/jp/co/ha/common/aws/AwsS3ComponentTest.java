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
    private AwsS3Component component;

    /** SDKの生成をテストごとに差し替える。 */
    @BeforeEach
    void setUp() {
        client = mock(S3Client.class);
        builder = mock(S3ClientBuilder.class, RETURNS_SELF);
        var settings = new AwsProperties(Region.AP_NORTHEAST_1, "unit-bucket",
                1000, 1000, 1000, 1000, false, "unit", 1000, 1000, 1000, 1000);
        component = new AwsS3Component(settings, mock(AwsAuthComponent.class));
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
        component.putFile(AwsS3Key.NEWS_JSON, file.toFile());
        var input = spy(new ByteArrayInputStream(bytes));
        component.putFile(AwsS3Key.NEWS_JSON, bytes.length, input);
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
        var error = assertThrows(BaseException.class, () -> component.putFile("empty", file));
        assertEquals(CommonErrorCode.AWS_S3_UPLOAD_ERROR, error.getErrorCode());
        assertSame(failure, error.getCause());
        verify(input).close();
        assertInstanceOf(IOException.class, assertThrows(BaseException.class,
                () -> component.putFile("empty", file)).getCause());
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
                () -> component.putFile("missing", directory.resolve("missing").toFile())).getCause());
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
        try (var stream = component.getS3ObjectByKey(AwsS3Key.NEWS_JSON)) {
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
        assertTrue(component.getS3ObjectList().isEmpty());
        assertEquals(List.of(object), component.getS3ObjectList());
        component.removeS3ObjectByKeys("one", "two");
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
                assertThrows(BaseException.class, () -> component.getS3ObjectByKey("one")).getErrorCode());
        assertEquals(CommonErrorCode.AWS_S3_DOWNLOAD_ERROR,
                assertThrows(BaseException.class, component::getS3ObjectList).getErrorCode());
        var error = assertThrows(SystemRuntimeException.class, () -> component.removeS3ObjectByKeys("one"));
        assertEquals(CommonErrorCode.AWS_S3_DELETE_ERROR, error.getErrorCode());
        assertSame(failure, error.getCause());
        when(builder.build()).thenThrow(SdkClientException.create("offline"));
        assertEquals(CommonErrorCode.AWS_CLIENT_CONNECT_ERROR,
                assertThrows(BaseException.class, component::getS3ObjectList).getErrorCode());
    }
}
