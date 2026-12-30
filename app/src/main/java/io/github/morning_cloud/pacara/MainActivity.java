package io.github.morning_cloud.pacara;

import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import io.github.morning_cloud.pacara.nfc.CardData;
import io.github.morning_cloud.pacara.nfc.FelicaCard;
import io.github.morning_cloud.pacara.nfc.NfcLog;
import io.github.morning_cloud.pacara.ui.HistoryAdapter;
import io.github.morning_cloud.pacara.ui.SystemBars;

import java.util.Locale;

/**
 * メイン画面。
 *
 * <p>{@link NfcAdapter#enableReaderMode} による前面読み取り方式で、FeliCa（NFC-F）の
 * 交通系ICカードをかざすと残高と利用履歴を表示する。読み取りはバインダースレッドで実行され、
 * 結果の反映のみ UI スレッドで行う。</p>
 */
public class MainActivity extends AppCompatActivity implements NfcAdapter.ReaderCallback {

    private NfcAdapter nfcAdapter;
    private TextView textBalance;
    private TextView textStatus;
    private TextView textIdm;
    private HistoryAdapter historyAdapter;
    /** 直近に表示したカードの読み取り結果。 */
    private CardData lastCard;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        SystemBars.apply(this, findViewById(R.id.root), findViewById(R.id.toolbar));

        textBalance = findViewById(R.id.textBalance);
        textStatus = findViewById(R.id.textStatus);
        textIdm = findViewById(R.id.textIdm);

        RecyclerView recycler = findViewById(R.id.recyclerHistory);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.addItemDecoration(new DividerItemDecoration(this, DividerItemDecoration.VERTICAL));
        historyAdapter = new HistoryAdapter();
        recycler.setAdapter(historyAdapter);

        // ビルド情報（applicationId / バージョン / ビルド日時 / ビルドID）をフッターに表示
        TextView textBuildInfo = findViewById(R.id.textBuildInfo);
        textBuildInfo.setText(getString(
                R.string.build_info_format,
                BuildConfig.APPLICATION_ID,
                BuildConfig.VERSION_NAME,
                BuildConfig.VERSION_CODE,
                BuildConfig.BUILD_TIME,
                BuildConfig.BUILD_ID));

        nfcAdapter = NfcAdapter.getDefaultAdapter(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (nfcAdapter == null) {
            textStatus.setText(R.string.status_no_nfc);
            return;
        }
        if (!nfcAdapter.isEnabled()) {
            textStatus.setText(R.string.status_nfc_disabled);
            return;
        }
        textStatus.setText(R.string.status_ready);
        // FeliCa(NFC-F) のみを対象に、NDEFチェックをスキップして前面読み取りを有効化
        Bundle options = new Bundle();
        nfcAdapter.enableReaderMode(
                this,
                this,
                NfcAdapter.FLAG_READER_NFC_F | NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK,
                options);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (nfcAdapter != null) {
            nfcAdapter.disableReaderMode(this);
        }
    }

    /**
     * カードがかざされたときのコールバック（バインダースレッド上で呼ばれる）。
     */
    @Override
    public void onTagDiscovered(Tag tag) {
        NfcLog.d("tag: 検知 techs=" + java.util.Arrays.toString(tag.getTechList()));
        try {
            CardData card = FelicaCard.read(tag);
            NfcLog.d("tag: 読み取り終了 "
                    + (card == null ? "結果なし" : card.isEmpty() ? "データなし" : "成功"));
            runOnUiThread(() -> showResult(card));
        } catch (Exception e) {
            NfcLog.w("tag: 読み取りで例外", e);
            runOnUiThread(() -> {
                textStatus.setText(R.string.status_read_error);
                Toast.makeText(this, R.string.status_read_error, Toast.LENGTH_SHORT).show();
            });
        }
    }

    /** 読み取り結果を画面に反映する。 */
    private void showResult(CardData card) {
        if (card == null || card.isEmpty()) {
            // 通信が途切れて1件も読めなかった場合は「非対応カード」ではなく、かざし直しを促す
            textStatus.setText(card != null && card.interrupted
                    ? R.string.status_read_interrupted
                    : R.string.status_not_transit);
            return;
        }
        if (card.interrupted && card.isSameStateAs(lastCard) && !lastCard.interrupted) {
            // 途中で途切れたが、前回すべて読めた同じカード（最新の履歴も同じ）。
            // 一部しか無い今回の結果で上書きせず、前回の完全な表示を残す。
            NfcLog.d("tag: 途切れた読み取り。前回の完全な結果を維持");
            return;
        }
        lastCard = card;
        int balance = card.currentBalance();
        textStatus.setText(card.interrupted
                ? getString(R.string.status_read_partial, card.history.size())
                : getString(R.string.status_read_success_type,
                        getString(R.string.card_type_transit)));
        textBalance.setText(balance >= 0
                ? String.format(Locale.JAPAN, "¥%,d", balance)
                : "―");

        textIdm.setText(getString(R.string.idm_format, card.idmHex()));
        textIdm.setVisibility(View.VISIBLE);

        historyAdapter.setItems(card.history);
    }
}
