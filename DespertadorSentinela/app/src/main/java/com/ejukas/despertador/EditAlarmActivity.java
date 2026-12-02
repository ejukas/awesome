package com.ejukas.despertador;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;
import android.widget.ToggleButton;

/** Criar / editar um alarme: hora, dias da semana, nome e soneca. */
public class EditAlarmActivity extends Activity {
    private Alarm alarm;
    private TimePicker picker;
    private final ToggleButton[] dayButtons = new ToggleButton[7];
    private EditText label;
    private NumberPicker snooze;

    static String untilText(long ms) {
        long min = (ms + 59_999) / 60_000;
        long d = min / (60 * 24), h = (min / 60) % 24, m = min % 60;
        StringBuilder sb = new StringBuilder();
        if (d > 0) sb.append(d).append(d == 1 ? " dia " : " dias ");
        if (h > 0) sb.append(h).append(" h ");
        sb.append(m).append(" min");
        return sb.toString();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int id = getIntent().getIntExtra(AlarmScheduler.EXTRA_ID, 0);
        alarm = id != 0 ? AlarmStore.get(this, id) : null;
        boolean isNew = alarm == null;
        if (isNew) alarm = new Alarm();
        setTitle(isNew ? "Novo alarme" : "Editar alarme");

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);
        scroll.addView(root);

        picker = new TimePicker(this);
        picker.setIs24HourView(true);
        picker.setHour(alarm.hour);
        picker.setMinute(alarm.minute);
        root.addView(picker);

        root.addView(header("Dias da semana (nenhum = toca uma vez)"));
        LinearLayout days = new LinearLayout(this);
        for (int i = 0; i < 7; i++) {
            ToggleButton t = new ToggleButton(this);
            t.setTextOn(Alarm.DAY_NAMES[i]);
            t.setTextOff(Alarm.DAY_NAMES[i]);
            t.setChecked(alarm.hasDay(i));
            t.setTextSize(12);
            t.setPadding(0, 0, 0, 0);
            dayButtons[i] = t;
            days.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        root.addView(days);

        LinearLayout quick = new LinearLayout(this);
        quick.addView(quickBtn("Seg–Sex", 0x3E), weight());
        quick.addView(quickBtn("Todos", 0x7F), weight());
        quick.addView(quickBtn("Fim de sem.", 0x41), weight());
        quick.addView(quickBtn("Limpar", 0), weight());
        root.addView(quick);

        root.addView(header("Nome do alarme"));
        label = new EditText(this);
        label.setHint("ex.: Acordar a rua inteira");
        label.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        label.setText(alarm.label);
        root.addView(label);

        root.addView(header("Soneca (minutos)"));
        snooze = new NumberPicker(this);
        snooze.setMinValue(1);
        snooze.setMaxValue(60);
        snooze.setValue(alarm.snoozeMinutes);
        root.addView(snooze);

        Button save = new Button(this);
        save.setText("SALVAR");
        save.setTextSize(18);
        save.setOnClickListener(v -> save());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(16);
        root.addView(save, lp);

        if (!isNew) {
            Button del = new Button(this);
            del.setText("APAGAR ALARME");
            del.setOnClickListener(v -> {
                AlarmScheduler.cancel(this, alarm.id);
                AlarmStore.delete(this, alarm.id);
                finish();
            });
            root.addView(del);
        }

        setContentView(scroll);
    }

    private Button quickBtn(String text, int mask) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setOnClickListener(v -> {
            for (int i = 0; i < 7; i++) dayButtons[i].setChecked((mask & (1 << i)) != 0);
        });
        return b;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
    }

    private TextView header(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setPadding(0, dp(16), 0, dp(4));
        return t;
    }

    private void save() {
        alarm.hour = picker.getHour();
        alarm.minute = picker.getMinute();
        int mask = 0;
        for (int i = 0; i < 7; i++) if (dayButtons[i].isChecked()) mask |= 1 << i;
        alarm.days = mask;
        alarm.label = label.getText().toString().trim();
        alarm.snoozeMinutes = snooze.getValue();
        alarm.enabled = true;
        AlarmStore.put(this, alarm);
        AlarmScheduler.schedule(this, alarm);
        long now = System.currentTimeMillis();
        Toast.makeText(this, "Alarme em " + untilText(alarm.nextTrigger(now) - now),
                Toast.LENGTH_LONG).show();
        finish();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
