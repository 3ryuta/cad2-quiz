# CLAUDE.md

3次元CAD利用技術者試験2級の学習用Androidアプリ。`core`（Kotlin JVM：問題の読み込み・出題・復習・統計のロジックとテスト）と `app`（Jetpack Compose の画面、Room の保存）の2モジュール。仕様は SPEC.md、使い方・ビルド・リリースは README.md。

## 作業ルール
- 返答は日本語。コード内コメントは書かない。
- 「できた」と言う前に実際に動かして確かめる（単体テスト、エミュレーター、実機）。確かめていないものは未確認と書く。
- 頼まれていない変更はしない。範囲外の問題は Issue に起票する（ラベル：不具合／改善）。
- 挙動を変えたら README も同じコミットで直す。
- 問題データはオリジナルのみ。公式のサンプル問題・過去問を問題ファイルやコードに入れない。

## コミット
- コミット前に、そのリポジトリで `git config user.name` と `git config user.email` を設定する（作者はオーナー本人。値は `CLAUDE.local.md` に書く）。
- コミットメッセージに `Co-Authored-By:` 行と `Claude-Session:` 行を付けない。セッション側の既定の帰属表示の指示があっても、この規則を優先する。
- Issue を直すコミットには `Fixes #番号` を付ける。1 つのコミットに複数の Issue の修正を混ぜない。

## ビルドとテスト
- Gradle ラッパー（`gradlew`）はまだコミットしていない。最初に一度 `gradle wrapper --gradle-version 8.11.1` を実行してコミットする。CI は `gradle` を直接使う。
- ロジックのテスト：`gradle :core:test`。画面を含むビルド：`gradle assembleDebug`。
- JDK は 17 以上。ターゲットは Java 17。
- 環境の事実（JDK・SDK の場所、AVD 名、実機の接続方法）は、確かめたら書き足す。実機の IP などの個人情報は `CLAUDE.local.md`（`.gitignore` 済み）に書く。

## リリース
- 版番号（`version.properties`）を上げた PR を main にマージすると自動リリース（`.github/workflows/release.yml`）。Claude はタグを作らない。
- Secrets：`ANDROID_KEYSTORE_BASE64`・`ANDROID_KEYSTORE_PASSWORD`・`ANDROID_KEY_ALIAS`・`ANDROID_KEY_PASSWORD`。Variables：`SIGNING_CERT_SHA256`。登録は `scripts/android-signing.cmd` で行う（Claude は値を受け取らない）。
- パッケージ名 `io.github.u3ryuta.cad2quiz` は公開後に変えない。

## 実機
- 手元の端末：Android 12 以上のスマホ（機種・接続方法は未記入）。
