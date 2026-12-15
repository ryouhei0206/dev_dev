# アイデア判定 (Android)

Notionの「アイデア在庫」から未判定のアイデアを1件ずつ表示し、採用・保留・却下を判定してNotionに書き込むAndroidアプリ。

## インストール

1. スマホで [Releases の latest](../../releases/tag/latest) を開き、`idea-judge.apk` をダウンロードする
2. 「提供元不明のアプリ」のインストールを許可して開く

## Notionとの接続

1. https://www.notion.so/profile/integrations で新しいインテグレーション(内部)を作る
2. 「内部インテグレーションシークレット」をコピーする
3. Notionの「アイデア量産」ページの「…」→「接続」で、作ったインテグレーションを追加する
4. アプリの初回画面でシークレットを貼り付けて保存する

シークレットはスマホの中だけに保存され、このリポジトリには含まれない。

## ビルド

`main` に push すると GitHub Actions が APK をビルドし、Releases の `latest` を更新する。
