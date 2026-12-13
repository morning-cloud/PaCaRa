package com.gmail.morningcloud.mail.nfc;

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

    public CardData(byte[] idm, List<TransitLog> history) {
        this.idm = idm;
        this.history = history != null ? history : new ArrayList<>();
    }

    /** 交通系ICの最新残高（最新レコードの残高）。履歴が無ければ -1。 */
    public int currentBalance() {
        if (history.isEmpty()) {
            return -1;
        }
        return history.get(0).balance;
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
