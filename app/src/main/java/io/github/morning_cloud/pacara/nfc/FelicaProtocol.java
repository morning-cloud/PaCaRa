package io.github.morning_cloud.pacara.nfc;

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

    /** Read Without Encryption の応答コード。 */
    private static final int RES_READ_WO_ENCRYPTION = 0x07;
    /** Polling の応答コード。 */
    private static final int RES_POLLING = 0x01;
    /** Read 応答（長さバイト除去後）内の各フィールド位置。 */
    private static final int RES_STATUS1 = 9;
    private static final int RES_STATUS2 = 10;
    private static final int RES_NUM_BLOCKS = 11;
    private static final int RES_BLOCK_DATA = 12;
    /** 1ブロックのバイト数。 */
    private static final int BLOCK_SIZE = 16;

    /** 通信が途切れたとき（かざし位置のズレなど）に同じコマンドを送り直す回数の上限。 */
    public static final int DEFAULT_ATTEMPTS = 3;
    /** 送り直す前に待つ時間（ミリ秒）。 */
    private static final long RETRY_WAIT_MS = 40;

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
        return polling(nfcF, systemCode, DEFAULT_ATTEMPTS);
    }

    /**
     * 試行回数を指定して Polling する。カードが持たないシステムコードには応答が無い
     * （必ずタイムアウトする）ため、存在確認が目的のときは attempts=1 を指定する。
     */
    public static byte[] polling(NfcF nfcF, int systemCode, int attempts) throws Exception {
        // Polling リクエスト本体: [0x00][systemCode(2)][requestCode=0x01][timeSlot=0x0F]
        byte[] request = {
                CMD_POLLING,
                (byte) ((systemCode >> 8) & 0xFF),
                (byte) (systemCode & 0xFF),
                (byte) 0x01, // requestCode: システムコード要求
                (byte) 0x0F  // timeSlot
        };
        byte[] response = transceive(nfcF, request, attempts);
        if (response == null || response.length < 1 || (response[0] & 0xFF) != RES_POLLING) {
            NfcLog.w("polling: 応答コードが想定外 " + NfcLog.hex(response));
            return null;
        }
        return response;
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

        return parseReadResponse(transceive(nfcF, body.toByteArray(), DEFAULT_ATTEMPTS), idm);
    }

    /**
     * Read Without Encryption の応答（先頭の長さバイトを除去済み）から、先頭ブロック16バイトを取り出す。
     *
     * <p>応答レイアウト（長さバイト除去後のオフセット）:</p>
     * <pre>
     *   [0]      responseCode = 0x07
     *   [1..8]   IDm
     *   [9]      statusFlag1（0x00 = 正常）
     *   [10]     statusFlag2
     *   [11]     ブロック数
     *   [12..]   ブロックデータ（16バイト × ブロック数）
     * </pre>
     *
     * <p>位置の取り違えを検出できるよう、固定位置を信じるだけでなく、応答コードと
     * 「要求した IDm がそのまま返ってきているか」を確認してから中身を取り出す。</p>
     *
     * @param idm 要求時に指定した IDm（応答に同じ値が入っているはず）
     * @return 16バイトのブロックデータ。エラー応答・データ無しの場合は null
     */
    static byte[] parseReadResponse(byte[] response, byte[] idm) {
        if (response == null || response.length < RES_STATUS2 + 1) {
            NfcLog.w("read: 応答が短すぎる len=" + (response == null ? -1 : response.length));
            return null;
        }
        if ((response[0] & 0xFF) != RES_READ_WO_ENCRYPTION) {
            NfcLog.w(String.format("read: 応答コードが想定外 res=0x%02X", response[0] & 0xFF));
            return null;
        }
        for (int i = 0; i < 8; i++) {
            if (response[1 + i] != idm[i]) {
                NfcLog.w("read: 応答の IDm が要求と一致しない（別カード、または応答の位置ズレ）");
                return null;
            }
        }
        if ((response[RES_STATUS1] & 0xFF) != 0x00) {
            // エラー、またはこれ以上ブロックが存在しない
            NfcLog.d(String.format("read: カードがエラーを返した status1=0x%02X status2=0x%02X",
                    response[RES_STATUS1] & 0xFF, response[RES_STATUS2] & 0xFF));
            return null;
        }
        int numBlocks = response[RES_NUM_BLOCKS] & 0xFF;
        if (numBlocks < 1) {
            NfcLog.w("read: ブロック数が0");
            return null;
        }
        // 応答の長さは「ヘッダ + 16バイト×ブロック数」と一致するはず
        if (response.length != RES_BLOCK_DATA + BLOCK_SIZE * numBlocks) {
            NfcLog.w("read: 応答長がブロック数と合わない len=" + response.length + " blocks=" + numBlocks);
            return null;
        }
        byte[] block = new byte[BLOCK_SIZE];
        System.arraycopy(response, RES_BLOCK_DATA, block, 0, BLOCK_SIZE);
        return block;
    }

    /**
     * 本体に先頭の長さバイトを付与して送信し、応答から長さバイトを除いて返す。
     * FeliCa のフレームは [length][本体...] で、length は length 自身を含む総バイト数。
     *
     * <p>かざし位置がずれて通信が一瞬途切れても読み切れるよう、応答が無い・応答が
     * 壊れている場合は少し待って同じコマンドを送り直す（最大 attempts 回）。</p>
     */
    private static byte[] transceive(NfcF nfcF, byte[] body, int attempts) throws Exception {
        byte[] frame = new byte[body.length + 1];
        frame[0] = (byte) (frame.length & 0xFF);
        System.arraycopy(body, 0, frame, 1, body.length);
        int command = body[0] & 0xFF;

        Exception lastError = null;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            if (attempt > 1) {
                try {
                    Thread.sleep(RETRY_WAIT_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            long start = System.currentTimeMillis();
            byte[] response;
            try {
                response = nfcF.transceive(frame);
            } catch (Exception e) {
                // 応答なし（タイムアウト）やカードが離れた場合はここに来る
                lastError = e;
                NfcLog.w(String.format("tx cmd=0x%02X len=%d (%d/%d回目) -> 失敗 %dms %s",
                        command, frame.length, attempt, attempts,
                        System.currentTimeMillis() - start, NfcLog.describe(e)));
                continue;
            }
            long elapsed = System.currentTimeMillis() - start;
            // 応答の先頭は長さバイト。実際の長さと食い違う応答は壊れているので送り直す。
            if (response == null || response.length < 2 || (response[0] & 0xFF) != response.length) {
                lastError = new java.io.IOException("応答が空、または長さバイトと実際の長さが不一致");
                NfcLog.w(String.format("tx cmd=0x%02X len=%d (%d/%d回目) -> 応答が不正 %dms data=%s",
                        command, frame.length, attempt, attempts, elapsed, NfcLog.hex(response)));
                continue;
            }
            NfcLog.d(String.format("tx cmd=0x%02X len=%d (%d/%d回目) -> rx len=%d res=0x%02X %dms data=%s",
                    command, frame.length, attempt, attempts, response.length,
                    response[1] & 0xFF, elapsed, NfcLog.hex(response)));
            // 長さバイトを除いた本体を返す。
            byte[] payload = new byte[response.length - 1];
            System.arraycopy(response, 1, payload, 0, payload.length);
            return payload;
        }
        throw lastError != null ? lastError : new java.io.IOException("送信できませんでした");
    }
}
