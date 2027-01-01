package com.neutron.app;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.graphics.Color;
import android.util.Base64;
import android.graphics.RectF;
import android.graphics.PorterDuffXfermode;
import android.graphics.PorterDuff;
import android.graphics.Path;
import android.graphics.BitmapFactory;
import android.graphics.Bitmap;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.AlarmClock;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.speech.tts.TextToSpeech;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import java.util.*;
import java.util.regex.*;
import java.io.*;
import java.net.*;
import java.nio.*;
import org.json.*;
import org.vosk.Model;
import org.vosk.Recognizer;

public class NeutronService extends AccessibilityService {
    private static final String GALAXY =
        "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";
    static NeutronService self;
    private static final String PRIVATE_WORDS =
        ".*\\b(pay|payment|paytm|gpay|phonepe|bank|banking|upi|otp|password|pin|cvv|wallet|photo|photos|gallery|google pay|phone pe|balance|rupees?|rupaye|paise|atm|net ?banking)\\b.*";
    private static final String[] BLOCKED_APPS = {"pay", "paisa", "bank", "upi", "bhim", "wallet",
        "cash", "yono", "sbi", "hdfc", "kotak", "axis", "dreamplug", "photos", "gallery", "phonepe", "mobikwik", "freecharge", "icici",
        "bajaj", "groww", "zerodha", "upstox", "imobile", "pnb", "canara", "idfc", "indusind"};
    // Tap, type and scroll work ONLY inside these apps
    private static final List<String> SAFE_APPS = Arrays.asList("com.whatsapp", "com.whatsapp.w4b",
        "com.instagram.android", "com.facebook.katana", "com.google.android.youtube",
        "com.twitter.android", "org.telegram.messenger", "com.snapchat.android", "com.openai.chatgpt");

    private final Handler h = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private Galaxy logo;
    private View panel;
    private TextToSpeech voice;
    private volatile boolean alive = true, wake = true, tapped, followUp, capturing, finishNow;
    private boolean aiPass;
    private String memo, textTo, textApp, callWords, lastTo;
    private boolean sureChat, shareMode, guessed;
    private volatile boolean asleep, hidden;
    private boolean longPressed;
    private View screenView;
    private TextView history;
    private final List<JSONObject> talk = new ArrayList<>();
    private static final String APPS = "(instagram|insta|facebook|messenger|telegram|snapchat|twitter|linkedin|discord|signal|sharechat|x|whats ?app|what's ?app)";
    private int turn;
    private Runnable pending;
    private int job;

    @Override
    protected void onServiceConnected() {
        self = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        voice = new TextToSpeech(this, x -> { if (x == TextToSpeech.SUCCESS) voice.setLanguage(Locale.US); });
        logo = new Galaxy(this);
        paint(false);
        WindowManager.LayoutParams p = params(230, 230);
        p.gravity = Gravity.TOP | Gravity.START;
        SharedPreferences prefs = getSharedPreferences("n", MODE_PRIVATE);
        p.x = prefs.getInt("x", getResources().getDisplayMetrics().widthPixels - 230);
        p.y = prefs.getInt("y", getResources().getDisplayMetrics().heightPixels / 3);
        Runnable held = () -> {
            longPressed = true;
            wake = !wake;
            say(wake ? "Wake mode on" : "Wake mode off");
        };
        logo.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            int startX, startY;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    downX = e.getRawX(); downY = e.getRawY();
                    startX = p.x; startY = p.y;
                    moved = longPressed = false;
                    h.postDelayed(held, 700);
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                    if (!moved && Math.abs(dx) + Math.abs(dy) < 20) return true;
                    moved = true;
                    h.removeCallbacks(held);
                    p.x = startX + (int) dx;
                    p.y = startY + (int) dy;
                    wm.updateViewLayout(logo, p);
                } else {
                    h.removeCallbacks(held);
                    if (moved) prefs.edit().putInt("x", p.x).putInt("y", p.y).apply();
                    else if (!longPressed && e.getAction() == MotionEvent.ACTION_UP) {
                        voice.stop();
                        if (capturing) finishNow = true;
                        else openScreen();
                    }
                }
                return true;
            }
        });
        wm.addView(logo, p);
        asleep = getSharedPreferences("n", MODE_PRIVATE).getBoolean("sleep", false);
        if (asleep) logo.setVisibility(View.GONE);
        try {
            JSONArray saved = new JSONArray(getSharedPreferences("n", MODE_PRIVATE).getString("talk", "[]"));
            for (int i = 0; i < saved.length(); i++) talk.add(saved.getJSONObject(i));
        } catch (JSONException ignored) {}
        new Thread(this::mic).start();
        Toast.makeText(this, "Neutron v25 ready", Toast.LENGTH_LONG).show();
    }

    private WindowManager.LayoutParams params(int w, int height) {
        return new WindowManager.LayoutParams(w, height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
    }

    private void paint(boolean active) {
        logo.listening = active;
        if (!active) logo.busyUntil = System.currentTimeMillis() + 4000;   // thinking
        logo.invalidate();
    }

    // Real galaxy image, spun in 3D, with stars and lightning while working
    private class Galaxy extends View {
        boolean listening;
        long busyUntil;
        private float size = 0.6f, spin;
        private int frame;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Random dice = new Random();
        private final Bitmap disc;

        Galaxy(Context c) {
            super(c);
            byte[] raw = Base64.decode(GALAXY, Base64.DEFAULT);
            disc = BitmapFactory.decodeByteArray(raw, 0, raw.length).copy(Bitmap.Config.ARGB_8888, true);
            disc.setHasAlpha(true);
            Paint fade = new Paint();   // soft round edge
            fade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            fade.setShader(new RadialGradient(160, 160, 160, new int[]{0xFF000000, 0xF0000000, 0x00000000},
                new float[]{0f, 0.68f, 1f}, Shader.TileMode.CLAMP));
            new Canvas(disc).drawRect(0, 0, 320, 320, fade);
        }

        @Override
        protected void onDraw(Canvas cv) {
            boolean big = capturing || (voice != null && voice.isSpeaking()) || System.currentTimeMillis() < busyUntil;
            size += ((big ? 1f : 0.6f) - size) * 0.12f;
            spin += big ? 2.2f : 0.5f;
            frame++;
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = getWidth() / 2f * size;
            cv.save();
            cv.translate(cx, cy);
            cv.rotate(-12);
            cv.scale(1f, 0.82f);      // tilt
            cv.rotate(spin);
            cv.drawBitmap(disc, null, new RectF(-r, -r, r, r), p);
            cv.restore();
            glow(cv, cx, cy, r * (0.3f + 0.04f * (float) Math.sin(frame / 6f)), 0xEEFFF1CC);
            for (int i = 0; i < 9; i++) {   // twinkling stars
                double an = i * 2.4 + spin / 90f;
                float d = r * (0.35f + (i * 7 % 10) / 16f);
                float tw = (float) Math.abs(Math.sin(frame / 8f + i));
                glow(cv, cx + (float) Math.cos(an) * d, cy + (float) Math.sin(an) * d * 0.82f, 2f + 5f * tw * size, 0xFFFFFFFF);
            }
            if (big) {
                dice.setSeed(frame / 4);
                ;
            }
            postInvalidateDelayed(big ? 16 : 40);
        }

        private void glow(Canvas cv, float x, float y, float radius, int color) {
            p.setShader(new RadialGradient(x, y, Math.max(1f, radius), color, color & 0x00FFFFFF, Shader.TileMode.CLAMP));
            cv.drawCircle(x, y, Math.max(1f, radius), p);
            p.setShader(null);
        }

        private void bolt(Canvas cv, float cx, float cy, float r, float angle) {
            Path path = new Path();
            path.moveTo(cx, cy);
            for (int i = 1; i <= 7; i++) {
                float d = r * i / 7f, a = angle + (dice.nextFloat() - 0.5f) * 0.55f;
                path.lineTo(cx + (float) Math.cos(a) * d, cy + (float) Math.sin(a) * d);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(7f);
            p.setColor(0x553DA9FF);
            cv.drawPath(path, p);
            p.setStrokeWidth(2f);
            p.setColor(0xFFE8F6FF);
            cv.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
        }
    }

    private boolean unlocked() {
        return getSystemService(PowerManager.class).isInteractive()
            && !getSystemService(KeyguardManager.class).isKeyguardLocked();
    }

    // ---------- Offline wake word: no beeps, nothing leaves the phone until "Neutron" ----------
    private void mic() {
        AudioRecord rec = null;
        try {
            File dir = new File(getFilesDir(), "model");
            if (!new File(dir, ".ok").exists()) {
                copy("model", dir);
                new File(dir, ".ok").createNewFile();
            }
            Model model = new Model(dir.getPath());
            Recognizer spot = new Recognizer(model, 16000f, "[\"wake up neutron\", \"neutron\", \"wake up\", \"wake\", \"up\", \"[unk]\"]");
            spot.setWords(true);
            short[] b = new short[1600];
            ArrayDeque<short[]> recent = new ArrayDeque<>();
            ByteArrayOutputStream clip = null;
            boolean spoke = false, forced = false;
            int quiet = 0, len = 0;
            double floor = 300;
            while (alive) {
                if (hidden || !unlocked() || !(wake || tapped || followUp || asleep)
                        || checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    if (rec != null) { rec.release(); rec = null; }
                    clip = null;
                    capturing = false;
                    Thread.sleep(300);
                    continue;
                }
                if (rec == null) {
                    rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, 64000);
                    if (rec.getState() != AudioRecord.STATE_INITIALIZED) {   // mic busy: try again shortly
                        rec.release();
                        rec = null;
                        Thread.sleep(1000);
                        continue;
                    }
                    rec.startRecording();
                }
                int n = rec.read(b, 0, b.length);
                if (n <= 0) { rec.release(); rec = null; Thread.sleep(300); continue; }
                if (voice.isSpeaking()) { capturing = false; recent.clear(); clip = null; continue; }
                short[] chunk = Arrays.copyOf(b, n);
                double sum = 0;
                for (short v : chunk) sum += (double) v * v;
                double rms = Math.sqrt(sum / n);
                if (clip == null) {
                    recent.add(chunk);
                    if (recent.size() > 20) recent.poll();
                    forced = !asleep && (tapped || followUp);
                    boolean hit = forced;
                    if (!hit) {
                        boolean ended = spot.acceptWaveForm(chunk, n);
                        if (asleep) hit = ended && wakeLine(spot.getResult());
                        else hit = (ended ? spot.getResult() : spot.getPartialResult()).contains("neutron");
                        if (hit && asleep) {
                            spot.reset();
                            recent.clear();
                            h.post(() -> setAsleep(false));
                            continue;
                        }
                    }
                    if (!hit) { floor = floor * 0.95 + rms * 0.05; continue; }
                    clip = new ByteArrayOutputStream();
                    if (!forced) for (short[] old : recent) add(clip, old);
                    tapped = followUp = spoke = false;
                    quiet = len = 0;
                    spot.reset();
                    capturing = true;
                    finishNow = false;
                    h.post(() -> paint(true));
                    continue;
                }
                add(clip, chunk);
                len++;
                if (rms > floor * 1.6 + 180) { quiet = 0; spoke = true; } else quiet++;
                if (finishNow || (spoke && quiet >= (len < 30 ? 8 : 18)) || (!spoke && len >= 40) || len >= 300) {
                    if (spoke || !forced) send(clip.toByteArray(), forced);
                    capturing = false;
                    clip = null;
                    recent.clear();
                    h.post(() -> paint(false));
                }
            }
        } catch (Exception e) {
            h.post(() -> say("Sorry sir, the microphone engine stopped."));
        } finally {
            if (rec != null) rec.release();
        }
    }

    private static boolean wakeLine(String json) {
        try {
            JSONObject o = new JSONObject(json);
            if (!o.optString("text").replace("[unk]", "").trim().equals("wake up neutron")) return false;
            JSONArray words = o.getJSONArray("result");
            for (int i = 0; i < words.length(); i++) {
                JSONObject w = words.getJSONObject(i);
                if (!w.getString("word").equals("[unk]") && w.getDouble("conf") < 0.85) return false;
            }
            return true;
        } catch (JSONException e) {
            return false;
        }
    }

    private static void add(ByteArrayOutputStream out, short[] chunk) {
        for (short v : chunk) { out.write(v & 255); out.write((v >> 8) & 255); }
    }

    private void copy(String from, File to) throws IOException {
        String[] kids = getAssets().list(from);
        if (kids.length > 0) {
            to.mkdirs();
            for (String k : kids) copy(from + "/" + k, new File(to, k));
            return;
        }
        try (InputStream in = getAssets().open(from); OutputStream out = new FileOutputStream(to)) {
            byte[] buf = new byte[65536];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
        }
    }

    // ---------- Groq: speech to text, and understanding ----------
    private String post(String path, String type, byte[] body) throws Exception {
        String key = getSharedPreferences("n", MODE_PRIVATE).getString("key", "");
        HttpURLConnection c = (HttpURLConnection) new URL("https://api.groq.com/openai/v1/" + path).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(15000);
        c.setDoOutput(true);
        c.setRequestProperty("Authorization", "Bearer " + key);
        c.setRequestProperty("Content-Type", type);
        try (OutputStream o = c.getOutputStream()) { o.write(body); }
        if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
        try (InputStream in = c.getInputStream(); Scanner sc = new Scanner(in, "UTF-8")) {
            return sc.useDelimiter("\\A").next();
        }
    }

    private void send(byte[] pcm, boolean forced) {
        new Thread(() -> {
            try {
                ByteBuffer w = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
                w.put("RIFF".getBytes()).putInt(36 + pcm.length).put("WAVEfmt ".getBytes()).putInt(16)
                    .putShort((short) 1).putShort((short) 1).putInt(16000).putInt(32000)
                    .putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(pcm.length);
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                o.write(("--x\r\nContent-Disposition: form-data; name=\"model\"\r\n\r\nwhisper-large-v3\r\n"
                    + "--x\r\nContent-Disposition: form-data; name=\"prompt\"\r\n\r\nHinglish and Indian English. WhatsApp, Instagram, YouTube, ChatGPT, Gemini.\r\n"
                    + "--x\r\nContent-Disposition: form-data; name=\"language\"\r\n\r\nen\r\n"
                    + "--x\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.wav\"\r\n\r\n").getBytes());
                o.write(w.array());
                o.write(pcm);
                o.write("\r\n--x--\r\n".getBytes());
                String text = new JSONObject(post("audio/transcriptions",
                    "multipart/form-data; boundary=x", o.toByteArray())).getString("text");
                h.post(() -> {
                    Toast.makeText(this, "Heard: " + text, Toast.LENGTH_LONG).show();
                    run(forced ? "neutron " + text : text);
                });
            } catch (Exception e) {
                h.post(() -> sorry("I cannot reach the server. Check the internet and API key."));
            }
        }).start();
    }

    private void understand(String command) {
        int my = turn;
        String before = memo;
        memo = null;
        List<JSONObject> past = context(command);
        new Thread(() -> {
            try {
                String rules = "You are Neutron, a phone assistant. The user speaks English or Hinglish and speech-to-text may contain mistakes. Work out what the user really means, however it is worded, and correct mistakes in command words and app names. "
                    + "Copy the message text and the person's name as the user said them; never translate them. "
                    + "Any wording that asks to contact someone is a send or call line. 'youtube search QUERY' searches YouTube. "
                    + ""
                    + "To act, reply with up to 3 lines, each exactly one of: open APP | call NAME | call NAME and say MESSAGE | send MESSAGE to NAME | ask ai QUESTION | "
                    + "search QUERY | torch on | torch off | volume up | volume down | go back | go home | scroll up | scroll down | "
                    + "tap LABEL | type TEXT | set alarm for H:MM am. 'text', 'message' or 'whatsapp' someone means send. If the user names instagram, facebook, telegram, snapchat or twitter, add ' on APPNAME' after NAME. "
                    + "Write names in English letters. Put a send or call line last. Never do payments or banking. "
                    + "If a detail such as the message text is missing, or the user is just asking or chatting, reply with one line: "
                    + "the word say, a colon, and then your real answer in English. In a normal conversation or question, answer naturally "
                    + "in up to 4 sentences, using the earlier messages. Examples: 'how are you' = say: I am doing great, sir. How are you? "
                    + "'naman ko bolo main aa raha hoon' = send main aa raha hoon to naman. "
                    + "'mummy ko phone lagao' = call mummy. 'light jala do' = torch on. "
                    + "'awaaz badhao' = volume up. 'subah 7 baje utha dena' = set alarm for 7:00 am. "
                    + "'gaane sunao' = open youtube. 'piche jao' = go back. 'chatgpt se recipe pucho' = ask ai recipe. 'biryani ki recipe dhundo' = search biryani recipe. Contact names can be ordinary words such as Will, May or Joy. If it is song lyrics or film dialogue, reply: ignore. Be warm and friendly; in conversation, give a short sincere compliment when it fits.";
                JSONArray msgs = new JSONArray().put(new JSONObject().put("role", "system").put("content", rules));
                for (JSONObject old : past) msgs.put(old);
                if (before != null) msgs.put(new JSONObject().put("role", "user").put("content", before));
                msgs.put(new JSONObject().put("role", "user").put("content", command));
                JSONObject q = new JSONObject().put("model", "openai/gpt-oss-120b").put("reasoning_effort", "medium")
                    .put("messages", msgs);
                String a = new JSONObject(post("chat/completions", "application/json", q.toString().getBytes("UTF-8")))
                    .getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim();
                h.post(() -> {
                    if (my != turn) return;
                    if (a.equalsIgnoreCase("ignore")) return;
                    try {
                        talk.add(new JSONObject().put("role", "user").put("content", command));
                        talk.add(new JSONObject().put("role", "assistant").put("content", a));
                        while (talk.size() > 200) talk.remove(0);
                        getSharedPreferences("n", MODE_PRIVATE).edit().putString("talk", new JSONArray(talk).toString()).apply();
                    } catch (JSONException ignored) {}
                    boolean isSay = a.toLowerCase(Locale.ROOT).startsWith("say:");
                    if (isSay || !a.toLowerCase(Locale.ROOT).matches("(?s)(open|call|video call|send|ask|search|youtube|torch|volume|go|scroll|tap|type|set)\\b.*")) {
                        String reply = isSay ? a.substring(4).trim() : a;
                        if (reply.endsWith("?")) {
                            memo = command + " (you asked: " + reply + ")";
                        }
                        say(reply);
                        return;
                    }
                    String[] steps = a.split("\\n+");
                    for (int i = 0; i < Math.min(steps.length, 3); i++) {
                        String step = steps[i];
                        h.postDelayed(() -> {
                            if (my != turn) return;
                            aiPass = true;
                            run("neutron " + step);
                            aiPass = false;
                        }, i * 1800L);
                    }
                });
            } catch (Exception e) {
                String why = String.valueOf(e.getMessage()).contains("429")
                    ? "AI limit over, using phone rules" : "AI not reachable, using phone rules";
                h.post(() -> {
                    if (my != turn) return;
                    Toast.makeText(this, why, Toast.LENGTH_LONG).show();
                    aiPass = true;
                    run("neutron " + command);
                    aiPass = false;
                });
            }
        }).start();
    }

    private AccessibilityNodeInfo window() {
        return asleep || hidden ? null : getRootInActiveWindow();
    }

    private void remember(String line) {
        if (hidden || line.toLowerCase(Locale.ROOT).matches(PRIVATE_WORDS)) return;
        SharedPreferences prefs = getSharedPreferences("n", MODE_PRIVATE);
        String log = prefs.getString("log", "") + line + "\n\n";
        if (log.length() > 60000) log = log.substring(log.length() - 60000);
        prefs.edit().putString("log", log).apply();
        if (history != null) history.setText(log);
    }

    private void openScreen() {
        if (screenView != null) { closeScreen(); return; }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(32, 32, 32, 32);
        box.setBackgroundColor(0xF5101022);
        history = new TextView(this);
        history.setTextColor(Color.WHITE);
        history.setTextSize(16);
        history.setText(getSharedPreferences("n", MODE_PRIVATE).getString("log", ""));
        ScrollView scroller = new ScrollView(this);
        scroller.addView(history);
        box.addView(scroller, new LinearLayout.LayoutParams(-1, 0, 1f));
        EditText input = new EditText(this);
        input.setHint("Type to Neutron");
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(0xFF9999BB);
        box.addView(input);
        LinearLayout row = new LinearLayout(this);
        String[] names = {"Send", "Speak", "Clear", "Close"};
        for (String name : names) {
            Button button = new Button(this);
            button.setText(name);
            button.setOnClickListener(v -> {
                if (name.equals("Send")) {
                    String typed = input.getText().toString().trim();
                    input.setText("");
                    if (!typed.isEmpty()) run("neutron " + typed);
                } else if (name.equals("Speak")) { closeScreen(); tapped = true; }
                else if (name.equals("Clear")) {
                    getSharedPreferences("n", MODE_PRIVATE).edit().remove("log").remove("actions").remove("talk").apply();
                    talk.clear();
                    history.setText("");
                } else closeScreen();
            });
            row.addView(button, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        box.addView(row);
        WindowManager.LayoutParams w = new WindowManager.LayoutParams(-1,
            getResources().getDisplayMetrics().heightPixels * 6 / 10,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, 0, PixelFormat.TRANSLUCENT);
        w.gravity = Gravity.TOP;
        wm.addView(box, w);
        screenView = box;
        scroller.post(() -> scroller.fullScroll(View.FOCUS_DOWN));
    }

    private void closeScreen() {
        if (screenView != null) wm.removeView(screenView);
        screenView = null;
        history = null;
    }

    private void showLogo() {
        if (asleep || hidden) closeScreen();
        // logo follows sleep and privacy state
        logo.setVisibility(asleep || hidden ? View.GONE : View.VISIBLE);
    }

    private void setAsleep(boolean sleep) {
        asleep = sleep;
        getSharedPreferences("n", MODE_PRIVATE).edit().putBoolean("sleep", sleep).apply();
        job++;
        turn++;
        memo = null;
        textTo = null;
        closePanel();
        showLogo();
        say(sleep ? "Going to sleep, sir" : "I am awake, sir");
    }

    void say(String s) {
        remember("Neutron: " + s);
        logo.busyUntil = System.currentTimeMillis() + 1500;
        logo.invalidate();
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
        voice.speak(s, TextToSpeech.QUEUE_FLUSH, null, "n");
    }

    private void sorry(String why) { say("Sorry sir, " + why); }

    // ---------- Command engine ----------
    void run(String raw) {
        if (hidden || !unlocked()) return;
        Matcher u = match(".*neutron.*remember (\\S+(?: \\S+)?) (instagram|telegram) (?:username )?(?:is|means) @?([a-z0-9._]+?)\\.?",
            raw.toLowerCase(Locale.ROOT).trim());
        if (u != null) {
            getSharedPreferences("n", MODE_PRIVATE).edit().putString(u.group(2) + "_" + u.group(1), u.group(3)).apply();
            say("I will remember that username, sir");
            return;
        }
        String t = raw.toLowerCase(Locale.ROOT).replaceAll("new ?tron|nutron|neuron", "neutron")
            .replaceAll("[,.!?]", " ").replaceAll("\\s+", " ").trim();
        if (!t.matches(".*\\bneutron\\b.*")) return;
        String c = t.replaceFirst("^((wake up|hello|hey|ok|okay|please|neutron|jaago|jago|utho)( |$))+", "")
            .replaceAll("\\bneutron\\b", "").replaceAll("( please)+$", "").replaceAll("\\s+", " ").trim();
        if (textTo != null && !aiPass) {
            String who = textTo, body = t.replaceFirst("^neutron ", "");
            textTo = null;
            if (!c.equals("stop") && !c.equals("cancel")) {
                if (body.matches(PRIVATE_WORDS)) sorry("I cannot send private data.");
                else { turn++; job++; deliver(textApp, who, body); }
                return;
            }
        }
        if (asleep) {
            if (t.matches(".*\\bwake ?up neutron\\b.*")) setAsleep(false);
            return;
        }
        if (c.matches("(now )?(go to sleep|so ?jao|sleep)( now)?")) { setAsleep(true); return; }
        if (!aiPass) {
            turn++;
            if (memo != null && !c.equals("stop") && !c.equals("cancel")) {
                understand(t.replaceFirst("^neutron ", ""));
                return;
            }
        }
        if (!aiPass && !c.isEmpty()) remember("You: " + c);
        if (c.isEmpty()) { say("Yes sir"); return; }
        if (pending != null && c.equals("yes")) { Runnable y = pending; closePanel(); y.run(); return; }
        if (c.equals("no")) { closePanel(); return; }
        if (c.equals("stop") || c.equals("cancel")) { memo = null; textTo = null; voice.stop(); job++; closePanel(); say("Stopped, sir"); return; }
        if (c.matches(PRIVATE_WORDS)) { sorry("I cannot touch payments or private data."); return; }
        job++;
        closePanel();
        callWords = null;
        c = local(c).replaceFirst("^(chat ?gpt|gemini|claude) se (.+) (?:pucho|poocho|puchho)$", "$2 $1 se pucho");
        Matcher m;
        if ((m = match("(?:attend|answer|pick up|receive)(?: the| my| this)? call(?: and (?:say|tell them) (.+))?", c)) != null
                || (m = match("call (?:uthao|utha lo|uthalo)(?: aur (?:bolo|kaho)(?: ki)? (.+))?", c)) != null) {
            answerCall(m.group(1));
            return;
        }
        if (c.matches("(reject|cut|end|decline)( the| my| this)? call|call (kaato|kaat do|kat do|cut karo)")) { endCall(); return; }
        if (c.matches("(what are )?my habits|what do i (usually|mostly) do")) { habits(); return; }
        if (c.equals("forget my habits")) {
            getSharedPreferences("habits", MODE_PRIVATE).edit().clear().apply();
            say("Your habits are cleared, sir");
            return;
        }
        if (c.equals("forget everything")) {
            getSharedPreferences("n", MODE_PRIVATE).edit().remove("log").remove("actions").remove("talk").apply();
            getSharedPreferences("habits", MODE_PRIVATE).edit().clear().apply();
            talk.clear();
            say("I have cleared my memory, sir");
            return;
        }
        if (!c.matches("(open|call|send|text|message|video|search) .*") && c.matches("(did (you|i)|have you|what (did|have) (you|i)|kya (tumne|maine|usko)|tumne) .*|.* (kar diya kya|kiya kya|ho gaya kya|bhej diya kya)")) {
            recall(c);
            return;
        }
        String ai = "(chat ?gpt|gpt|gemini|claude|perplexity|deepseek|ai)";
        if ((m = match("(?:ask|text|message|tell) " + ai + " (?:that )?(.+)", c)) != null
                || (m = match(ai + " (?:se|ko) (?:pucho|poocho|puchho|bolo|likho|message karo|text karo|bhejo) (?:ki )?(.+)", c)) != null) {
            askAi(m.group(1), m.group(2));
            return;
        }
        if ((m = match("(?:send |text |message )(.+) to " + ai, c)) != null
                || (m = match("(.+) " + ai + " ko (?:bhejo|bhej do|likho)", c)) != null
                || (m = match("(.+) " + ai + " se (?:pucho|poocho|puchho)", c)) != null) {
            askAi(m.group(2), m.group(1));
            return;
        }
        if ((m = match("youtube search (.+)", c)) != null) {
            go(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(m.group(1)))));
            return;
        }
        if ((m = match("remember (?:that )?(.+?) (?:means|is) (.+)", c)) != null) {
            getSharedPreferences("n", MODE_PRIVATE).edit().putString("alias_" + m.group(1), m.group(2)).apply();
            say("I will remember that " + m.group(1) + " means " + m.group(2) + ", sir");
            return;
        }
        // "open APP and message NAME ..." is one command, not an app name
        String send = "(?:send (?:a )?(?:message|msg|text) to|send (?:a )?(?:message|msg|text)|message|text|msg)(?: to)?";
        String first = "(?:open )?" + APPS + "(?: (?:kholo|khol ke|open karke))? (?:and |aur |then )?";
        if ((m = match(first + send + " (.{1,40}?) (?:and say|and tell (?:him|her|them)|saying|that|aur bolo|aur kaho) (.+)", c)) != null
                || (m = match(first + send + " (\\S+) (.+)", c)) != null) {
            deliver(m.group(1), m.group(2), m.group(3));
            return;
        }
        if ((m = match(first + "call (?:to )?(.+)", c)) != null) {
            if (m.group(1).startsWith("what")) whatsappCall(m.group(2), false);
            else social(m.group(1), m.group(2), null);
            return;
        }
        if (!aiPass && c.matches("(open .+|.+ kholo) (and|then|aur) .+")) { understand(c); return; }
        if (!aiPass && !c.matches("open \\S+|call \\S+|torch (on|off)|volume (up|down)|go (back|home)|scroll (up|down)|lock phone")) {
            understand(c);
            return;
        }
        // "in my instagram" = "in instagram"
        c = c.replaceAll("\\b(in|on|via|from) (?:my|the) (?=" + APPS + ")", "$1 ");
        String[] msg = parseMessage(c);
        if (msg != null) {
            if (msg[2] != null) deliver(msg[0], msg[1], msg[2]);
            else {
                textTo = msg[1];
                textApp = msg[0];
                say("What should I send to " + msg[1] + ", sir?");
            }
            return;
        }
        String verbs = "(?:send (?:a )?(?:message|msg|text) to|text(?: to)?|message(?: to)?|msg(?: to)?|whatsapp to)";
        String who = null, app = null, body = null;
        if ((m = match(verbs + " (.{1,40}?) (?:in|on|via) " + APPS + "(?: (?:saying|that|and say|and tell (?:him|her|them)|aur bolo|aur kaho))?(?: (.+))?", c)) != null) {
            who = m.group(1); app = m.group(2); body = m.group(3);
        } else if ((m = match(verbs + " (.{1,40}?) (?:and say|and tell (?:him|her|them)|saying|aur bolo|aur kaho)(?: that| ki)? (.+)", c)) != null) {
            who = m.group(1); body = m.group(2);
        } else if ((m = match(verbs + " (\\S+)(?: (?:saying|that|and say|and tell (?:him|her|them)|aur bolo|aur kaho))?(?: (.+))?", c)) != null
                || (m = match("(\\S+) ko (?:message|msg|text) (?:karo|bhejo|bhej do|kar do)(?: (.+))?", c)) != null) {
            who = m.group(1); body = m.group(2);
        }
        if (who != null) {
            if (body != null) deliver(app, who, body);
            else {
                textTo = who;
                textApp = app;
                say("What should I send to " + who + ", sir?");
            }
            return;
        }
        if ((m = match("send (.+) to (.{1,40}?) (?:in|on|via) " + APPS, c)) != null) { deliver(m.group(3), m.group(2), m.group(1)); return; }
        if ((m = match("call (?:to )?(.+?)(?: (?:in|on|via) " + APPS + ")? (?:and say|and tell (?:him|her|them)|saying|aur bolo|aur kaho)(?: that| ki)? (.+)", c)) != null
                || (m = match("(.+?) ko (?:()call|()phone) (?:karo|lagao|kar do) aur (?:bolo|kaho)(?: ki)? (.+)", c)) != null) {
            boolean hindi = m.groupCount() == 4;
            callWords = m.group(hindi ? 4 : 3);
            if (!hindi && m.group(2) != null && m.group(2).startsWith("what")) whatsappCall(m.group(1), false);
            else call(m.group(1));
            return;
        }
        if ((m = match("(video )?call (?:to )?(.+?)(?: (?:in|on|via) " + APPS + ")?", c)) != null) {
            String target = m.group(3);
            if (target == null && m.group(1) == null) call(m.group(2));
            else if (target == null || target.startsWith("what")) whatsappCall(m.group(2), m.group(1) != null);
            else social(target, m.group(2), null);
            return;
        }
        if ((m = match("(?:open (?!notification|recent|my notification)(.+)|(.+) (?:kholo|khol do|chalu karo|chalao))", c)) != null) open(m.group(1) != null ? m.group(1) : m.group(2));
        else if ((m = match("send (.+) to (.+)", c)) != null) message(m.group(2), m.group(1));
        else if (aiPass && (m = match("message (.+?) (?:saying|that) (.+)", c)) != null) message(m.group(1), m.group(2));
        else if ((m = match("search (?:for )?(.+)", c)) != null)
            go(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(m.group(1)))));
        else if ((m = match("set (?:an )?alarm (?:for |at )?(\\d{1,2})[: ]?(\\d{2})? ?(a ?m|p ?m)?", c)) != null) alarm(m);
        else if ((m = match("(?:torch|flashlight) (on|off)", c)) != null) torch(m.group(1).equals("on"));
        else if (c.equals("volume up") || c.equals("volume down"))
            getSystemService(AudioManager.class).adjustStreamVolume(AudioManager.STREAM_MUSIC,
                c.endsWith("up") ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI);
        else if (c.equals("go back")) performGlobalAction(GLOBAL_ACTION_BACK);
        else if (c.equals("go home")) performGlobalAction(GLOBAL_ACTION_HOME);
        else if (c.matches("(open |show )?(my )?notifications?")) performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS);
        else if (c.matches("(open |show )?recent( apps)?")) performGlobalAction(GLOBAL_ACTION_RECENTS);
        else if (c.equals("lock phone")) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
        else if (c.matches("(what is |what's |tell me )?(the )?time|what time is it")) say("It is " + android.text.format.DateFormat.getTimeFormat(this).format(new Date()) + ", sir");
        else if (c.matches("(what is |check |tell me )?(the |my )?battery( level)?"))
            say("Battery is " + getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + " percent, sir");
        else if ((m = match("(?:tap|click) (?:on )?(.+)", c)) != null) tap(m.group(1));
        else if ((m = match("type (.+)", c)) != null) type(m.group(1));
        else if (c.equals("scroll down") || c.equals("scroll up")) scroll(c.endsWith("down"));
        else if (!aiPass) understand(c);
        else sorry("I did not understand " + c);
    }

    private static Matcher match(String regex, String s) {
        Matcher m = Pattern.compile(regex).matcher(s);
        return m.matches() ? m : null;
    }

    private boolean go(Intent i) {
        closeScreen();
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; }
        catch (Exception e) { sorry("I cannot do that."); return false; }
    }

    private static boolean blockedApp(String s) {
        for (String w : BLOCKED_APPS) if (s.contains(w)) return true;
        return false;
    }

    private void open(String name) {
        String want = name.replaceFirst("^the ", "").replaceAll("[\\s'-]", "");
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        String label = null, pkg = null;
        for (ResolveInfo a : pm.queryIntentActivities(q, 0)) {
            String l = a.loadLabel(pm).toString().toLowerCase(Locale.ROOT);
            String k = l.replaceAll("[\\s'-]", "");
            if (k.equals(want) || (pkg == null && k.contains(want))) {
                label = l;
                pkg = a.activityInfo.packageName;
                if (k.equals(want)) break;
            }
        }
        double best = 0.65;
        if (pkg == null)
            for (ResolveInfo a : pm.queryIntentActivities(q, 0)) {
                String l = a.loadLabel(pm).toString().toLowerCase(Locale.ROOT);
                double now = like(want, l);
                if (now > best) { best = now; label = l; pkg = a.activityInfo.packageName; }
            }
        if (pkg == null) sorry("I cannot find " + name);
        else if (blockedApp(label + " " + pkg)) sorry("I cannot open private or payment apps.");
        else if (go(pm.getLaunchIntentForPackage(pkg))) { habit("open " + label); did("opened " + label); say("Opening " + label); }
    }

    // Returns {name, number}, or null after telling the user why
    private String alias(String name) {
        if (name.matches("him|her|them|usko|use|unko"))
            return getSharedPreferences("n", MODE_PRIVATE).getString("last", name);
        return getSharedPreferences("n", MODE_PRIVATE).getString("alias_" + name, name);
    }

    private String[] contact(String spoken) {
        String name = alias(spoken);
        if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            sorry("I need contacts permission."); return null;
        }
        Map<String, String> found = new LinkedHashMap<>();
        try (Cursor r = getContentResolver().query(Phone.CONTENT_URI,
                new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null)) {
            while (r != null && r.moveToNext()) {
                String n = r.getString(0), num = r.getString(1);
                if (n == null || num == null) continue;
                if (n.equalsIgnoreCase(name)) return new String[]{n, num};
                if (n.toLowerCase(Locale.ROOT).contains(name)) found.putIfAbsent(n, num);
            }
        }
        if (found.size() == 1) {
            String n = found.keySet().iterator().next();
            return new String[]{n, found.get(n)};
        }
        if (found.isEmpty()) {
            String[] near = closest(name);
            if (near != null) { guessed = true; return near; }
        }
        sorry(found.isEmpty() ? "I cannot find " + name : "there are many contacts named " + name + ". Say the full name.");
        return null;
    }

    // Speech may mishear a name: pick the closest sounding contact; the confirm panel shows who
    private String[] closest(String name) {
        String[] best = null;
        double score = 0.55;
        try (Cursor r = getContentResolver().query(Phone.CONTENT_URI,
                new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null)) {
            while (r != null && r.moveToNext()) {
                String n = r.getString(0), num = r.getString(1);
                if (n == null || num == null) continue;
                String low = n.toLowerCase(Locale.ROOT);
                double now = Math.max(like(name, low), like(name, low.split(" ")[0]));
                if (now > score) { score = now; best = new String[]{n, num}; }
            }
        }
        return best;
    }

    private static String sound(String s) {
        return s.replaceAll("[^a-z]", "").replace("ph", "f").replace("sh", "s").replace("z", "j")
            .replace("ee", "i").replace("oo", "u").replace("y", "i").replaceAll("(.)\\1+", "$1");
    }

    private static double like(String a, String b) {
        String x = sound(a), y = sound(b);
        if (x.isEmpty() || y.isEmpty()) return 0;
        return 1.0 - (double) distance(x, y) / Math.max(x.length(), y.length());
    }

    private static int distance(String a, String b) {
        int[] d = new int[b.length() + 1];
        for (int j = 0; j < d.length; j++) d[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int prev = d[0];
            d[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int t = d[j];
                d[j] = Math.min(Math.min(d[j] + 1, d[j - 1] + 1), prev + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                prev = t;
            }
        }
        return d[b.length()];
    }

    private void call(String name) {
        guessed = false;
        String[] p = contact(name);
        if (p == null) return;
        habit("call " + p[0]);
        getSharedPreferences("n", MODE_PRIVATE).edit().putString("last", p[0].toLowerCase(Locale.ROOT)).apply();
        Runnable dial = () -> {
            if (checkSelfPermission(android.Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED)
                {
                go(new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(p[1]))));
                did("called " + p[0]);
                watchCall(p[0], callWords, job, 90, false);
            }
            else sorry("I need phone permission.");
        };
        String found = p[0].toLowerCase(Locale.ROOT);
        String real = alias(name);
        if (!guessed) { say("Calling " + p[0]); dial.run(); }
        else confirm("Call " + p[0] + "\n" + p[1], dial);
    }

    // One reader for every way of asking to message someone. Returns {app, name, message}
    static String[] parseMessage(String c) {
        c = c.replaceFirst("^(?:(?:i will|i want to|i need to|can you|could you|now) )+", "");
        String app = null;
        Matcher a = Pattern.compile(" (?:(?:in|on|via|from) " + APPS + "(?: app| account| chat)?|" + APPS + " (?:pe|par|mein))\\b").matcher(" " + c);
        if (a.find()) {
            app = a.group(1) != null ? a.group(1) : a.group(2);
            c = ((" " + c).substring(0, a.start()) + (" " + c).substring(a.end())).trim();
        }
        String say = "(?:and say|and tell|saying|say|that)(?: him| her| them)?(?: that)?";
        String send = "(?:send (?:a )?(?:message|msg|text) to|message(?: to)?|msg(?: to)?|text(?: to)?)";
        String greet = "(hi|hello|hey|bye|ok|okay|thanks|thank you|good morning|good night|good evening|happy birthday)";
        Matcher m;
        if ((m = match("(?:send|text) " + greet + " to (.+)", c)) != null) return new String[]{app, m.group(2), m.group(1)};
        if ((m = match(send + " (.{1,40}?) " + say + " (.+)", c)) != null) return new String[]{app, m.group(1), m.group(2)};
        if ((m = match(send + " (\\S+)(?: (.+))?", c)) != null) return new String[]{app, m.group(1), m.group(2)};
        if (app != null && (m = match("(?:say|send) (.+) to (\\S+(?: \\S+)?)", c)) != null) return new String[]{app, m.group(2), m.group(1)};
        return null;
    }

    private void deliver(String app, String name, String text) {
        if (app == null || app.startsWith("what")) message(name, text);
        else social(app, name, text);
    }

    // WhatsApp stores a "call" row on each contact, which starts the call directly
    private void whatsappCall(String spoken, boolean video) {
        String name = alias(spoken);
        if (checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            sorry("I need contacts permission."); return;
        }
        String mime = "vnd.android.cursor.item/vnd.com.whatsapp." + (video ? "video.call" : "voip.call");
        Map<String, Long> found = new LinkedHashMap<>();
        try (Cursor r = getContentResolver().query(android.provider.ContactsContract.Data.CONTENT_URI,
                new String[]{"_id", "display_name"}, "mimetype=? AND display_name LIKE ?",
                new String[]{mime, "%" + name + "%"}, null)) {
            while (r != null && r.moveToNext()) found.putIfAbsent(r.getString(1), r.getLong(0));
        }
        String pick = null;
        for (String n : found.keySet()) if (n.equalsIgnoreCase(name)) pick = n;
        boolean exact = pick != null;
        if (pick == null && found.size() == 1) pick = found.keySet().iterator().next();
        if (pick == null) { sorry(found.isEmpty() ? "I cannot find " + name + " on WhatsApp." : "say the full name."); return; }
        Intent i = new Intent(Intent.ACTION_VIEW).setPackage("com.whatsapp")
            .setDataAndType(Uri.parse("content://com.android.contacts/data/" + found.get(pick)), mime);
        say("Calling " + pick + " on WhatsApp");
        go(i);
        watchCall(pick, callWords, job, 90, false);
    }

    // Other apps: search the name, open the chat, then ask before sending or calling
    private void social(String app, String spoken, String text) {
        String name = alias(spoken);
        String pkg = app.startsWith("insta") ? "com.instagram.android"
            : app.equals("facebook") || app.equals("messenger") ? "com.facebook.orca"
            : app.equals("telegram") ? "org.telegram.messenger"
            : app.equals("snapchat") ? "com.snapchat.android" : app.equals("linkedin") ? "com.linkedin.android"
            : app.equals("discord") ? "com.discord" : app.equals("signal") ? "org.thoughtcrime.securesms"
            : app.equals("sharechat") ? "in.mohalla.sharechat" : "com.twitter.android";
        shareMode = false;
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) { sorry(app + " is not installed."); return; }
        getSharedPreferences("n", MODE_PRIVATE).edit().putString("last", name).apply();
        String kind = app.startsWith("insta") ? "instagram" : app;
        String user = getSharedPreferences("n", MODE_PRIVATE).getString(kind + "_" + name, null);
        sureChat = user != null;
        if (user != null) {
            String link = kind.equals("instagram") ? "https://ig.me/m/" + user : "tg://resolve?domain=" + user;
            if (go(new Intent(Intent.ACTION_VIEW, Uri.parse(link)).setPackage(pkg))) stage(pkg, name, text, 3, job, 18);
        } else if (go(i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK))) stage(pkg, name, text, 5, job, 18);
    }

    private void stage(String pkg, String name, String text, int step, int id, int tries) {
        h.postDelayed(() -> {
            if (id != job) return;
            AccessibilityNodeInfo root = window();
            boolean done = false;
            if (root != null && pkg.contentEquals(root.getPackageName())) {
                if (sensitive(root)) { sorry("I will not touch this screen."); return; }
                if (step == 5) {   // look in the chat list first, search only if not there
                    if (click(chatRow(root, name))) stage(pkg, name, text, 3, id, 18);
                    else if (tries == 0) stage(pkg, name, text, 0, id, 18);
                    else {
                        if (tries == 17 || tries == 14)
                            click(find(root, "message", "messages", "messenger", "direct", "direct message", "chats", "chat", "inbox"));
                        else if (tries <= 11) {
                            AccessibilityNodeInfo list = tallestList(root, null);
                            if (list != null) list.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
                        }
                        stage(pkg, name, text, 5, id, tries - 1);
                    }
                    return;
                }
                if (step == 0) {
                    done = click(find(root, "search"));
                    if (!done) click(find(root, "message", "messages", "messenger", "direct", "chats", "chat", "inbox", "messaging", "new message", "new chat", "compose"));
                } else if (step == 1) {
                    done = fill(editBox(root), name);
                } else if (step == 2) {
                    List<AccessibilityNodeInfo> hits = root.findAccessibilityNodeInfosByText(name);
                    for (AccessibilityNodeInfo n : hits) {
                        String l = String.valueOf(n.getText()).toLowerCase(Locale.ROOT).trim();
                        if (!n.isEditable() && (l.equals(name) || l.startsWith(name + " ")) && click(n)) {
                            done = sureChat = true;
                            break;
                        }
                    }
                    if (!done && tries < 12)
                        for (AccessibilityNodeInfo n : hits)
                            if (!n.isEditable() && click(n)) { done = true; break; }
                } else if (text == null) {
                    if (find(root, "audio call", "voice call", "start audio call", "call") != null) {
                        Runnable ring = () -> {
                            AccessibilityNodeInfo now = window();
                            if (now != null && pkg.contentEquals(now.getPackageName()))
                                click(find(now, "audio call", "voice call", "start audio call", "call"));
                        };
                        if (sureChat) ring.run();
                        else confirm("Call on this screen? Check the name first.", ring);
                        return;
                    }
                } else if (step == 3) {
                    done = fill(messageBox(root, null), text);
                    if (!done && tries == 9) click(chatRow(root, name));
                    if (!done) click(find(root, "message", "send message", "chat"));
                } else if (find(root, "send", "send message", "send chat") != null) {
                    Runnable send = () -> {
                        AccessibilityNodeInfo now = window();
                        if (now != null && pkg.contentEquals(now.getPackageName())
                                && click(find(now, "send", "send message", "send chat"))) {
                            did("messaged " + name + ": " + text);
                            say("Message sent, sir");
                        } else sorry("I cannot press send.");
                    };
                    if (sureChat && (!shareMode || root.findAccessibilityNodeInfosByText("send").size() <= 1)) send.run();
                    else confirm("Send \"" + text + "\" to this chat? Check the name first.", send);
                    return;
                }
            }
            if (done) stage(pkg, name, text, shareMode && step == 2 ? 4 : step + 1, id, 18);
            else if (tries > 0) stage(pkg, name, text, step, id, tries - 1);
            else if (!shareMode && text != null && step < 4) {
                shareMode = true;
                sureChat = false;
                Intent share = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    .setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
                if (go(share)) stage(pkg, name, text, 0, id, 18);
            } else {
                String[] steps = {"finding search", "typing the name", "finding the chat", "finding the message box", "finding the send button"};
                AccessibilityNodeInfo now = window();
                String seen = "";
                if (step == 4 && now != null) {
                    List<String> names = new ArrayList<>();
                    buttons(now, names);
                    seen = " Buttons seen: " + String.join(", ", names);
                }
                sorry("I got stuck at " + steps[Math.min(step, 4)] + "." + seen);
            }
        }, 900);
    }

    // A chat whose title starts with the name. Two different matching titles means: ask first
    private AccessibilityNodeInfo chatRow(AccessibilityNodeInfo root, String name) {
        List<AccessibilityNodeInfo> rows = new ArrayList<>();
        Set<String> titles = new HashSet<>();
        collectRows(root, name, rows, titles);
        if (rows.isEmpty()) return null;
        sureChat = titles.size() <= 1;
        return rows.get(0);
    }

    private static void collectRows(AccessibilityNodeInfo n, String name, List<AccessibilityNodeInfo> rows, Set<String> titles) {
        if (n.isVisibleToUser() && !n.isEditable()) {
            for (CharSequence label : new CharSequence[]{n.getText(), n.getContentDescription()}) {
                if (label == null) continue;
                String l = label.toString().toLowerCase(Locale.ROOT).trim();
                if (l.equals(name) || l.startsWith(name + " ") || l.startsWith(name + ",")) {
                    rows.add(n);
                    if (label == n.getText()) titles.add(l);
                    break;
                }
            }
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo child = n.getChild(i);
            if (child != null) collectRows(child, name, rows, titles);
        }
    }

    private static AccessibilityNodeInfo tallestList(AccessibilityNodeInfo n, AccessibilityNodeInfo best) {
        if (n.isScrollable() && (best == null || height(n) > height(best))) best = n;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo child = n.getChild(i);
            if (child != null) best = tallestList(child, best);
        }
        return best;
    }

    private static int height(AccessibilityNodeInfo n) {
        android.graphics.Rect r = new android.graphics.Rect();
        n.getBoundsInScreen(r);
        return r.height();
    }

    // The lowest text box on screen that is not a search box
    private static AccessibilityNodeInfo messageBox(AccessibilityNodeInfo n, AccessibilityNodeInfo best) {
        if (n.isEditable() && !n.isPassword() && n.isVisibleToUser()
                && !(n.getHintText() + " " + n.getText() + " " + n.getContentDescription()).toLowerCase(Locale.ROOT).contains("search")
                && (best == null || bottom(n) > bottom(best))) best = n;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo child = n.getChild(i);
            if (child != null) best = messageBox(child, best);
        }
        return best;
    }

    private static int bottom(AccessibilityNodeInfo n) {
        android.graphics.Rect r = new android.graphics.Rect();
        n.getBoundsInScreen(r);
        return r.bottom;
    }

    // Button names near the bottom of the screen, to find out what an app calls its send button
    private void buttons(AccessibilityNodeInfo n, List<String> out) {
        if (n.isClickable() && !n.isEditable() && bottom(n) > getResources().getDisplayMetrics().heightPixels / 2) {
            CharSequence d = n.getContentDescription() != null ? n.getContentDescription() : n.getText();
            if (d != null && d.length() < 25 && out.size() < 12) out.add(d.toString());
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo child = n.getChild(i);
            if (child != null) buttons(child, out);
        }
    }

    private static AccessibilityNodeInfo find(AccessibilityNodeInfo n, String... words) {
        for (CharSequence label : new CharSequence[]{n.getText(), n.getContentDescription(), n.getHintText()}) {
            if (label == null) continue;
            String l = label.toString().toLowerCase(Locale.ROOT).trim();
            for (String w : words) if (l.equals(w) || (w.equals("search") && l.startsWith(w))) return n;
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo child = n.getChild(i);
            AccessibilityNodeInfo hit = child == null ? null : find(child, words);
            if (hit != null) return hit;
        }
        return null;
    }

    private static AccessibilityNodeInfo editBox(AccessibilityNodeInfo n) {
        if (n.isEditable() && !n.isPassword()) return n;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo child = n.getChild(i);
            AccessibilityNodeInfo hit = child == null ? null : editBox(child);
            if (hit != null) return hit;
        }
        return null;
    }

    private static boolean click(AccessibilityNodeInfo n) {
        for (; n != null; n = n.getParent())
            if (n.isClickable()) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        return false;
    }

    private static boolean fill(AccessibilityNodeInfo box, String text) {
        if (box == null) return false;
        Bundle b = new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        return box.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
    }

    // Calls: needs the phone permission. The message is spoken on speaker, so the caller may not hear it clearly
    private void answerCall(String words) {
        android.telecom.TelecomManager phone = getSystemService(android.telecom.TelecomManager.class);
        if (checkSelfPermission(android.Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED) {
            sorry("I need permission to answer calls."); return;
        }
        phone.acceptRingingCall();
        if (words == null) return;
        int id = job;
        h.postDelayed(() -> {
            AccessibilityNodeInfo screen = window();
            if (screen != null) click(find(screen, "speaker", "speaker off", "turn speaker on"));
        }, 1500);
        h.postDelayed(() -> {
            if (id == job) voice.speak("Hello, this is Neutron, an assistant. " + words, TextToSpeech.QUEUE_FLUSH, null, "c");
        }, 2800);
    }

    private void endCall() {
        if (Build.VERSION.SDK_INT < 28
                || checkSelfPermission(android.Manifest.permission.ANSWER_PHONE_CALLS) != PackageManager.PERMISSION_GRANTED) {
            sorry("I cannot end this call."); return;
        }
        getSystemService(android.telecom.TelecomManager.class).endCall();
    }

    // Habits are counted on the phone only and never sent anywhere
    private void habit(String what) {
        SharedPreferences prefs = getSharedPreferences("habits", MODE_PRIVATE);
        prefs.edit().putInt(what, prefs.getInt(what, 0) + 1).apply();
    }

    private void habits() {
        List<Map.Entry<String, ?>> all = new ArrayList<>(getSharedPreferences("habits", MODE_PRIVATE).getAll().entrySet());
        all.sort((a, b) -> (Integer) b.getValue() - (Integer) a.getValue());
        if (all.isEmpty()) { say("I have not learned your habits yet, sir"); return; }
        StringBuilder text = new StringBuilder("You mostly ");
        for (int i = 0; i < Math.min(3, all.size()); i++)
            text.append(i > 0 ? ", then " : "").append(all.get(i).getKey());
        say(text + ", sir");
    }

    // Picked up = the call timer appears. Ended without it = not picked up
    private void watchCall(String who, String words, int id, int tries, boolean started) {
        h.postDelayed(() -> {
            if (id != job) return;
            int mode = getSystemService(AudioManager.class).getMode();
            boolean inCall = mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION;
            AccessibilityNodeInfo screen = window();
            if (inCall && screen != null
                    && String.valueOf(screen.getPackageName()).matches(".*(dialer|incall|telecom|phone|contacts|whatsapp).*")
                    && timer(screen)) {
                did("called " + who + " and they picked up");
                Toast.makeText(this, who + " picked up", Toast.LENGTH_LONG).show();
                if (words == null) return;
                click(find(screen, "speaker", "speaker off", "turn speaker on"));
                String line = "Hello, this is Neutron, an assistant. " + words + ". I repeat. " + words;
                h.postDelayed(() -> voice.speak(line, TextToSpeech.QUEUE_FLUSH, null, "c"), 1200);
            } else if (started && !inCall) {
                did("called " + who + " and I did not see an answer");
                say("I did not see " + who + " pick up, sir");
            } else if (tries > 0) watchCall(who, words, id, tries - 1, started || inCall);
        }, 1000);
    }

    private static boolean timer(AccessibilityNodeInfo n) {
        String t = (n.getText() + " " + n.getContentDescription()).toLowerCase(Locale.ROOT);
        if (t.matches("(?s).*\\b\\d{1,2}:\\d{2}\\b.*") && !t.matches("(?s).*\\b(am|pm)\\b.*")) return true;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo child = n.getChild(i);
            if (child != null && timer(child)) return true;
        }
        return false;
    }

    // Past actions stay on the phone; questions about them are answered without any AI
    private List<JSONObject> context(String command) {
        List<JSONObject> out = new ArrayList<>();
        int start = Math.max(0, talk.size() - 12);
        for (int i = start - 1; i >= 0 && out.size() < 6; i--) {
            String text = talk.get(i).optString("content").toLowerCase(Locale.ROOT);
            for (String word : command.split(" "))
                if (word.length() > 4 && text.contains(word)) { out.add(0, talk.get(i)); break; }
        }
        out.addAll(talk.subList(start, talk.size()));
        return out;
    }

    private void did(String what) {
        SharedPreferences prefs = getSharedPreferences("n", MODE_PRIVATE);
        String all = prefs.getString("actions", "") + what + " at "
            + new java.text.SimpleDateFormat("h:mm a, d MMMM", Locale.US).format(new Date()) + "\n";
        if (all.length() > 60000) all = all.substring(all.indexOf('\n', all.length() - 60000) + 1);
        prefs.edit().putString("actions", all).apply();
    }

    private void recall(String q) {
        String kind = q.contains("call") ? "called" : q.matches(".*(message|text|send|sent|bhej).*") ? "messaged"
            : q.contains("open") ? "opened" : "";
        String[] lines = getSharedPreferences("n", MODE_PRIVATE).getString("actions", "").split("\n");
        List<String> named = new ArrayList<>(), recent = new ArrayList<>();
        for (int i = lines.length - 1; i >= 0; i--) {
            if (lines[i].isEmpty() || !lines[i].startsWith(kind)) continue;
            if (recent.size() < 3) recent.add(lines[i]);
            String[] w = lines[i].toLowerCase(Locale.ROOT).split("[ :]+");
            if (w.length > 1 && (" " + q + " ").contains(" " + w[1] + " ") && named.size() < 2) named.add(lines[i]);
        }
        if (!named.isEmpty()) say("Yes sir. I " + String.join(". Also ", named));
        else if (!recent.isEmpty()) say("I did not find that exact one, sir. Recently I " + String.join(". I ", recent));
        else say("I have no record of that, sir");
    }

    private void message(String name, String text) {
        guessed = false;
        String[] p = contact(name.replaceAll(" (?:on|in) what'?s ?app$", ""));
        if (p == null) return;
        String num = p[1].replaceAll("[^0-9+]", "");
        if (num.startsWith("+")) num = num.substring(1);
        else {
            num = num.replaceFirst("^0+", "");
            if (num.length() == 10) num = "91" + num;
        }
        lastTo = p[0];
        String url = "https://wa.me/" + num + "?text=" + Uri.encode(text);
        Runnable send = () -> {
            if (go(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage("com.whatsapp")))
                pressSend(text, job, 15);
        };
        getSharedPreferences("n", MODE_PRIVATE).edit().putString("last", p[0].toLowerCase(Locale.ROOT)).apply();
        String real = alias(name.replaceAll(" (?:on|in) what'?s ?app$", ""));
        if (!guessed) send.run();
        else confirm("WhatsApp " + p[0] + ":\n" + text, send);
    }

    private void pressSend(String text, int id, int tries) {
        h.postDelayed(() -> {
            if (id != job) return;
            AccessibilityNodeInfo root = window();
            if (root != null && "com.whatsapp".contentEquals(root.getPackageName())) {
                List<AccessibilityNodeInfo> box = root.findAccessibilityNodeInfosByViewId("com.whatsapp:id/entry");
                List<AccessibilityNodeInfo> send = root.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send");
                if (!box.isEmpty() && !send.isEmpty() && text.contentEquals(String.valueOf(box.get(0).getText()))) {
                    if (send.get(0).performAction(AccessibilityNodeInfo.ACTION_CLICK)) { did("messaged " + lastTo + ": " + text); say("Message sent, sir"); }
                    else sorry("I cannot press send.");
                    return;
                }
            }
            if (tries > 0) pressSend(text, id, tries - 1);
            else sorry("I cannot send it. Please check WhatsApp.");
        }, 800);
    }

    private void askAi(String ai, String q) {
        String pkg = ai.equals("gemini") ? "com.google.android.apps.bard"
            : ai.equals("claude") ? "com.anthropic.claude"
            : ai.equals("perplexity") ? "ai.perplexity.app.android"
            : ai.equals("deepseek") ? "com.deepseek.chat" : "com.openai.chatgpt";
        if (go(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, q).setPackage(pkg))) pressAiSend(pkg, job, 10);
    }

    private void pressAiSend(String pkg, int id, int tries) {
        h.postDelayed(() -> {
            if (id != job) return;
            AccessibilityNodeInfo root = window();
            if (root != null && pkg.contentEquals(root.getPackageName())
                    && click(find(root, "send", "send message", "send prompt", "submit"))) say("Sent, sir");
            else if (tries > 0) pressAiSend(pkg, id, tries - 1);
            else sorry("please press send yourself.");
        }, 800);
    }

    // Common Hinglish and mis-heard phrases, handled without any AI call
    private static String local(String c) {
        c = c.replaceAll("\\b(utube|you tube|yutub)\\b", "youtube").replaceAll("\\b(watsapp|whatsap|watsap|whats app|what's app|what sapp)\\b", "whatsapp")
            .replaceAll("^(insta|instant gram)\\b", "instagram").replaceAll("\\b(on|in) insta\\b", "$1 instagram");
        // English commands pass through, so words inside a message are never treated as a command
        if (c.matches("(send|message|text|msg|call|video call) .*")) return c;
        c = c.replaceAll("\\b(insta|instagram)(?= pe| par)", "instagram").replaceAll("\\bsnap(?= pe| par)", "snapchat");
        String app = "(instagram|snapchat|telegram|whatsapp)";
        String do_ = "(?: karo| kar do| kardo| lagao| laga do| kar)";
        String[][] rules = {
            {"(\\S+) ko (?:call|phone) (?:karo|lagao|kar do) aur (?:bolo|bol do|kaho)(?: ki)? (.+)", "call $1 and say $2"},
            {"(\\S+) ko " + app + " (?:pe|par) call (?:karo|lagao|kar do)", "call $1 on $2"},
            {app + " (?:pe|par) (\\S+) ko call (?:karo|lagao|kar do)", "call $2 on $1"},
            {"(\\S+) (?:se baat (?:karo|karao|karwao)|ko ring (?:karo|lagao))", "call $1"},
            {"(\\S+) ko " + app + " (?:pe|par) (.+?) (?:message bhejo|message karo|bhej do|bhejo)", "send $3 to $1 on $2"},
            {app + " (?:pe|par) (\\S+) ko (.+?) (?:message bhejo|message karo|bhej do|bhejo)", "send $3 to $2 on $1"},
            {"(\\S+) (?:ko|se) video call" + do_, "video call $1"},
            {"(\\S+) ko whatsapp (?:pe |par )?call" + do_, "call $1 on whatsapp"},
            {"whatsapp (?:pe |par )(\\S+) ko call" + do_, "call $1 on whatsapp"},
            {"(\\S+) ko (?:call|phone)" + do_, "call $1"},
            {"(\\S+) ko (?:insta|instagram) (?:pe |par )(.+?) (?:bhejo|bhej do|message karo)", "send $2 to $1 on instagram"},
            {"(\\S+) ko (?:message|msg) (?:bhejo|karo|bhej do) (?:ki )?(.+)", "send $2 to $1"},
            {"(\\S+) ko bol do (?:ki )?(.+)", "send $2 to $1"},
            {"(\\S+) ko (.+?) (?:message karo|message bhejo|bhejo|bhej do)", "send $2 to $1"},
            {"(?:google (?:pe |par )?)?youtube (?:pe |par )?(.+?) search" + do_ + "?", "youtube search $1"},
            {"search (.+) on youtube", "youtube search $1"},
            {"(?:google search|google pe|search karo|search kar do) (?:for )?(.+?)(?: search" + do_ + "?)?", "search $1"},
            {"(.+) search(?: karo| kar do| kardo| kar)", "search $1"},
            {"(.+) (?:kholo|khol do|chalu karo|chalu kar|open karo|open kar do)", "open $1"},
            {"(?:turn on (?:torch|flashlight)|(?:torch|flashlight|flash light|light) (?:on|chalu|jala).*)", "torch on"},
            {"(?:turn off (?:torch|flashlight)|(?:torch|flashlight|flash light|light) (?:off|band|bujha).*)", "torch off"},
            {"(?:increase volume|(?:volume|volum|awaaz|sound) .*(?:up|badha|increase|high).*)", "volume up"},
            {"(?:decrease volume|(?:volume|volum|awaaz|sound) .*(?:down|kam|decrease|low).*)", "volume down"},
            {"(?:back(?: karo| jao)?|wapas (?:jao|chalo|karo)|(?:piche|peeche) jao)", "go back"},
            {"home(?: screen)?(?: pe)? (?:jao|karo)", "go home"},
            {"(?:ruko|ruk jao|rehne do|band karo)", "stop"}};
        for (String[] r : rules)
            if (c.matches(r[0])) return c.replaceFirst("^(?:" + r[0] + ")$", r[1]);
        Matcher t = Pattern.compile("(\\d{1,2})(?:[: ](\\d{2}))?").matcher(c);
        if (c.matches(".*\\b(alarm|alram)\\b.*") && c.matches(".*\\b(baje|subah|raat|shaam)\\b.*") && t.find()) {
            String min = t.group(2) != null ? t.group(2) : c.contains("saade") ? "30" : "00";
            return "set alarm for " + t.group(1) + ":" + min + (c.matches(".*\\b(raat|shaam|dopahar|pm)\\b.*") ? " pm" : " am");
        }
        return c;
    }

    private void alarm(Matcher m) {
        int hour = Integer.parseInt(m.group(1));
        int min = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
        if (m.group(3) != null) hour = hour % 12 + (m.group(3).startsWith("p") ? 12 : 0);
        if (hour > 23 || min > 59) { sorry("that time is not valid."); return; }
        if (go(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, min).putExtra(AlarmClock.EXTRA_SKIP_UI, true)))
            say(String.format(Locale.US, "Alarm set for %d:%02d", hour, min));
    }

    private void torch(boolean on) {
        try {
            CameraManager cm = getSystemService(CameraManager.class);
            cm.setTorchMode(cm.getCameraIdList()[0], on);
        } catch (Exception e) { sorry("I cannot use the torch."); }
    }

    // ---------- Screen control (never inside private apps) ----------
    private AccessibilityNodeInfo screen() {
        AccessibilityNodeInfo root = window();
        if (root == null || !SAFE_APPS.contains(String.valueOf(root.getPackageName())) || sensitive(root)) {
            sorry("I cannot control this screen.");
            return null;
        }
        return root;
    }

    // True if a payment, PIN or password screen is visible, even inside a safe app
    private boolean sensitive(AccessibilityNodeInfo n) {
        String s = (n.getText() + " " + n.getContentDescription()).toLowerCase(Locale.ROOT).replace('\n', ' ');
        if (n.isPassword() || s.matches(".*\\b(upi|cvv|otp|pin|password|payment|pay now|send money|net banking)\\b.*")) return true;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c != null && sensitive(c)) return true;
        }
        return false;
    }

    private void tap(String word) {
        AccessibilityNodeInfo root = screen();
        if (root == null) return;
        if (word.matches(".*\\b(buy|order|purchase|delete)\\b.*")) { sorry("please do that yourself."); return; }
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText(word))
            for (AccessibilityNodeInfo x = n; x != null; x = x.getParent())
                if (x.isClickable() && x.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return;
        sorry("I cannot find " + word);
    }

    private void type(String text) {
        AccessibilityNodeInfo root = screen();
        if (root == null) return;
        AccessibilityNodeInfo box = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (box == null || box.isPassword()) { sorry("tap a normal text box first."); return; }
        Bundle b = new Bundle();
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
        box.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
    }

    private void scroll(boolean down) {
        AccessibilityNodeInfo root = screen();
        if (root != null && !scroll(root, down)) sorry("I cannot scroll here.");
    }

    private boolean scroll(AccessibilityNodeInfo n, boolean down) {
        if (n.isScrollable() && n.performAction(down ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) return true;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c != null && scroll(c, down)) return true;
        }
        return false;
    }

    // ---------- Confirm panel ----------
    private void confirm(String question, Runnable yes) {
        closePanel();
        closeScreen();
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(40, 40, 40, 40);
        l.setBackgroundColor(0xFF1E1E2E);
        TextView q = new TextView(this);
        q.setText(question);
        q.setTextColor(Color.WHITE);
        q.setTextSize(18);
        Button ok = new Button(this), no = new Button(this);
        ok.setText("Yes");
        no.setText("No");
        ok.setOnClickListener(v -> { closePanel(); yes.run(); });
        no.setOnClickListener(v -> closePanel());
        l.addView(q);
        l.addView(ok);
        l.addView(no);
        WindowManager.LayoutParams p = params(-1, -2);
        p.gravity = Gravity.BOTTOM;
        wm.addView(l, p);
        panel = l;
        pending = yes;
        say("Please confirm, sir");
    }

    private void closePanel() {
        pending = null;
        if (panel != null) { wm.removeView(panel); panel = null; }
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (logo == null || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        String keyboard = String.valueOf(android.provider.Settings.Secure.getString(getContentResolver(), "default_input_method"));
        if (pkg.equals("android") || pkg.equals("com.android.systemui") || pkg.equals("com.google.android.gms")
                || keyboard.startsWith(pkg + "/")
                || (pkg.equals(getPackageName()) && !String.valueOf(e.getClassName()).contains("MainActivity"))) return;
        String label = "";
        try {
            label = getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException ignored) {}
        boolean secret = blockedApp((label + " " + pkg).toLowerCase(Locale.ROOT));
        if (secret == hidden) return;
        hidden = secret;
        if (secret) {
            job++;
            turn++;
            memo = null;
            textTo = null;
            closePanel();
            voice.stop();
        }
        showLogo();
    }
    @Override public void onInterrupt() {}

    @Override
    public void onDestroy() {
        alive = false;
        h.removeCallbacksAndMessages(null);
        closePanel();
        if (logo != null) wm.removeView(logo);
        if (voice != null) voice.shutdown();
        self = null;
        super.onDestroy();
    }
}
