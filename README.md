# アイデア判定 (Android)

Notionの「アイデア在庫」から未判定のアイデアを1件ずつ表示し、採用・保留・却下を判定してNotionに書き込むAndroidアプリ。

「見直す」では、判定済みのアイデアを一覧で読み返し、コメント(Notionの「メモ」)を書き足したり、判定を変えたりできる。

## インストール

1. スマホで [Releases の latest](../../releases/tag/latest) を開き、`idea-judge.apk` をダウンロードする
2. 「提供元不明のアプリ」のインストールを許可して開く

## Notionとの接続

おすすめはパーソナルアクセストークン(自分の権限で動くので、ページへの接続が不要)。

1. https://www.notion.so/developers/tokens で「New token」を押す
2. 名前を付け、Notion API にチェックして作成し、表示されたトークンをコピーする
3. アプリの初回画面でトークンを貼り付けて保存する

接続用トークン(app.notion.com/developers/connections で作る)を使う場合は、Notionの「アイデア量産」ページの「…」→「接続」でその接続も追加する。

トークンはスマホの中だけに保存され、このリポジトリには含まれない。

## ビルド

`main` に push すると GitHub Actions が APK をビルドし、Releases の `latest` を更新する。
