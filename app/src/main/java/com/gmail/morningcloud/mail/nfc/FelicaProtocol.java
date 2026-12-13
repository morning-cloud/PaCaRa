package com.gmail.morningcloud.mail.nfc;

import android.nfc.tech.NfcF;

import java.io.ByteArrayOutputStream;

/**
 * FeliCa の低レベルコマンドを組み立て・送受信するユーティリティ。
 *
 * <p>公開されている FeliCa 仕様に基づくオリジナル実装。交通系IC（Suica/PASMO/ICOCA 等）は
 * 共通領域のシステムコード {@code 0x0003}、利用履歴サービス {@code 0x090F} を用いる。</p>
 *
 * <ul>
 *   <li>Polling（コマンド 0x00）: システムを選択し IDm/PMm を取得</li>
 *   <li>Read Without Encryption（コマンド 0x06）: 指定サービスのブロックを暗号化なしで読む</li>
 * </ul>
 */
public final class FelicaProtocol {

    /** 交通系IC 共通領域のシステムコード。 */
    public static final int SYSTEM_CODE_COMMON = 0x0003;
    /** 利用履歴サービスコード（読み出し専用）。 */
    public static final int SERVICE_CODE_HISTORY = 0x090F;

    /** コマンドコード。 */
    private static final byte CMD_POLLING = 0x00;
    private static final byte CMD_READ_WO_ENCRYPTION = 0x06;

    private FelicaProtocol() {
    }

    /**
     * Polling を実行して対象システムを選択し、応答（IDm/PMm を含む）を返す。
     *
     * @param nfcF       接続済みの {@link NfcF}
     * @param systemCode 選択するシステムコード（例: {@link #SYSTEM_CODE_COMMON}）
     * @return 応答パケット（先頭の長さバイトを除去済み）。失敗時は null
     */
    public static byte[] polling(NfcF nfcF, int systemCode) throws Exception {
        // Polling リクエスト本体: [0x00][systemCode(2)][requestCode=0x01][timeSlot=0x0F]
        byte[] request = {
                CMD_POLLING,
                (byte) ((systemCode >> 8) & 0xFF),
                (byte) (systemCode & 0xFF),
                (byte) 0x01, // requestCode: システムコード要求
                (byte) 0x0F  // timeSlot
        };
        return transceive(nfcF, request);
    }

    /**
     * Polling 応答から IDm（8バイト）を取り出す。
     * 応答レイアウト: [responseCode=0x01][IDm(8)][PMm(8)] ...
     */
    public static byte[] extractIdm(byte[] pollingResponse) {
        if (pollingResponse == null || pollingResponse.length < 9) {
            return null;
        }
        byte[] idm = new byte[8];
        System.arraycopy(pollingResponse, 1, idm, 0, 8);
        return idm;
    }

    /**
     * Read Without Encryption で、1サービス・指定ブロックを読み出す。
     *
     * @param nfcF        接続済みの {@link NfcF}
     * @param idm         対象カードの IDm（8バイト）
     * @param serviceCode サービスコード（例: {@link #SERVICE_CODE_HISTORY}）
     * @param blockNumber 読み出すブロック番号（0 が最新）
     * @return 16バイトのブロックデータ。読めない（これ以上履歴が無い等）場合は null
     */
    public static byte[] readBlock(NfcF nfcF, byte[] idm, int serviceCode, int blockNumber) throws Exception {
        // リクエスト本体:
        //   [0x06][IDm(8)][サービス数=1][サービスコード(LE,2)][ブロック数=1][ブロックリスト要素(2)]
        //   ブロックリスト要素(2バイト形式): [0x80][ブロック番号]
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(CMD_READ_WO_ENCRYPTION);
        body.write(idm, 0, 8);
        body.write(0x01); // サービス数
        body.write(serviceCode & 0xFF);        // サービスコード下位（リトルエンディアン）
        body.write((serviceCode >> 8) & 0xFF); // サービスコード上位
        body.write(0x01); // ブロック数
        body.write(0x80); // 2バイトブロックリスト要素・アクセスモード0・サービス順序0
        body.write(blockNumber & 0xFF);

        byte[] response = transceive(nfcF, body.toByteArray());
        // 応答レイアウト:
        //   [responseCode=0x07][IDm(8)][statusFlag1][statusFlag2][ブロック数][ブロックデータ(16*n)]
        if (response == null || response.length < 13) {
            return null;
        }
        int statusFlag1 = response[10] & 0xFF; // 0x00 = 正常
        if (statusFlag1 != 0x00) {
            return null; // エラー、またはこれ以上ブロックが存在しない
        }
        int numBlocks = response[12] & 0xFF;
        if (numBlocks < 1 || response.length < 13 + 16) {
            return null;
        }
        byte[] block = new byte[16];
        System.arraycopy(response, 13, block, 0, 16);
        return block;
    }

    /**
     * 本体に先頭の長さバイトを付与して送信し、応答から長さバイトを除いて返す。
     * FeliCa のフレームは [length][本体...] で、length は length 自身を含む総バイト数。
     */
    private static byte[] transceive(NfcF nfcF, byte[] body) throws Exception {
        byte[] frame = new byte[body.length + 1];
        frame[0] = (byte) (frame.length & 0xFF);
        System.arraycopy(body, 0, frame, 1, body.length);

        byte[] response = nfcF.transceive(frame);
        if (response == null || response.length < 1) {
            return null;
        }
        // 応答も先頭が長さバイト。それを除いた本体を返す。
        byte[] payload = new byte[response.length - 1];
        System.arraycopy(response, 1, payload, 0, payload.length);
        return payload;
    }
}
