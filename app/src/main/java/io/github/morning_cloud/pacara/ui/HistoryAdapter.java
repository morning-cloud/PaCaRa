package io.github.morning_cloud.pacara.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import io.github.morning_cloud.pacara.R;
import io.github.morning_cloud.pacara.nfc.TransactionType;
import io.github.morning_cloud.pacara.nfc.TransitLog;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 利用履歴を一覧表示する RecyclerView アダプタ。
 * 各行: 日付 / 処理・機器種別 / 入出場駅コード / 残高 / 増減額。
 *
 * <p>本バージョンは駅コード→駅名の解決は行わず、駅コードを数値のまま表示する。</p>
 */
public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.VH> {

    private final List<TransitLog> items = new ArrayList<>();

    /** 履歴データを差し替える。index 0 が最新の前提。 */
    public void setItems(List<TransitLog> logs) {
        items.clear();
        if (logs != null) {
            items.addAll(logs);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_history, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        TransitLog log = items.get(position);

        // 日付（無ければ「―」）
        String date = log.dateString();
        h.date.setText(date.isEmpty() ? "―" : date);

        // 種別（処理 ＋ 機器）
        h.type.setText(TransactionType.processName(log.processType)
                + " / " + TransactionType.deviceName(log.deviceType));

        // 入出場駅（鉄道系のみ。駅コードを数値表示）
        String in = log.inStationCode();
        String out = log.outStationCode();
        if (in.isEmpty() && out.isEmpty()) {
            h.station.setVisibility(View.GONE);
        } else {
            h.station.setVisibility(View.VISIBLE);
            h.station.setText(h.itemView.getContext()
                    .getString(R.string.station_code_format, in, out));
        }

        // 残高
        h.balance.setText(formatYen(log.balance));

        // 増減額（1つ前＝より古いレコードとの差）。最古行は空欄。
        if (position + 1 < items.size()) {
            int diff = log.balance - items.get(position + 1).balance;
            if (diff > 0) {
                h.diff.setText("+" + formatYen(diff));
            } else if (diff < 0) {
                h.diff.setText("-" + formatYen(-diff));
            } else {
                h.diff.setText("");
            }
        } else {
            h.diff.setText("");
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private static String formatYen(int yen) {
        return String.format(Locale.JAPAN, "¥%,d", yen);
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView date;
        final TextView type;
        final TextView station;
        final TextView balance;
        final TextView diff;

        VH(@NonNull View v) {
            super(v);
            date = v.findViewById(R.id.textDate);
            type = v.findViewById(R.id.textType);
            station = v.findViewById(R.id.textStation);
            balance = v.findViewById(R.id.textBalance);
            diff = v.findViewById(R.id.textDiff);
        }
    }
}
