package io.github.morning_cloud.pacara.nfc;

import android.util.Log;

import io.github.morning_cloud.pacara.BuildConfig;

/**
 * カード読み取りの診断ログ（logcat）。
 *
 * <p>確認方法: {@code adb logcat -s PaCaRa}</p>
 *
 * <p>どの段階（Polling / 履歴読み出し / 解析）で、なぜ止まったかを追えるように、
 * 送受信したコマンド・応答長・ステータス・所要時間・例外を出力する。
 * IDm や履歴の中身など、カード固有のデータ（16進ダンプ）はデバッグビルドでのみ出力する。</p>
 */
public final class NfcLog {

    /** logcat のタグ。 */
    public static final String TAG = "PaCaRa";

    private NfcLog() {
    }

    public static void d(String message) {
        Log.d(TAG, message);
    }

    public static void w(String message) {
        Log.w(TAG, message);
    }

    public static void w(String message, Throwable error) {
        Log.w(TAG, message, error);
    }

    /** 例外を「クラス名: メッセージ」の1行にする。 */
    public static String describe(Throwable error) {
        return error.getClass().getSimpleName() + ": " + error.getMessage();
    }

    /**
     * バイト列をログ用の文字列にする。デバッグビルドでは16進ダンプ、
     * リリースビルドではカード固有データを残さないよう長さのみ。
     */
    public static String hex(byte[] data) {
        if (data == null) {
            return "null";
        }
        if (!BuildConfig.DEBUG) {
            return "<" + data.length + " bytes>";
        }
        StringBuilder sb = new StringBuilder(data.length * 2);
        for (byte b : data) {
            sb.append(String.format("%02X", b & 0xFF));
        }
        return sb.toString();
    }
}
