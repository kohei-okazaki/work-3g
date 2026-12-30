# Python の実装

- [Python CI](../../ha-infra/ci/buildspec-python-ci.yml) に従い、Track は 3.14.11、計算 API・補助ツールは 3.15.3 で対象別に venv を作る。対象ごとに requirements を導入して `python -m pip check` を行い、各 API の ruff.toml の target-version と照合する。[環境の再作成](../../ha-docs/content/04_plans/1439/migration.md)
- 既存のモジュール分割、命名、型ヒント、例外処理、ログ形式を踏襲する。
