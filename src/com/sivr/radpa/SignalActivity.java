package com.sivr.radpa;

import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.sivr.radpa.core.Morse;
import com.sivr.radpa.ui.T;
import com.sivr.radpa.ui.Toggle;
import com.sivr.radpa.ui.Ui;

/** Signalling: torch SOS in Morse, full-screen flashing (white/red, in sync), loud generated whistle (3 blasts). */
public class SignalActivity extends BaseAct {
    private Toggle torchT, whistleT, screenT;
    private FrameLayout flash;
    private volatile boolean torchOn, whistleOn, screenOn;
    private Thread morseThread, whistleThread;
    private String camId;
    private int savedVol = -1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams lp = getWindow().getAttributes(); lp.screenBrightness = 1f; getWindow().setAttributes(lp);
        LinearLayout body = scaffold("علامت‌دهی", "برای دیده یا شنیده شدن توسط امدادگران", 333);
        try {
            CameraManager cm = getSystemService(CameraManager.class);
            for (String id : cm.getCameraIdList()) {
                Boolean f = cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (f != null && f) { camId = id; break; }
            }
        } catch (Exception ignored) {}
        torchT = new Toggle(this, false); whistleT = new Toggle(this, false); screenT = new Toggle(this, false);
        body.addView(row("چراغ‌قوه SOS (مورس ··· ––– ···)", camId == null ? "این گوشی فلاش ندارد" : "علامت جهانی کمک با فلاش پشت گوشی", torchT));
        body.addView(Ui.hair(this));
        body.addView(row("سوت اضطراری", "صدای تیز ~۳ کیلوهرتز، سه بوق پیاپی، با حداکثر بلندی", whistleT));
        body.addView(Ui.hair(this));
        body.addView(row("صفحهٔ چشمک‌زن", "صفحه با الگوی SOS سفید/قرمز چشمک می‌زند؛ برای خروج صفحه را لمس کنید", screenT));
        TextView note = Ui.muted(this, "نکته: سه علامت پیاپی (سوت، نور یا فریاد) در کوهستان یعنی «کمک لازم است». برای صرفه‌جویی باتری، در فاصله‌ها خاموش کنید.");
        note.setPadding(T.dpi(20), T.dpi(16), T.dpi(20), 0);
        body.addView(note);
        torchT.setListener(on -> { if (on && camId == null) { torchT.set(false, false); Ui.toast(this, "فلاش در دسترس نیست"); return; } torchOn = on; ensureMorse(); });
        screenT.setListener(on -> { screenOn = on; showFlash(on); ensureMorse(); });
        whistleT.setListener(on -> { whistleOn = on; if (on) startWhistle(); });
        int mode = getIntent().getIntExtra("mode", -1);
        if (mode == 0 && camId != null) torchT.set(true, true);
        else if (mode == 1) whistleT.set(true, true);
        else if (mode == 2) screenT.set(true, true);
    }
    private View row(String t, String s, Toggle tg) {
        LinearLayout r = Ui.row(this);
        r.setPadding(T.dpi(20), T.dpi(16), T.dpi(20), T.dpi(16));
        LinearLayout c = Ui.col(this);
        c.addView(Ui.text(this, t, T.FS_H2, T.TEXT, T.MED)); c.addView(Ui.muted(this, s));
        r.addView(c, Ui.lpw(1)); r.addView(tg);
        return r;
    }
    private void showFlash(boolean on) {
        FrameLayout root = (FrameLayout) getWindow().getDecorView().findViewById(android.R.id.content);
        if (on && flash == null) {
            flash = new FrameLayout(this);
            flash.setBackgroundColor(0xFF000000);
            TextView t = Ui.text(this, "SOS", 64, 0xFF000000, T.BOLD); t.setGravity(Gravity.CENTER);
            flash.addView(t, new FrameLayout.LayoutParams(-1, -1));
            flash.setOnClickListener(v -> screenT.set(false, true));
            root.addView(flash, new FrameLayout.LayoutParams(-1, -1));
        } else if (!on && flash != null) { root.removeView(flash); flash = null; }
    }
    private void ensureMorse() {
        if (morseThread != null && morseThread.isAlive()) return;
        if (!torchOn && !screenOn) return;
        morseThread = new Thread(() -> {
            long[] seq = Morse.sos(220);
            int k = 0;
            while (torchOn || screenOn) {
                boolean on = k % 2 == 0;
                setTorch(on && torchOn);
                final boolean fon = on;
                runOnUiThread(() -> { if (flash != null) flash.setBackgroundColor(fon ? 0xFFFFFFFF : 0xFFB3141A); });
                try { Thread.sleep(seq[k]); } catch (InterruptedException e) { break; }
                k = (k + 1) % seq.length;
            }
            setTorch(false);
        }, "radpa-morse");
        morseThread.start();
    }
    private void setTorch(boolean on) {
        if (camId == null) return;
        try { getSystemService(CameraManager.class).setTorchMode(camId, on); } catch (Exception ignored) {}
    }
    private void startWhistle() {
        if (whistleThread != null && whistleThread.isAlive()) return;
        AudioManager am = getSystemService(AudioManager.class);
        try { savedVol = am.getStreamVolume(AudioManager.STREAM_ALARM); am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0); } catch (Exception ignored) {}
        whistleThread = new Thread(() -> {
            int sr = 44100;
            int min = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            AudioTrack tr = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(sr).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(Math.max(min, sr / 5 * 2)).setTransferMode(AudioTrack.MODE_STREAM).build();
            tr.play();
            short[] buf = new short[sr / 50]; // 20 ms chunks
            double ph = 0; long t = 0;
            // pattern: 3 × (0.9 s on, 0.35 s off) then 1.8 s silence
            long[] pat = {900, 350, 900, 350, 900, 1800};
            while (whistleOn) {
                for (int p = 0; p < pat.length && whistleOn; p++) {
                    boolean on = p % 2 == 0;
                    int chunks = (int) (pat[p] / 20);
                    for (int c = 0; c < chunks && whistleOn; c++) {
                        for (int i = 0; i < buf.length; i++) {
                            if (on) {
                                double f = 3150 + 120 * Math.sin(2 * Math.PI * 6 * (t / (double) sr)); // slight warble, more audible
                                ph += 2 * Math.PI * f / sr;
                                double env = Math.min(1, Math.min(c * buf.length + i, (chunks - c) * buf.length - i) / 400.0);
                                double v = Math.sin(ph) * 0.85 + 0.15 * Math.sin(2 * ph);
                                buf[i] = (short) (v * env * 32000);
                            } else buf[i] = 0;
                            t++;
                        }
                        tr.write(buf, 0, buf.length);
                    }
                }
            }
            tr.stop(); tr.release();
        }, "radpa-whistle");
        whistleThread.start();
    }
    private void stopAll() {
        torchOn = false; whistleOn = false; screenOn = false;
        setTorch(false);
        if (savedVol >= 0) try { getSystemService(AudioManager.class).setStreamVolume(AudioManager.STREAM_ALARM, savedVol, 0); } catch (Exception ignored) {}
    }
    @Override protected void onDestroy() { stopAll(); super.onDestroy(); }
}
