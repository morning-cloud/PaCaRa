package io.github.morning_cloud.pacara.nfc;

import java.util.ArrayList;
import java.util.List;

/**
 * 1枚のカードから読み取った結果をまとめた入れ物（交通系IC）。
 */
public final class CardData {

    /** カード製造ID（IDm, 8バイト）。 */
    public final byte[] idm;
    /** 交通系ICの利用履歴（index 0 が最新）。 */
    public final List<TransitLog> history;
    /** 履歴の読み出しが通信エラーで途中終了したか（true なら履歴は先頭の一部のみ）。 */
    public final boolean interrupted;

    public CardData(byte[] idm, List<TransitLog> history, boolean interrupted) {
        this.idm = idm;
        this.history = history != null ? history : new ArrayList<>();
        this.interrupted = interrupted;
    }

    /** 交通系ICの最新残高（最新レコードの残高）。履歴が無ければ -1。 */
    public int currentBalance() {
        if (history.isEmpty()) {
            return -1;
        }
        return history.get(0).balance;
    }

    /**
     * このカードが、前回読んだ {@code previous} と同じカード・同じ状態（最新の履歴が同一）か。
     * 途中で途切れた読み取り結果で、前回の完全な結果を上書きしないための判定に使う。
     */
    public boolean isSameStateAs(CardData previous) {
        if (previous == null || history.isEmpty() || previous.history.isEmpty()) {
            return false;
        }
        if (!java.util.Arrays.equals(idm, previous.idm)) {
            return false;
        }
        TransitLog a = history.get(0);
        TransitLog b = previous.history.get(0);
        return a.sequence == b.sequence && a.balance == b.balance;
    }

    /** IDm を 16進文字列で返す。 */
    public String idmHex() {
        if (idm == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : idm) {
            sb.append(String.format("%02X", b & 0xFF));
        }
        return sb.toString();
    }

    /** 交通系履歴が無い（＝読めなかった）か。 */
    public boolean isEmpty() {
        return history.isEmpty();
    }
}
