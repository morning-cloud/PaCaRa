package com.gmail.morningcloud.mail;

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

import com.gmail.morningcloud.mail.nfc.CardData;
import com.gmail.morningcloud.mail.nfc.FelicaCard;
import com.gmail.morningcloud.mail.ui.HistoryAdapter;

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

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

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
        try {
            CardData card = FelicaCard.read(tag);
            runOnUiThread(() -> showResult(card));
        } catch (Exception e) {
            runOnUiThread(() -> {
                textStatus.setText(R.string.status_read_error);
                Toast.makeText(this, R.string.status_read_error, Toast.LENGTH_SHORT).show();
            });
        }
    }

    /** 読み取り結果を画面に反映する。 */
    private void showResult(CardData card) {
        if (card == null || card.isEmpty()) {
            textStatus.setText(R.string.status_not_transit);
            return;
        }
        int balance = card.currentBalance();
        textStatus.setText(getString(R.string.status_read_success_type,
                getString(R.string.card_type_transit)));
        textBalance.setText(balance >= 0
                ? String.format(Locale.JAPAN, "¥%,d", balance)
                : "―");

        textIdm.setText(getString(R.string.idm_format, card.idmHex()));
        textIdm.setVisibility(View.VISIBLE);

        historyAdapter.setItems(card.history);
    }
}
