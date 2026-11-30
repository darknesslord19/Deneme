package com.darknesslord19.internetkilidi;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Alttan açılan, uygulamanın temasındaki pencere. */
final class Sheet {
    final Dialog dialog;
    final LinearLayout body;
    private final Activity activity;
    private final View view;

    Sheet(Activity a, String title, String message) {
        activity = a;
        dialog = new Dialog(a);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        view = a.getLayoutInflater().inflate(R.layout.sheet, null);
        ((TextView) view.findViewById(R.id.sheetTitle)).setText(title);
        if (message != null) {
            TextView m = view.findViewById(R.id.sheetMessage);
            m.setText(message);
            m.setVisibility(View.VISIBLE);
        }
        body = view.findViewById(R.id.sheetBody);
    }

    int dp(int v) { return Math.round(v * activity.getResources().getDisplayMetrics().density); }

    Sheet button(String text, boolean primary, Runnable action) {
        TextView b = new TextView(activity, null, 0, R.style.SheetButton);
        b.setText(text);
        b.setBackgroundResource(primary ? R.drawable.btn_primary : R.drawable.btn_secondary);
        b.setTextColor(activity.getColor(primary ? R.color.bg : R.color.text));
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(v -> {
            dialog.dismiss();
            if (action != null) action.run();
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        p.topMargin = dp(10);
        body.addView(b, p);
        return this;
    }

    /** tall: uygulama listesi gibi uzun içerikler ekranın çoğunu kaplar. */
    Sheet show(boolean tall) {
        View content = view;
        if (!tall) {
            ScrollView scroll = new ScrollView(activity);
            scroll.addView(view);
            content = scroll;
        }
        int height = tall ? (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.82f)
                : ViewGroup.LayoutParams.WRAP_CONTENT;
        dialog.setContentView(content);
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, height);
        w.setGravity(Gravity.BOTTOM);
        dialog.show();
        return this;
    }
}
