package io.github.morning_cloud.pacara.nfc;

import androidx.annotation.NonNull;

import java.util.Locale;

/**
 * 交通系IC（Suica系）の利用履歴 1レコード（16バイト）をパースしたモデル。
 *
 * <p>公開仕様に基づく一般的なバイト配置:</p>
 * <pre>
 *   byte 0      : 機器種別
 *   byte 1      : 処理種別
 *   byte 2-3    : （支払区分・予備 など。本実装では未使用）
 *   byte 4-5    : 日付（上位7bit=年(2000起点) / 4bit=月 / 下位5bit=日）
 *   byte 6      : 入場 線区コード
 *   byte 7      : 入場 駅順コード
 *   byte 8      : 出場 線区コード
 *   byte 9      : 出場 駅順コード
 *   byte 10-11  : 残高（リトルエンディアン, 円）
 *   byte 12-14  : 連番（3バイト, ビッグエンディアン）
 *   byte 15     : リージョン等
 * </pre>
 *
 * <p>※ 駅コード→駅名の変換は、ライセンス上安全なデータ源が別途必要なため本バージョンでは行わず、
 * コード値をそのまま保持・表示する。</p>
 */
public final class TransitLog {

    public final int deviceType;   // 機器種別
    public final int processType;  // 処理種別
    public final int year;         // 西暦（0 の場合は日付なし）
    public final int month;
    public final int day;
    public final int inLine;       // 入場 線区
    public final int inStation;    // 入場 駅順
    public final int outLine;      // 出場 線区
    public final int outStation;   // 出場 駅順
    public final int balance;      // 残高（円）
    public final int sequence;     // 連番

    private TransitLog(byte[] b) {
        this.deviceType = b[0] & 0xFF;
        this.processType = b[1] & 0xFF;

        int dateRaw = ((b[4] & 0xFF) << 8) | (b[5] & 0xFF);
        if (dateRaw == 0) {
            this.year = 0;
            this.month = 0;
            this.day = 0;
        } else {
            this.year = 2000 + ((dateRaw >> 9) & 0x7F);
            this.month = (dateRaw >> 5) & 0x0F;
            this.day = dateRaw & 0x1F;
        }

        this.inLine = b[6] & 0xFF;
        this.inStation = b[7] & 0xFF;
        this.outLine = b[8] & 0xFF;
        this.outStation = b[9] & 0xFF;

        // 残高はリトルエンディアン
        this.balance = ((b[11] & 0xFF) << 8) | (b[10] & 0xFF);

        this.sequence = ((b[12] & 0xFF) << 16) | ((b[13] & 0xFF) << 8) | (b[14] & 0xFF);
    }

    /**
     * 16バイトのブロックをパースする。空レコード（全0やデータ無し）は null を返す。
     */
    public static TransitLog parse(byte[] block) {
        if (block == null || block.length < 16) {
            return null;
        }
        // 機器種別・処理種別・日付がすべて0なら未使用レコードとみなす
        boolean empty = block[0] == 0 && block[1] == 0 && block[4] == 0 && block[5] == 0;
        if (empty) {
            return null;
        }
        return new TransitLog(block);
    }

    /** 日付を "yyyy/MM/dd" で返す（日付なしは空文字）。 */
    public String dateString() {
        if (year == 0) {
            return "";
        }
        return String.format(Locale.JAPAN, "%04d/%02d/%02d", year, month, day);
    }

    /** 入場駅コード（"線区-駅順"）。鉄道系以外は空。 */
    public String inStationCode() {
        if (!TransactionType.isRail(processType) || (inLine == 0 && inStation == 0)) {
            return "";
        }
        return String.format(Locale.JAPAN, "%d-%d", inLine, inStation);
    }

    /** 出場駅コード（"線区-駅順"）。鉄道系以外は空。 */
    public String outStationCode() {
        if (!TransactionType.isRail(processType) || (outLine == 0 && outStation == 0)) {
            return "";
        }
        return String.format(Locale.JAPAN, "%d-%d", outLine, outStation);
    }

    @NonNull
    @Override
    public String toString() {
        return dateString() + " " + TransactionType.processName(processType)
                + " ¥" + balance;
    }
}
