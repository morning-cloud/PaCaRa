package io.github.morning_cloud.pacara.ui;

import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * 画面がステータスバー／ナビゲーションバーの下まで広がる表示（Android 15 以降は常時）への対応。
 *
 * <p>何もしないと、画面上部の内容がステータスバーやタイトルバーの下に、下部の内容が
 * ナビゲーションバーの下に隠れる。タイトルバーにはステータスバー分、画面全体には
 * 左右・下のバー分の余白を足して、内容が隠れないようにする。</p>
 */
public final class SystemBars {

    private SystemBars() {
    }

    /**
     * @param activity 対象の画面（toolbar をタイトルバーとして設定する）
     * @param root     画面全体のレイアウト
     * @param toolbar  画面最上部に置いたタイトルバー
     */
    public static void apply(AppCompatActivity activity, View root, Toolbar toolbar) {
        activity.setSupportActionBar(toolbar);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            // タイトルバー: 背景色はステータスバーの下まで伸ばし、文字はその下から始める
            toolbar.setPadding(toolbar.getPaddingLeft(), bars.top,
                    toolbar.getPaddingRight(), toolbar.getPaddingBottom());
            // 画面全体: 左右と下のバーに重ならないようにする
            view.setPadding(bars.left, 0, bars.right, bars.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(root);
    }
}
