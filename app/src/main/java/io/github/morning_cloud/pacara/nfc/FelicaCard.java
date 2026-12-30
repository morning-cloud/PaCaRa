package io.github.morning_cloud.pacara.nfc;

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

    /**
     * 1コマンドあたりの応答待ち時間（ミリ秒）。端末既定値（Pixel 7a で 255ms）より長くして、
     * かざし位置がずれて電波が弱いときの取りこぼしを減らす。
     */
    private static final int TIMEOUT_MS = 500;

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
            NfcLog.w("card: NFC-F(FeliCa) ではないタグ");
            return null; // FeliCa(NFC-F) 非対応タグ
        }
        NfcLog.d(String.format("card: 接続開始 systemCode=%s timeout=%dms",
                NfcLog.hex(nfcF.getSystemCode()), nfcF.getTimeout()));

        nfcF.connect();
        try {
            try {
                nfcF.setTimeout(TIMEOUT_MS);
            } catch (Exception e) {
                NfcLog.w("card: タイムアウト延長に失敗（既定値のまま続行） " + NfcLog.describe(e));
            }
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
                NfcLog.w("card: 共通領域(0x0003)の Polling で IDm を取得できず、タグIDで代用");
                idm = tag.getId();
            }
            if (idm == null || idm.length != 8) {
                NfcLog.w("card: IDm が得られない（交通系IC 共通領域を持たないカード）");
                return null; // 交通系IC 共通領域を持たないカード
            }
            NfcLog.d("card: IDm=" + NfcLog.hex(idm));

            // 2) 交通系IC 利用履歴を読み出す
            List<TransitLog> history = new ArrayList<>();
            String stopReason = "上限(" + MAX_HISTORY_BLOCKS + "件)まで読んだ";
            boolean interrupted = false;
            for (int block = 0; block < MAX_HISTORY_BLOCKS; block++) {
                byte[] raw;
                try {
                    raw = FelicaProtocol.readBlock(
                            nfcF, idm, FelicaProtocol.SERVICE_CODE_HISTORY, block);
                } catch (Exception e) {
                    stopReason = "ブロック" + block + "で通信エラー " + NfcLog.describe(e);
                    interrupted = true;
                    break; // 送り直しても通信できず打ち切り（カードが離れた等）
                }
                if (raw == null) {
                    stopReason = "ブロック" + block + "はデータなし";
                    break; // これ以上履歴は無い
                }
                TransitLog log = TransitLog.parse(raw);
                if (log == null) {
                    stopReason = "ブロック" + block + "は空レコード";
                    break; // 空レコードに到達
                }
                history.add(log);
            }
            NfcLog.d("card: 履歴 " + history.size() + " 件を取得（終了理由: " + stopReason + "）");

            return new CardData(idm, history, interrupted);
        } finally {
            try {
                nfcF.close();
            } catch (Exception ignored) {
                // クローズ失敗は無視
            }
        }
    }
}
