# Batch と内部 API の HTTP 再現手順

[#1388 のローカル検証](verification.md#ローカルでの再実行)の補足。標準 JUnit 実行後の隔離コピーで、リポジトリルートから次のブロックを Bash で実行する。JDK 25、同じホスト上の Surefire レポートとクラスファイル、Track の専用 venv が必要。今回の再実行は Python 3.14.8、Django 5.2.20。Java と Track を別々にコピーした場合は `Path("ha_track")` を Track のディレクトリに合わせる。

- AWS 設定・認証情報・実データのない環境で、8081・8082・8086 が空いていることを確認する。環境変数やプロファイルでデータソースやプロキシを上書きしない。テストのクラスパスは自身がビルドしたものだけを使う。
- H2 を使う一般 API と管理 API を順に起動する。Batch の JVM 内だけでサービス名をループバックに向け、[監視クライアント](../../../../ha-batch/src/main/java/jp/co/ha/batch/healthcheck/ActuatorHealthCheckClient.java)で各 liveness の HTTP 200・UP を確認する。
- 次に [Batch の変換処理](../../../../ha-batch/src/main/java/jp/co/ha/batch/healthInfoMigrate/HealthInfoMigrateProcessor.java)で架空の 1 件を作り、[Java クライアント](../../../../ha-business/src/main/java/jp/co/ha/business/api/track/HealthInfoMigrateApi.java)から [Django](../../../../ha_track/api/views.py) に送る。署名鍵は試験中にだけ生成し、保存先をモックに固定する。
- 正常終了時は 8081・8082 がともに `HTTP 200 UP`、8086 が `HTTP 401, 200 / writes 0, 1`。最初の 401 は鍵不一致の拒否を確認するための想定結果。失敗時は終了コード、実行段階、件数だけを記録する。秘密値、要求本文、クラスパス、子プロセスの出力は共有しない。

```bash
set -euo pipefail
work=$(mktemp -d)
cat > "$work/Server.java" <<'JAVA'
import org.springframework.boot.SpringApplication;

class Server {
    public static void main(String[] args) throws Exception {
        try (var app = SpringApplication.run(Class.forName(args[0]),
                "--spring.profiles.active=local", "--server.address=127.0.0.1",
                "--spring.datasource.url=jdbc:h2:mem:check9", "--spring.datasource.username=sa",
                "--spring.datasource.password=", "--spring.flyway.enabled=false",
                "--logging.level.root=OFF", "--logging.level.jp.co.ha=OFF")) {
            if (!args[1].equals(app.getEnvironment().getProperty("local.server.port"))) {
                throw new AssertionError("port");
            }
            var check = new ProcessBuilder("java", "-Djdk.net.hosts.file=hosts",
                    "@ha-batch", "Client.java", args[2]).inheritIO().start();
            if (check.waitFor() != 0) throw new AssertionError("liveness");
        }
    }
}
JAVA
cat > "$work/Client.java" <<'JAVA'
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.springframework.web.client.RestClient;
import jp.co.ha.batch.healthcheck.ActuatorHealthCheckClient;
import jp.co.ha.batch.healthInfoMigrate.HealthInfoMigrateProcessor;
import jp.co.ha.business.api.track.HealthInfoMigrateApi;
import jp.co.ha.business.api.track.response.BaseTrackApiResponse.TrackApiResult;
import jp.co.ha.business.io.file.properties.HealthInfoProperties;
import jp.co.ha.common.web.api.ApiConnectInfo;
import jp.co.ha.db.entity.HealthInfo;

class Client {
    public static void main(String[] args) throws Exception {
        if (args.length == 1) {
            var monitor = new ActuatorHealthCheckClient(RestClient.builder());
            var info = new ApiConnectInfo().withUrlSupplier(() -> ActuatorHealthCheckClient.livenessUrl(args[0]));
            if (!monitor.isUp(info) || info.getHttpStatus().value() != 200) throw new AssertionError();
            return;
        }
        var properties = new HealthInfoProperties("", "", "", "", "", "", true);
        var row = new HealthInfo();
        row.setSeqUserId(123L);
        row.setSeqHealthInfoId(456L);
        row.setHeight(new BigDecimal("170.0"));
        row.setWeight(new BigDecimal("65.0"));
        row.setBmi(new BigDecimal("22.5"));
        row.setStandardWeight(new BigDecimal("63.6"));
        row.setHealthInfoRegDate(LocalDateTime.of(2025, 1, 1, 12, 0));
        var request = new HealthInfoMigrateProcessor(properties).process(row);
        String key = System.getenv("TRACK_SIGNING_KEY");
        for (boolean valid : new boolean[] { false, true }) {
            var client = new HealthInfoMigrateApi(RestClient.builder(), valid ? key : key + "x");
            var info = new ApiConnectInfo().withUrlSupplier(() -> "http://ha-track:8086/api/healthinfo/");
            var result = client.callApi(request, info);
            if (!valid && result.getResult() != TrackApiResult.FAILURE) throw new AssertionError();
            if (valid && (result.getResult() != TrackApiResult.SUCCESS || result.getSyncedAt() == null
                    || info.getHttpStatus().value() != 200)) throw new AssertionError();
        }
    }
}
JAVA
python -B - "$work" <<'PY'
import os
import secrets
import subprocess
import sys
import threading
import xml.etree.ElementTree as ET
from pathlib import Path
from unittest.mock import patch
from wsgiref.simple_server import WSGIRequestHandler, make_server

work = Path(sys.argv[1]).resolve()
sys.path.insert(0, str(Path("ha_track").resolve()))
os.environ.update(AWS_EC2_METADATA_DISABLED="true", AWS_CONFIG_FILE=str(work/"no-config"),
                  AWS_SHARED_CREDENTIALS_FILE=str(work/"no-credentials"))
(work/"hosts").write_text("127.0.0.1 ha-api ha-root-api ha-track localhost\n", encoding="ascii")
for module in ("ha-api", "ha-root-api", "ha-batch"):
    report = next(Path(module, "target/surefire-reports").glob("TEST-*.xml"))
    cp = ET.parse(report).find(".//property[@name='java.class.path']").attrib["value"]
    (work/module).write_text('-classpath "' + cp.replace("\\", "/") + '"\n', encoding="utf-8")

def java(*args):
    subprocess.run(["java", *args], cwd=work, capture_output=True, check=True, timeout=180)

java("@ha-api", "Server.java", "jp.co.ha.api.Application", "8081", "http://ha-api:8081/api/")
print("8081 HTTP 200 UP")
java("@ha-root-api", "Server.java", "jp.co.ha.root.Application", "8082", "http://ha-root-api:8082/api/root/")
print("8082 HTTP 200 UP")

os.environ.update(DJANGO_SETTINGS_MODULE="ha_track.settings", DJANGO_LOG_DIR=str(work/"logs"),
                  APP_ENV="local", DJANGO_ALLOWED_HOSTS="ha-track", DJANGO_SECRET_KEY=secrets.token_urlsafe(42),
                  TRACK_SIGNING_KEY=secrets.token_urlsafe(42), HEALTH_INFO_DYNAMODB_TABLE_NAME="health_info_local")
from django.core.wsgi import get_wsgi_application

app = get_wsgi_application()
observed = []

class Handler(WSGIRequestHandler):
    def log_request(self, code, size):
        observed.append((int(code), put.call_count))

with patch("api.views.put_dynamo_db") as put, make_server("127.0.0.1", 8086, app, handler_class=Handler) as server:
    thread = threading.Thread(target=server.serve_forever)
    thread.start()
    try:
        java("-Djdk.net.hosts.file=hosts", "@ha-batch", "Client.java")
    finally:
        server.shutdown()
        thread.join()
if observed != [(401, 0), (200, 1)]:
    raise RuntimeError(observed)
print("8086 HTTP 401, 200 / writes 0, 1")
PY
```
