package com.gmail.morningcloud.mail.nfc;

import android.nfc.Tag;
import android.nfc.tech.NfcF;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * FeliCa（交通系IC）カードから残高・利用履歴を読み取る高レベルAPI。
 *
 * <p>手順:</p>
 * <ol>
 *   <li>{@link NfcF} に接続</li>
 *   <li>共通領域（システムコード 0x0003）を Polling で選択し IDm を取得</li>
 *   <li>利用履歴サービス（0x090F）のブロックを 0 から順に読み、空になるまで収集</li>
 * </ol>
 */
public final class FelicaCard {

    /** 読み出す履歴ブロックの上限（Suica系は概ね最大20件）。 */
    private static final int MAX_HISTORY_BLOCKS = 20;

    private FelicaCard() {
    }

    /**
     * タグからカード情報を読み取る。NFC-F でない、または読み取り不可の場合は null。
     *
     * @param tag {@link android.nfc.NfcAdapter.ReaderCallback} で受け取った Tag
     * @return 読み取り結果。失敗時は null
     */
    public static CardData read(Tag tag) throws IOException {
        NfcF nfcF = NfcF.get(tag);
        if (nfcF == null) {
            return null; // FeliCa(NFC-F) 非対応タグ
        }

        nfcF.connect();
        try {
            // 1) 共通領域を選択して IDm を取得
            byte[] idm;
            try {
                byte[] polling = FelicaProtocol.polling(nfcF, FelicaProtocol.SYSTEM_CODE_COMMON);
                idm = FelicaProtocol.extractIdm(polling);
            } catch (Exception e) {
                idm = null;
            }
            // Polling で取れない場合はタグのIDをフォールバックに使う
            if (idm == null) {
                idm = tag.getId();
            }
            if (idm == null || idm.length != 8) {
                return null; // 交通系IC 共通領域を持たないカード
            }

            // 2) 交通系IC 利用履歴を読み出す
            List<TransitLog> history = new ArrayList<>();
            for (int block = 0; block < MAX_HISTORY_BLOCKS; block++) {
                byte[] raw;
                try {
                    raw = FelicaProtocol.readBlock(
                            nfcF, idm, FelicaProtocol.SERVICE_CODE_HISTORY, block);
                } catch (Exception e) {
                    break; // 通信エラーで打ち切り
                }
                if (raw == null) {
                    break; // これ以上履歴は無い
                }
                TransitLog log = TransitLog.parse(raw);
                if (log == null) {
                    break; // 空レコードに到達
                }
                history.add(log);
            }

            return new CardData(idm, history);
        } finally {
            try {
                nfcF.close();
            } catch (Exception ignored) {
                // クローズ失敗は無視
            }
        }
    }
}
