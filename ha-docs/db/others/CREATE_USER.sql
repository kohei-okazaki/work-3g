-- for local
-- ホストのMySQLに手動作成する例。生成されたパスワードは .env の SPRING_DATASOURCE_PASSWORD に保存する。
CREATE USER 'app_user'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
-- ユーザ権限の設定
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES ON work3g.* TO 'app_user'@'localhost';
FLUSH PRIVILEGES;


-- for dev
-- devの初回セットアップ例。生成されたパスワードはParameter StoreのSecureStringに保存する。
CREATE USER 'app_user'@'%' IDENTIFIED BY RANDOM PASSWORD;
-- ユーザ権限の設定
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, DROP, INDEX, REFERENCES ON work3g.* TO 'app_user'@'%';
FLUSH PRIVILEGES;
