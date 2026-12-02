package com.ejukas.despertador;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Calendar;

/** Um alarme configurado pelo usuário. */
public class Alarm {
    public static final String[] DAY_NAMES = {"Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"};

    public int id;
    public int hour = 7;
    public int minute = 0;
    /** Bit 0 = domingo ... bit 6 = sábado. 0 = toca só uma vez. */
    public int days = 0;
    public String label = "";
    public boolean enabled = true;
    public int snoozeMinutes = 5;

    public boolean hasDay(int dayIndex) {
        return (days & (1 << dayIndex)) != 0;
    }

    /** Próximo horário de disparo em millis, a partir de "now". */
    public long nextTrigger(long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        for (int i = 0; i < 8; i++) {
            if (c.getTimeInMillis() > now) {
                int dow = c.get(Calendar.DAY_OF_WEEK) - 1; // 0 = domingo
                if (days == 0 || hasDay(dow)) return c.getTimeInMillis();
            }
            c.add(Calendar.DAY_OF_MONTH, 1);
        }
        return c.getTimeInMillis();
    }

    public String timeText() {
        return String.format("%02d:%02d", hour, minute);
    }

    public String daysText() {
        if (days == 0) return "Uma vez";
        if (days == 0x7F) return "Todos os dias";
        if (days == 0x3E) return "Seg a Sex";
        if (days == 0x41) return "Fim de semana";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if (hasDay(i)) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(DAY_NAMES[i]);
            }
        }
        return sb.toString();
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("hour", hour);
        o.put("minute", minute);
        o.put("days", days);
        o.put("label", label);
        o.put("enabled", enabled);
        o.put("snooze", snoozeMinutes);
        return o;
    }

    public static Alarm fromJson(JSONObject o) {
        Alarm a = new Alarm();
        a.id = o.optInt("id");
        a.hour = o.optInt("hour", 7);
        a.minute = o.optInt("minute", 0);
        a.days = o.optInt("days", 0);
        a.label = o.optString("label", "");
        a.enabled = o.optBoolean("enabled", true);
        a.snoozeMinutes = o.optInt("snooze", 5);
        return a;
    }
}
