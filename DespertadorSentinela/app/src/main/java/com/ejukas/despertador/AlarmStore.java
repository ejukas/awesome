package com.ejukas.despertador;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Guarda os alarmes e as preferências no SharedPreferences. */
public class AlarmStore {
    private static final String PREFS = "despertador";

    private static SharedPreferences prefs(Context ctx) {
        // Armazenamento "device protected" para funcionar também logo após o boot
        Context dp = ctx.createDeviceProtectedStorageContext();
        return dp.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static synchronized List<Alarm> load(Context ctx) {
        List<Alarm> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs(ctx).getString("alarms", "[]"));
            for (int i = 0; i < arr.length(); i++) list.add(Alarm.fromJson(arr.getJSONObject(i)));
        } catch (JSONException ignored) {
        }
        Collections.sort(list, (a, b) -> (a.hour * 60 + a.minute) - (b.hour * 60 + b.minute));
        return list;
    }

    public static synchronized void saveAll(Context ctx, List<Alarm> list) {
        JSONArray arr = new JSONArray();
        try {
            for (Alarm a : list) arr.put(a.toJson());
        } catch (JSONException ignored) {
        }
        prefs(ctx).edit().putString("alarms", arr.toString()).apply();
    }

    public static Alarm get(Context ctx, int id) {
        for (Alarm a : load(ctx)) if (a.id == id) return a;
        return null;
    }

    public static synchronized void put(Context ctx, Alarm alarm) {
        List<Alarm> list = load(ctx);
        if (alarm.id == 0) {
            int next = prefs(ctx).getInt("nextId", 1);
            alarm.id = next;
            prefs(ctx).edit().putInt("nextId", next + 1).apply();
        }
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id == alarm.id) {
                list.set(i, alarm);
                replaced = true;
            }
        }
        if (!replaced) list.add(alarm);
        saveAll(ctx, list);
    }

    public static synchronized void delete(Context ctx, int id) {
        List<Alarm> list = load(ctx);
        for (int i = list.size() - 1; i >= 0; i--) if (list.get(i).id == id) list.remove(i);
        saveAll(ctx, list);
    }

    /** URI de um som escolhido pelo usuário, ou null para a sirene embutida. */
    public static String getCustomSound(Context ctx) {
        return prefs(ctx).getString("customSound", null);
    }

    public static void setCustomSound(Context ctx, String uri) {
        prefs(ctx).edit().putString("customSound", uri).apply();
    }

    public static boolean getMaxVolume(Context ctx) {
        return prefs(ctx).getBoolean("maxVolume", true);
    }

    public static void setMaxVolume(Context ctx, boolean v) {
        prefs(ctx).edit().putBoolean("maxVolume", v).apply();
    }
}
