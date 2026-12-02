package com.ejukas.despertador;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.Calendar;

/** Tela cheia que aparece quando o alarme toca, com SONECA e PARAR. */
public class AlarmActivity extends Activity {
    private static WeakReference<AlarmActivity> current;

    public static void finishIfOpen() {
        AlarmActivity a = current != null ? current.get() : null;
        if (a != null) a.finish();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        current = new WeakReference<>(this);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        int id = getIntent().getIntExtra(AlarmScheduler.EXTRA_ID, AlarmService.ringingId);
        Alarm a = AlarmStore.get(this, id);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.rgb(160, 20, 20));
        int pad = dp(24);
        root.setPadding(pad, pad, pad, pad);

        Calendar c = Calendar.getInstance();
        TextView time = new TextView(this);
        time.setText(String.format("%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)));
        time.setTextSize(88);
        time.setTypeface(Typeface.DEFAULT_BOLD);
        time.setTextColor(Color.WHITE);
        time.setGravity(Gravity.CENTER);
        root.addView(time);

        TextView label = new TextView(this);
        label.setText(a != null && !a.label.isEmpty() ? a.label : "🚨 ACORDA! 🚨");
        label.setTextSize(26);
        label.setTextColor(Color.WHITE);
        label.setGravity(Gravity.CENTER);
        root.addView(label);

        int snoozeMin = a != null ? a.snoozeMinutes : 5;
        Button snooze = bigButton("SONECA (" + snoozeMin + " min)", Color.rgb(255, 193, 7), Color.BLACK);
        snooze.setOnClickListener(v -> {
            AlarmService.send(this, AlarmService.ACTION_SNOOZE);
            finish();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(110));
        lp.topMargin = dp(48);
        root.addView(snooze, lp);

        Button stop = bigButton("PARAR", Color.WHITE, Color.rgb(160, 20, 20));
        stop.setOnClickListener(v -> {
            AlarmService.send(this, AlarmService.ACTION_DISMISS);
            finish();
        });
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(80));
        lp2.topMargin = dp(20);
        root.addView(stop, lp2);

        setContentView(root);
    }

    private Button bigButton(String text, int bg, int fg) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(24);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackgroundColor(bg);
        b.setTextColor(fg);
        return b;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onBackPressed() {
        // voltar não desliga o alarme: tem que escolher Soneca ou Parar
    }

    @Override
    protected void onDestroy() {
        if (current != null && current.get() == this) current = null;
        super.onDestroy();
    }
}
