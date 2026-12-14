package jp.co.ha.common.util;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jp.co.ha.common.exception.BaseException;
import jp.co.ha.common.exception.CommonErrorCode;
import jp.co.ha.common.util.FileUtil.FileExtension;
import jp.co.ha.common.util.FileUtil.FileSeparator;
import jp.co.ha.common.util.FileUtil.LineFeedType;

/**
 * 一時ディレクトリでファイル操作と異常時の結果を検証する。
 *
 * @version 1.0.0
 */
public class FileUtilBoundaryTest {

    /** テスト専用の作業ディレクトリ。 */
    @TempDir
    Path directory;

    /**
     * 再作成で既存内容を保ち、コピー先だけを上書きする。
     *
     * @throws Exception
     *     ファイル操作失敗時
     */
    @Test
    void copiesAndDeletesNestedFiles() throws Exception {
        Path nested = directory.resolve("sub/data");
        FileUtil.mkdir(nested.toString());
        assertTrue(FileUtil.isDir(nested.toString()));
        Path source = directory.resolve("source" + FileExtension.TEXT);
        String content = "一行目" + LineFeedType.CRLF.getValue() + "二行目";
        Files.writeString(FileUtil.createFile(source.toString()), content);
        assertEquals(content, Files.readString(FileUtil.createFile(source.toString())));
        assertTrue(FileUtil.isFile(source.toString()));
        var copy = nested.resolve("copy.txt");
        FileUtil.copyFile(source.toFile(), copy.toFile());
        assertEquals(content, Files.readString(copy));
        Files.writeString(source, "短");
        FileUtil.copyFile(source.toString(), copy.toString());
        assertEquals("短", Files.readString(copy));
        assertEquals(Set.of(source.toFile(), copy.toFile()), Set.copyOf(FileUtil.getFileList(directory.toString())));
        FileUtil.deleteFiles(directory.toString());
        assertFalse(FileUtil.isExists(source.toString()));
        assertFalse(Files.exists(copy));
        assertTrue(Files.isDirectory(nested));
    }

    /**
     * 存在しない入力と親ディレクトリを作れない場合の失敗を区別する。
     *
     * @throws IOException
     *     一時ファイル作成失敗時
     */
    @Test
    void rejectsInaccessiblePaths() throws IOException {
        var missing = directory.resolve("missing");
        var file = Files.createFile(directory.resolve("regular"));
        var child = file.resolve("child");
        assertTrue(FileUtil.getFileList((File) null).isEmpty());
        assertThrows(UncheckedIOException.class, () -> FileUtil.getFileList(missing.toString()));
        assertThrows(IOException.class, () -> FileUtil.createFile(child.toString()));
        assertThrows(IOException.class, () -> FileUtil.compressGZip(missing, child));
        assertEquals(CommonErrorCode.FILE_OR_DIR_ERROR,
                assertThrows(BaseException.class, () -> FileUtil.mkdir(child.toString())).getErrorCode());
        var read = assertThrows(BaseException.class, () -> FileUtil.copyFile(missing.toFile(), child.toFile()));
        assertEquals(CommonErrorCode.FILE_OR_DIR_ERROR, read.getErrorCode());
        assertInstanceOf(IOException.class, read.getCause());
        var write = assertThrows(BaseException.class, () -> FileUtil.copyFile(file.toString(), child.toString()));
        assertEquals(CommonErrorCode.FILE_OR_DIR_ERROR, write.getErrorCode());
        assertInstanceOf(IOException.class, write.getCause());
        assertTrue(Files.isRegularFile(file));
    }

    /** 指定済みの区切り文字や改行コードを変更しない。 */
    @Test
    void preservesFileConventions() {
        assertEquals(new File("a/b"), FileUtil.convertPathFile("a/b", FileSeparator.LINUX));
        assertEquals(new File("a\\b"), FileUtil.convertPathFile("a\\b", FileSeparator.WINDOWS));
        assertEquals(new File("file"), FileUtil.convertPathFile("file", FileSeparator.SYSTEM));
        assertEquals(File.separator, FileSeparator.SYSTEM.getValue());
        assertEquals(FileExtension.JSON, FileExtension.of(".json"));
        assertEquals(".csv", FileExtension.CSV.getValue());
        assertEquals(LineFeedType.LF, LineFeedType.of("\n"));
        assertEquals("\r\n", LineFeedType.CRLF.getValue());
    }
}
