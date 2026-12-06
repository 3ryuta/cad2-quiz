# cad2-quiz

3次元CAD利用技術者試験2級（知識を問う筆記・CBT試験）の学習用Androidアプリです。スマホの隙間時間に、分野別の4択問題を解き、間違えた問題だけを繰り返し復習できます。個人用の非公開リポジトリです。

試験の出題範囲・試験時間・受験料などの最新情報は、コンピュータ教育振興協会（ACSP）の公式サイトで確認してください。

## 機能

- 分野別の4択演習（1回10問）。解答後に正誤・解説・出典を表示
- 直近で不正解の問題を「復習待ち」にして再出題
- 問題ファイル（JSON）の読み込み
- 学習データ（履歴・復習の状態）の書き出しと読み込み
- 通信しない・権限を要求しない・オフラインで動く

同梱の問題は、一般的な用語の説明をもとにした自作の100問（各分野25問）で、`reviewed: false`（未確認）です。内容は必ず公式ガイドブックなどで確かめてください。起動のたびに、端末にない `id` の問題だけを追加します（読み込んだ問題や履歴は書き換えません）。公式のサンプル問題・過去問は著作物のため、同梱も読み込み用ファイルへの転載もしないでください。

## 問題ファイルの形式

```json
{
  "schemaVersion": 1,
  "app": "cad2-quiz-questions",
  "questions": [
    {
      "id": "concept-0001",
      "category": "concept",
      "text": "問題文",
      "choices": ["選択肢1", "選択肢2", "選択肢3", "選択肢4"],
      "answerIndex": 1,
      "explanation": "解説",
      "source": "出典",
      "reviewed": true
    }
  ]
}
```

- `category`：`concept`／`modeling`／`data`／`utilization`
- 選択肢は4つ、`answerIndex` は0〜3。条件を外れたファイルは読み込まれず、理由が表示されます
- 同じ `id` の問題は、確認のうえ上書きされます

## ビルド

1. JDK 17 以上と Android SDK（Android Studio）を用意する
2. 初回だけ、ラッパーを作ってコミットする：`gradle wrapper --gradle-version 8.11.1`
3. ロジックのテスト：`./gradlew :core:test`
4. APK のビルド：`./gradlew assembleDebug`

## インストール

Release の APK をダウンロードし、`adb install -r` で入れます。署名鍵は `scripts/android-signing.cmd` で作成・登録します。

```
gh release download --repo 3ryuta/cad2-quiz --pattern "*.apk" --dir release --clobber
adb devices
adb -s <adb devices に出た名前> install -r release/<ファイル名>.apk
```

## Web 版（GitHub Pages）

同梱の問題を、ブラウザ（PC・iPhone など）でも解けます。分野別の4択演習・復習待ち・正答率・学習データの書き出しと読み込みに対応します（問題ファイルの読み込みは Android 版だけ）。学習データはブラウザの中（localStorage）に保存し、Android 版と同じ形式の JSON でやりとりできます。

- 公開先：https://3ryuta.github.io/cad2-quiz/
- main に push すると `.github/workflows/pages.yml` がテスト（`node --test web/test/*.test.mjs`）のあと公開します
- 初回だけ、リポジトリの Settings → Pages → Build and deployment の Source を「GitHub Actions」にする
- 手元で見る：

```
New-Item -ItemType Directory -Force _site | Out-Null
Copy-Item web/index.html, web/style.css, web/*.mjs _site/
Copy-Item app/src/main/assets/sample_questions.json _site/questions.json
python -m http.server 8000 -d _site
```

## 外部への送信

なし。

## ライセンス

MIT
