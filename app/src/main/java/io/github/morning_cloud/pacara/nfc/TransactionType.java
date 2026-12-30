package io.github.morning_cloud.pacara.nfc;

import android.util.SparseArray;

/**
 * 利用履歴レコードの「処理種別」「機器種別」コードを人間可読な名称へ変換する。
 *
 * <p>値は公開されている交通系IC（Suica系）の仕様・資料に基づく一般的な対応表。
 * 網羅ではないため、未知のコードは 16進表記でフォールバック表示する。</p>
 */
public final class TransactionType {

    /** 処理種別（履歴レコードの2バイト目）。 */
    private static final SparseArray<String> PROCESS = new SparseArray<>();
    /** 機器種別（履歴レコードの1バイト目）。 */
    private static final SparseArray<String> DEVICE = new SparseArray<>();

    static {
        PROCESS.put(0x01, "運賃支払（出場）");
        PROCESS.put(0x02, "チャージ（入金）");
        PROCESS.put(0x03, "券購（磁気券購入）");
        PROCESS.put(0x04, "精算");
        PROCESS.put(0x05, "精算（入場精算）");
        PROCESS.put(0x06, "窓口出場");
        PROCESS.put(0x07, "新規（発行）");
        PROCESS.put(0x08, "控除（窓口）");
        PROCESS.put(0x0D, "バス（PiTaPa等）");
        PROCESS.put(0x0F, "バス（均一運賃）");
        PROCESS.put(0x11, "再発行処理");
        PROCESS.put(0x13, "新幹線利用");
        PROCESS.put(0x14, "オートチャージ");
        PROCESS.put(0x15, "オートチャージ（バス）");
        PROCESS.put(0x1F, "バスチャージ");
        PROCESS.put(0x23, "物販（現金併用）");
        PROCESS.put(0x46, "物販");
        PROCESS.put(0x48, "ポイントチャージ");
        PROCESS.put(0x49, "レジ入金（現金併用）");

        DEVICE.put(0x03, "精算機");
        DEVICE.put(0x04, "携帯端末");
        DEVICE.put(0x05, "車載端末（バス）");
        DEVICE.put(0x07, "券売機");
        DEVICE.put(0x08, "券売機");
        DEVICE.put(0x09, "入金機");
        DEVICE.put(0x12, "自動改札機");
        DEVICE.put(0x14, "窓口端末");
        DEVICE.put(0x15, "定期券発売機");
        DEVICE.put(0x16, "簡易改札機");
        DEVICE.put(0x17, "簡易改札機");
        DEVICE.put(0x18, "有人改札（窓口）");
        DEVICE.put(0x1A, "自動精算機");
        DEVICE.put(0x1B, "簡易入金機");
        DEVICE.put(0x1D, "連絡精算機");
        DEVICE.put(0x1F, "精算機");
        DEVICE.put(0x46, "物販端末");
        DEVICE.put(0x48, "券売機");
        DEVICE.put(0xC7, "物販端末（レジ）");
        DEVICE.put(0xC8, "券売機");
    }

    private TransactionType() {
    }

    /** 処理種別名を返す（未知コードは "0x.." 表記）。 */
    public static String processName(int code) {
        String name = PROCESS.get(code);
        return name != null ? name : String.format("不明(0x%02X)", code);
    }

    /** 機器種別名を返す（未知コードは "0x.." 表記）。 */
    public static String deviceName(int code) {
        String name = DEVICE.get(code);
        return name != null ? name : String.format("不明(0x%02X)", code);
    }

    /**
     * 鉄道系（入出場駅コードが意味を持つ）処理かどうかの簡易判定。
     * バス・物販・チャージ等では入出場駅コードは意味を持たない。
     */
    public static boolean isRail(int processCode) {
        switch (processCode) {
            case 0x01: // 運賃支払（出場）
            case 0x04: // 精算
            case 0x05: // 精算（入場精算）
            case 0x06: // 窓口出場
            case 0x13: // 新幹線利用
                return true;
            default:
                return false;
        }
    }
}
