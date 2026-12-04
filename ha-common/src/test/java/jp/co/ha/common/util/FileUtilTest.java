package jp.co.ha.common.util;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.abort;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.opentest4j.TestAbortedException;

/**
 * ファイルの列挙、圧縮、解凍で、元のファイル名と内容が保持されることを検証する。
 *
 * @version 1.0.0
 */
public class FileUtilTest {

    /**
     * 通常ファイルを指定すると、ディレクトリの列挙失敗が通知されることを確認する。
     *
     * @param directory
     *     テストファイルの作成先
     * @throws IOException
     *     テストファイルを作成できない場合
     */
    @Test
    public void rejectsFileWhenListingDirectory(@TempDir Path directory) throws IOException {
        Path file = Files.createFile(directory.resolve("input.txt"));

        assertThrows(UncheckedIOException.class, () -> FileUtil.getFileList(file.toFile()));
    }

    /**
     * 下位ディレクトリーのファイルをZIPに含め、ファイル名と内容を取得できることを確認する。
     *
     * @param emptyFileName
     *     下位ディレクトリに作成する空ファイルの名前
     * @param directory
     *     テストファイルとアーカイブの作成先
     * @throws IOException
     *     テストファイルを読み書きできない場合
     */
    @ParameterizedTest
    @ValueSource(strings = { "empty.txt", "空.txt" })
    public void compressZipTest(String emptyFileName, @TempDir Path directory) throws IOException {
        Path emptyFilePath = supportedRelativePath(emptyFileName);
        Path inputs = Files.createDirectory(directory.resolve("inputs"));
        Path nested = Files.createDirectory(inputs.resolve("nested"));
        Path original = Files.writeString(inputs.resolve("report.txt"), "集計結果");
        Files.createFile(nested.resolve(emptyFilePath));

        var archive = FileUtil.compressZip(FileUtil.getFileList(inputs.toFile()),
                directory.resolve("result.zip").toString());

        try (ZipFile zip = new ZipFile(archive, StandardCharsets.UTF_8)) {
            assertEquals(2, zip.size());
            var reportEntry = zip.getEntry(original.getFileName().toString());
            assertNotNull(reportEntry);
            try (var content = zip.getInputStream(reportEntry)) {
                assertArrayEquals(Files.readAllBytes(original), content.readAllBytes());
            }
            var emptyEntry = zip.getEntry(emptyFileName);
            assertNotNull(emptyEntry);
            assertEquals(0, emptyEntry.getSize());
        }
    }

    /**
     * ZIP内の階層、ファイル名、空ディレクトリを保持し、展開したファイルだけを返すことを確認する。
     *
     * @param reportName
     *     下位ディレクトリにあるファイルのエントリ名
     * @param emptyFileName
     *     空ファイルのエントリ名
     * @param emptyDirectoryName
     *     空ディレクトリのエントリ名（末尾の区切り文字を除く）
     * @param directory
     *     テスト用のZIPと展開先を作成するディレクトリ
     * @throws IOException
     *     テストファイルを読み書きできない場合
     */
    @ParameterizedTest
    @CsvSource({ "details/report.txt, empty.txt, empty-directory", "明細/集計.txt, 空.txt, 空ディレクトリ" })
    public void uncompressesZipWithNestedAndEmptyEntries(String reportName, String emptyFileName,
            String emptyDirectoryName, @TempDir Path directory) throws IOException {
        Path reportPath = supportedRelativePath(reportName);
        Path emptyFilePath = supportedRelativePath(emptyFileName);
        Path emptyDirectoryPath = supportedRelativePath(emptyDirectoryName);
        Path archive = directory.resolve("result.zip");
        try (var zip = new ZipOutputStream(Files.newOutputStream(archive), StandardCharsets.UTF_8)) {
            zip.putNextEntry(new ZipEntry(reportName));
            zip.write("集計結果".getBytes(StandardCharsets.UTF_8));
            zip.putNextEntry(new ZipEntry(emptyFileName));
            zip.putNextEntry(new ZipEntry(emptyDirectoryName + "/"));
        }

        var files = FileUtil.unCompressZip(archive.toFile());

        assertEquals(2, files.size());
        Path report = files.getFirst().toPath();
        Path emptyFile = files.getLast().toPath();
        Path destination = emptyFile.getParent();
        assertEquals(directory.toRealPath(), destination.getParent());
        assertEquals(destination.resolve(reportPath), report);
        assertEquals("集計結果", Files.readString(report));
        assertEquals(destination.resolve(emptyFilePath), emptyFile);
        assertEquals(0, Files.size(emptyFile));
        try (var children = Files.list(destination.resolve(emptyDirectoryPath))) {
            assertTrue(children.findAny().isEmpty());
        }
    }

    /**
     * 実行環境のファイルシステムで表現できる場合に、テスト用の相対パスを返す。
     *
     * @param name
     *     テストで使用するファイルまたはディレクトリの相対名
     * @return テスト用の相対パス
     * @throws TestAbortedException
     *     実行環境が相対名をパスに変換できない場合
     */
    private static Path supportedRelativePath(String name) {
        try {
            return Path.of(name);
        } catch (InvalidPathException e) {
            return abort("実行環境のファイルシステムで「" + name + "」をパスに変換できません。");
        }
    }

    /**
     * 展開先の外を指すエントリを拒否し、途中で展開したファイルを削除することを確認する。
     *
     * @param directory
     *     テスト用のZIPを作成するディレクトリ
     * @throws IOException
     *     テスト用のZIPを作成できない場合
     */
    @Test
    public void rejectsZipEntriesOutsideDestination(@TempDir Path directory) throws IOException {
        Path archive = directory.resolve("invalid.zip");
        try (var zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("folder/first.txt"));
            zip.putNextEntry(new ZipEntry("../outside.txt"));
        }

        assertThrows(UncheckedIOException.class, () -> FileUtil.unCompressZip(archive.toFile()));
        try (var children = Files.list(directory)) {
            assertEquals(List.of(archive), children.toList());
        }
    }

    /**
     * 空のZIPは空リストを返し、ZIP形式でないファイルでは例外を送出することを確認する。
     *
     * @param directory
     *     テスト用の入力ファイルを作成するディレクトリ
     * @throws IOException
     *     テスト用の入力ファイルを作成できない場合
     */
    @Test
    public void distinguishesEmptyZipFromInvalidFile(@TempDir Path directory) throws IOException {
        Path emptyArchive = directory.resolve("empty.zip");
        try (var zip = new ZipOutputStream(Files.newOutputStream(emptyArchive))) {
            zip.finish();
        }
        Path invalidArchive = Files.writeString(directory.resolve("invalid.zip"), "ZIPではない");

        assertEquals(List.of(), FileUtil.unCompressZip(emptyArchive.toFile()));
        assertThrows(UncheckedIOException.class,
                () -> FileUtil.unCompressZip(invalidArchive.toFile()));
    }

    /**
     * GZIP圧縮後にマルチバイト文字列を元のバイト列へ復元できることを確認する。
     *
     * @param directory
     *     テストファイルと圧縮結果の作成先
     * @throws IOException
     *     テストファイルや圧縮結果を読み書きできない場合
     */
    @Test
    void preservesFileBytesWhenCompressingGzip(@TempDir Path directory) throws IOException {
        byte[] expected = "日本語\n".repeat(200).getBytes(StandardCharsets.UTF_8);
        Path source = Files.write(directory.resolve("original.txt"), expected);
        Path compressed = directory.resolve("result.gz");

        FileUtil.compressGZip(source, compressed);

        try (var content = new GZIPInputStream(Files.newInputStream(compressed))) {
            assertArrayEquals(expected, content.readAllBytes());
        }
    }
}
