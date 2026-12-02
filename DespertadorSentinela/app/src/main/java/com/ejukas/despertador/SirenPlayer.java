package com.ejukas.despertador;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.MediaPlayer;
import android.net.Uri;

/**
 * Toca a sirene de alarme. Por padrão gera, por síntese, uma sirene estilo
 * "sentinela": um uivo (wail) longo subindo e descendo, seguido de um trecho
 * de "yelp" rápido, em onda meio quadrada para ficar bem estridente.
 * Se o usuário escolheu um arquivo de áudio, toca esse arquivo em loop.
 */
public class SirenPlayer {
    private static final int RATE = 44100;
    private static short[] cachedSiren;

    private final Context ctx;
    private AudioTrack track;
    private MediaPlayer media;
    private int savedVolume = -1;

    public SirenPlayer(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    private static AudioAttributes alarmAttrs() {
        return new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
    }

    public synchronized void start(boolean forceMaxVolume) {
        stop();
        AudioManager am = ctx.getSystemService(AudioManager.class);
        if (forceMaxVolume) {
            savedVolume = am.getStreamVolume(AudioManager.STREAM_ALARM);
            try {
                am.setStreamVolume(AudioManager.STREAM_ALARM,
                        am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
            } catch (SecurityException ignored) {
            }
        }

        String custom = AlarmStore.getCustomSound(ctx);
        if (custom != null) {
            try {
                media = new MediaPlayer();
                media.setAudioAttributes(alarmAttrs());
                media.setDataSource(ctx, Uri.parse(custom));
                media.setLooping(true);
                media.prepare();
                media.start();
                return;
            } catch (Exception e) {
                if (media != null) media.release();
                media = null; // cai para a sirene embutida
            }
        }

        short[] pcm = siren();
        track = new AudioTrack.Builder()
                .setAudioAttributes(alarmAttrs())
                .setAudioFormat(new AudioFormat.Builder()
                        .setSampleRate(RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.length * 2)
                .build();
        track.write(pcm, 0, pcm.length);
        track.setLoopPoints(0, pcm.length, -1);
        track.setVolume(1.0f);
        track.play();
    }

    public synchronized void stop() {
        if (track != null) {
            try {
                track.stop();
            } catch (IllegalStateException ignored) {
            }
            track.release();
            track = null;
        }
        if (media != null) {
            try {
                media.stop();
            } catch (IllegalStateException ignored) {
            }
            media.release();
            media = null;
        }
        if (savedVolume >= 0) {
            AudioManager am = ctx.getSystemService(AudioManager.class);
            try {
                am.setStreamVolume(AudioManager.STREAM_ALARM, savedVolume, 0);
            } catch (SecurityException ignored) {
            }
            savedVolume = -1;
        }
    }

    /** Gera ~8 s de sirene: 5 s de uivo + 3 s de yelp. */
    private static synchronized short[] siren() {
        if (cachedSiren != null) return cachedSiren;
        double wailSec = 5.0, yelpSec = 3.0;
        int n = (int) (RATE * (wailSec + yelpSec));
        short[] out = new short[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            double f;
            if (t < wailSec) {
                // sobe e desce: 600 Hz -> 1500 Hz -> 600 Hz a cada 2,5 s
                double p = (t % 2.5) / 2.5;
                f = 600 + 900 * (0.5 - 0.5 * Math.cos(2 * Math.PI * p));
            } else {
                // yelp: varredura rápida 700 -> 1600 Hz a cada 0,22 s
                double p = ((t - wailSec) % 0.22) / 0.22;
                f = 700 + 900 * p;
            }
            phase += 2 * Math.PI * f / RATE;
            if (phase > 2 * Math.PI) phase -= 2 * Math.PI;
            double s = Math.sin(phase);
            double sq = s >= 0 ? 1 : -1;
            double v = 0.55 * s + 0.45 * sq;            // mistura seno + quadrada = estridente
            v += 0.25 * Math.sin(3 * phase);            // harmônico extra
            v = Math.max(-1, Math.min(1, v * 1.1));     // satura um pouco
            // pequeno fade nas pontas para o loop não estalar
            double edge = Math.min(i, n - 1 - i) / (RATE * 0.005);
            if (edge < 1) v *= edge;
            out[i] = (short) (v * 32000);
        }
        cachedSiren = out;
        return out;
    }
}
