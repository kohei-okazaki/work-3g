import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * モジュールごとの静的解析レポートを、既知の指摘一覧と照合する。
 *
 * @version 1.0.0
 */
public class JavaQualityGate {

    /**
     * Mavenのモジュールに対し、レポートの存在と新規指摘の有無を確認する。
     *
     * @param args
     *     モード、モジュールディレクトリー、ビルド出力先、パッケージ種別の順
     * @throws Exception
     *     レポートや基準ファイルを読み取れない場合
     * @throws IllegalArgumentException
     *     引数の数またはモードが正しくない場合
     * @throws IllegalStateException
     *     必須のレポートがない場合、または新規指摘がある場合
     */
    public static void main(String[] args) throws Exception {
        if (args.length != 4 || !List.of("check", "list").contains(args[0])) {
            throw new IllegalArgumentException("Usage: JavaQualityGate.java check|list module target packaging");
        }
        if ("pom".equals(args[3])) {
            return;
        }
        var module = Path.of(args[1]).toAbsolutePath().normalize();
        var target = Path.of(args[2]).toAbsolutePath().normalize();
        var findings = new ArrayList<Finding>();
        findings.addAll(checkstyle(module, target.resolve("checkstyle-result.xml")));
        findings.addAll(spotbugs(module, target.resolve("spotbugsXml.xml")));
        if ("list".equals(args[0])) {
            findings.stream().map(Finding::key).sorted().forEach(System.out::println);
            return;
        }
        if (!Files.isRegularFile(target.resolve("site/jacoco/jacoco.xml"))) {
            throw new IllegalStateException(module.getFileName() + ": JaCoCo XML is missing");
        }
        var baseline = module.resolveSibling("ha-tools").resolve("config/java-static-analysis-baseline.tsv");
        compare(module.getFileName().toString(), findings, baseline);
    }

    /**
     * Checkstyleの検出箇所を、ルールとソース行を使って行番号に依存しない形にする。
     *
     * @param module
     *     解析したモジュールのディレクトリー
     * @param report
     *     Checkstyle XMLのパス
     * @return 比較対象の指摘
     * @throws Exception
     *     XMLまたは対象ファイルの読み込みに失敗した場合
     */
    private static List<Finding> checkstyle(Path module, Path report) throws Exception {
        var files = readXml(report, "checkstyle").getElementsByTagName("file");
        var findings = new ArrayList<Finding>();
        for (int i = 0; i < files.getLength(); i++) {
            var file = (Element) files.item(i);
            var errors = file.getElementsByTagName("error");
            if (errors.getLength() == 0) {
                continue;
            }
            var sourceFile = module.resolve(file.getAttribute("name")).normalize();
            var relative = module.relativize(sourceFile).toString().replace('\\', '/');
            var lines = Files.readAllLines(sourceFile);
            for (int j = 0; j < errors.getLength(); j++) {
                var error = (Element) errors.item(j);
                int line = Integer.parseInt(error.getAttribute("line"));
                String source = line > 0 && line <= lines.size() ? lines.get(line - 1).strip() : "";
                String rule = error.getAttribute("source");
                String key = String.join("\t", "checkstyle", module.getFileName().toString(),
                        relative, rule, digest(source));
                findings.add(new Finding(key, relative + ":" + line + " " + error.getAttribute("message")));
            }
        }
        return findings;
    }

    /**
     * SpotBugsが出力する指摘のハッシュを、型とクラスに関連付ける。
     *
     * @param module
     *     解析したモジュールのディレクトリー
     * @param report
     *     SpotBugs XMLのパス
     * @return 比較対象の指摘
     * @throws Exception
     *     XMLの読み込みに失敗した場合
     * @throws IllegalStateException
     *     指摘にハッシュが含まれない場合
     */
    private static List<Finding> spotbugs(Path module, Path report) throws Exception {
        var bugs = readXml(report, "BugCollection").getElementsByTagName("BugInstance");
        var findings = new ArrayList<Finding>();
        for (int i = 0; i < bugs.getLength(); i++) {
            var bug = (Element) bugs.item(i);
            var owner = (Element) bug.getElementsByTagName("Class").item(0);
            String className = owner.getAttribute("classname");
            String type = bug.getAttribute("type");
            String hash = bug.getAttribute("instanceHash");
            if (hash.isBlank()) {
                throw new IllegalStateException("SpotBugs hash is missing: " + className + " " + type);
            }
            String key = String.join("\t", "spotbugs", module.getFileName().toString(), className, type, hash);
            findings.add(new Finding(key, className + " " + type + " (" + hash + ")"));
        }
        return findings;
    }

    /**
     * 外部リソースを解決せずに静的解析レポートを読み込む。
     *
     * @param report
     *     読み込むレポート
     * @param rootElement
     *     想定するルート要素名
     * @return 解析済みレポート
     * @throws Exception
     *     レポートが存在しない、またはXMLとして読み取れない場合
     * @throws IllegalStateException
     *     ルート要素名が想定と異なる場合
     */
    private static Document readXml(Path report, String rootElement) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        var document = factory.newDocumentBuilder().parse(report.toFile());
        if (!rootElement.equals(document.getDocumentElement().getTagName())) {
            throw new IllegalStateException("Unexpected XML report: " + report);
        }
        return document;
    }

    /**
     * 同一キーの指摘件数も照合し、基準に含まれない指摘をビルド失敗として報告する。
     *
     * @param module
     *     比較対象のモジュール名
     * @param findings
     *     今回の解析結果
     * @param baseline
     *     既知の指摘を保存するファイル
     * @throws IOException
     *     基準ファイルを読み込めない場合
     * @throws IllegalStateException
     *     基準ファイルに含まれない指摘がある場合
     */
    private static void compare(String module, List<Finding> findings, Path baseline) throws IOException {
        Map<String, Integer> remaining = new HashMap<>();
        for (String line : Files.readAllLines(baseline)) {
            if (!line.isBlank() && !line.startsWith("#")) {
                remaining.merge(line, 1, Integer::sum);
            }
        }
        var added = new ArrayList<String>();
        for (var finding : findings) {
            if (remaining.getOrDefault(finding.key(), 0) == 0) {
                added.add(finding.details());
            } else {
                remaining.computeIfPresent(finding.key(), (key, count) -> count - 1);
            }
        }
        if (!added.isEmpty()) {
            added.forEach(System.err::println);
            throw new IllegalStateException(module + ": " + added.size() + " new static analysis finding(s)");
        }
        System.out.println(module + ": no new static analysis findings (" + findings.size() + " known)");
    }

    /**
     * ソース行を安定した比較キーに変換する。
     *
     * @param source
     *     前後の空白を除去したソース行
     * @return SHA-256の16進表現
     * @throws NoSuchAlgorithmException
     *     SHA-256が利用できない場合
     */
    private static String digest(String source) throws NoSuchAlgorithmException {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(source.getBytes(StandardCharsets.UTF_8)));
    }

    /**
     * 既知の指摘との比較キーと、失敗時に表示する詳細を保持する。
     *
     * @param key
     *     比較用の安定した識別子
     * @param details
     *     解析対象の場所と指摘内容
     * @version 1.0.0
     */
    public record Finding(String key, String details) {
    }
}
