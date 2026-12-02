package com.ejukas.despertador;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** Lista de alarmes + configurações do som. */
public class MainActivity extends Activity {
    private static final int REQ_SOUND = 10;

    private LinearLayout list;
    private TextView nextText;
    private TextView soundText;
    private Button testBtn;
    private SirenPlayer testPlayer;
    private boolean testing = false;
    private LinearLayout warnings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        testPlayer = new SirenPlayer(this);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        nextText = new TextView(this);
        nextText.setTextSize(16);
        nextText.setPadding(0, 0, 0, dp(12));
        root.addView(nextText);

        warnings = new LinearLayout(this);
        warnings.setOrientation(LinearLayout.VERTICAL);
        root.addView(warnings);

        Button add = new Button(this);
        add.setText("+  NOVO ALARME");
        add.setTextSize(18);
        add.setOnClickListener(v -> startActivity(new Intent(this, EditAlarmActivity.class)));
        root.addView(add);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, dp(8), 0, dp(16));
        root.addView(list);

        TextView soundTitle = new TextView(this);
        soundTitle.setText("SOM DO ALARME");
        soundTitle.setTypeface(Typeface.DEFAULT_BOLD);
        soundTitle.setPadding(0, dp(8), 0, dp(4));
        root.addView(soundTitle);

        soundText = new TextView(this);
        root.addView(soundText);

        LinearLayout soundRow = new LinearLayout(this);
        Button pick = new Button(this);
        pick.setText("Escolher arquivo");
        pick.setOnClickListener(v -> pickSound());
        Button def = new Button(this);
        def.setText("Sirene padrão");
        def.setOnClickListener(v -> {
            AlarmStore.setCustomSound(this, null);
            refreshSound();
        });
        soundRow.addView(pick, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        soundRow.addView(def, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(soundRow);

        testBtn = new Button(this);
        testBtn.setText("▶ Testar som");
        testBtn.setOnClickListener(v -> toggleTest());
        root.addView(testBtn);

        CheckBox maxVol = new CheckBox(this);
        maxVol.setText("Volume no máximo quando o alarme tocar");
        maxVol.setChecked(AlarmStore.getMaxVolume(this));
        maxVol.setOnCheckedChangeListener((b, c) -> AlarmStore.setMaxVolume(this, c));
        root.addView(maxVol);

        setContentView(scroll);
        setTitle("Despertador Sentinela");

        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshList();
        refreshSound();
        refreshWarnings();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (testing) toggleTest();
    }

    private void refreshList() {
        list.removeAllViews();
        List<Alarm> alarms = AlarmStore.load(this);
        long now = System.currentTimeMillis();
        long next = Long.MAX_VALUE;
        if (alarms.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Nenhum alarme. Toque em \"+ NOVO ALARME\".");
            empty.setPadding(0, dp(16), 0, dp(16));
            list.addView(empty);
        }
        for (Alarm a : alarms) {
            if (a.enabled) next = Math.min(next, a.nextTrigger(now));
            list.addView(row(a));
        }
        if (next == Long.MAX_VALUE) {
            nextText.setText("Nenhum alarme ativo.");
        } else {
            nextText.setText("Próximo alarme em " + EditAlarmActivity.untilText(next - now) + ".");
        }
    }

    private View row(Alarm a) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(10), dp(8), dp(10));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView time = new TextView(this);
        time.setText(a.timeText());
        time.setTextSize(40);
        time.setTextColor(a.enabled ? Color.WHITE : Color.GRAY);
        texts.addView(time);
        TextView info = new TextView(this);
        String s = a.daysText() + "  •  soneca " + a.snoozeMinutes + " min";
        if (!a.label.isEmpty()) s = a.label + "\n" + s;
        info.setText(s);
        texts.addView(info);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        Switch sw = new Switch(this);
        sw.setChecked(a.enabled);
        sw.setOnCheckedChangeListener((b, checked) -> {
            a.enabled = checked;
            AlarmStore.put(this, a);
            AlarmScheduler.schedule(this, a);
            if (checked) {
                Toast.makeText(this, "Alarme em " + EditAlarmActivity.untilText(
                        a.nextTrigger(System.currentTimeMillis()) - System.currentTimeMillis()),
                        Toast.LENGTH_SHORT).show();
            }
            refreshList();
        });
        row.addView(sw);

        row.setOnClickListener(v -> startActivity(new Intent(this, EditAlarmActivity.class)
                .putExtra(AlarmScheduler.EXTRA_ID, a.id)));
        row.setOnLongClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setMessage("Apagar o alarme das " + a.timeText() + "?")
                    .setPositiveButton("Apagar", (d, w) -> {
                        AlarmScheduler.cancel(this, a.id);
                        AlarmStore.delete(this, a.id);
                        refreshList();
                    })
                    .setNegativeButton("Cancelar", null)
                    .show();
            return true;
        });
        return row;
    }

    private void refreshSound() {
        String custom = AlarmStore.getCustomSound(this);
        if (custom == null) {
            soundText.setText("Sirene Sentinela (embutida)");
        } else {
            String name = Uri.parse(custom).getLastPathSegment();
            soundText.setText("Arquivo: " + (name != null ? Uri.decode(name) : custom));
        }
    }

    private void refreshWarnings() {
        warnings.removeAllViews();
        if (Build.VERSION.SDK_INT >= 34) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (!nm.canUseFullScreenIntent()) {
                addWarning("Permita \"notificações em tela cheia\" para o alarme abrir com a tela bloqueada.",
                        new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                Uri.parse("package:" + getPackageName())));
            }
        }
        if (Build.VERSION.SDK_INT >= 31 && Build.VERSION.SDK_INT < 33) {
            AlarmManager am = getSystemService(AlarmManager.class);
            if (!am.canScheduleExactAlarms()) {
                addWarning("Permita \"alarmes e lembretes\" para o despertador tocar na hora certa.",
                        new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:" + getPackageName())));
            }
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (!nm.areNotificationsEnabled()) {
            addWarning("Ative as notificações do app (necessárias para o alarme aparecer).",
                    new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        }
    }

    private void addWarning(String text, Intent fix) {
        Button b = new Button(this);
        b.setText("⚠ " + text);
        b.setAllCaps(false);
        b.setTextColor(Color.rgb(255, 193, 7));
        b.setOnClickListener(v -> {
            try {
                startActivity(fix);
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            }
        });
        warnings.addView(b);
    }

    private void pickSound() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("audio/*");
        startActivityForResult(i, REQ_SOUND);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SOUND && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (SecurityException ignored) {
            }
            AlarmStore.setCustomSound(this, uri.toString());
            refreshSound();
        }
    }

    private void toggleTest() {
        if (testing) {
            testPlayer.stop();
            testBtn.setText("▶ Testar som");
        } else {
            testPlayer.start(false); // no teste usa o volume atual de alarme
            testBtn.setText("■ Parar teste");
        }
        testing = !testing;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
