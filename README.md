# PaCaRa

交通系IC（FeliCa / NFC-F）カードの **残高** と **利用履歴** を読み取って表示する Android アプリ（公開・機能限定版）。

---

## このリポジトリについて

本リポジトリは **公開版（機能限定）** です。交通系ICの残高・利用履歴の読み取りに機能を絞っています。

- ✅ 交通系IC（システムコード `0x0003`）: **残高** と **利用履歴** の表示
- ✅ 利用履歴（16バイト）を **日付・処理/機器種別・入出場駅コード・残高・増減額** にパースして一覧表示
- 🚫 **駅名表示は非対応**（駅は **駅コードを数値表示**。駅名データ機能は含みません）
- 🚫 **電子マネー（Edy/nanaco/WAON 等）は非対応**

## 概要

| 項目 | 値 |
|------|-----|
| applicationId | `com.gmail.morningcloud.mail.pacara` |
| namespace（Javaパッケージ） | `com.gmail.morningcloud.mail` |
| 言語 | Java |
| compileSdk / targetSdk | 36（Android 16） |
| minSdk | 26（Android 8.0） |
| 依存 | AndroidX AppCompat / Material / RecyclerView / ConstraintLayout |
| 権限 | `android.permission.NFC` のみ（インターネット権限なし／ストレージ権限なし） |

## 設計（主なクラス）

| クラス | 役割 |
|--------|------|
| `MainActivity` | NFC前面読み取りの制御と結果表示 |
| `nfc/FelicaProtocol` | FeliCa低レベルコマンド（Polling / Read Without Encryption）の組立・送受信 |
| `nfc/FelicaCard` | 接続→Polling→履歴読み出しのオーケストレーション |
| `nfc/TransitLog` | 履歴1レコード（16バイト）のパース結果モデル |
| `nfc/TransactionType` | 処理種別・機器種別コード→名称の変換（公開資料ベース） |
| `nfc/CardData` | 読み取り結果（IDm・交通系履歴）の入れ物 |
| `ui/HistoryAdapter` | 利用履歴の RecyclerView 表示（駅はコード数値表示） |

## 動作要件 / 既知の制約

- **駅名は非対応**（駅コードを数値で表示）。駅名表示機能は本公開版には含みません。
- 対応カードは交通系IC共通領域（Suica/PASMO/ICOCA 等）を想定。

## 使い方

1. ビルドしたAPKをAndroid端末にインストールして起動します。
2. 端末のNFCを有効にします。
3. 交通系ICカード（Suica/PASMO/ICOCA 等）を端末の背面にかざします。
4. **残高**と**利用履歴**（日付・処理/機器種別・入出場駅コード・残高・増減額）が一覧表示されます。

## ビルド

1. Android SDK（API 36 / build-tools 37）を用意し、`local.properties` の `sdk.dir` を設定
   （`local.properties.sample` を参考に）。
2. **AGP 8.10 対応版の Android Studio** で開く。または CLI:

```bash
./gradlew assembleDebug
```

生成物: `app/build/outputs/apk/debug/app-debug.apk`

## 法的留意

- 本アプリは独自実装だが、交通系ICの読み取り・表示に関する各種仕様・商標の扱いは各権利者の規約に従うこと。

## ライセンス

**PolyForm Noncommercial License 1.0.0** — 非商用利用は自由、商用利用には著作権者の許可が必要です。
詳細は [LICENSE](LICENSE) を参照。

Copyright (c) 2026 morningcloud
