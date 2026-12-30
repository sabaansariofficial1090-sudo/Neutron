package com.neutron.app;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.graphics.Color;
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
    private String memo, textTo, textApp;
    private volatile boolean asleep, hidden;
    private final List<JSONObject> talk = new ArrayList<>();
    private static final String APPS = "(instagram|insta|facebook|messenger|telegram|snapchat|twitter|whats ?app|what's ?app)";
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
        logo.setOnClickListener(v -> {
            voice.stop();
            if (capturing) finishNow = true;   // tap again: answer immediately
            else tapped = true;
        });
        logo.setOnLongClickListener(v -> {
            wake = !wake;
            say(wake ? "Wake mode on" : "Wake mode off");
            return true;
        });
        WindowManager.LayoutParams p = params(220, 220);
        p.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        wm.addView(logo, p);
        asleep = getSharedPreferences("n", MODE_PRIVATE).getBoolean("sleep", false);
        if (asleep) logo.setVisibility(View.GONE);
        new Thread(this::mic).start();
        Toast.makeText(this, "Neutron v12 ready", Toast.LENGTH_LONG).show();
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

    // A tilted, spinning galaxy: big while listening, thinking or speaking, small otherwise
    private class Galaxy extends View {
        boolean listening;
        long busyUntil;
        private float size = 0.55f, spin;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Galaxy(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas cv) {
            boolean big = listening || (voice != null && voice.isSpeaking()) || System.currentTimeMillis() < busyUntil;
            size += ((big ? 1f : 0.55f) - size) * 0.15f;
            spin += big ? 0.09f : 0.03f;
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = getWidth() / 2f * size;
            p.setAlpha(255);
            p.setShader(new RadialGradient(cx, cy, r, new int[]{0xF0101030, 0xC0301060, 0x00000000},
                new float[]{0f, 0.7f, 1f}, Shader.TileMode.CLAMP));
            cv.drawCircle(cx, cy, r, p);
            p.setShader(null);
            for (int i = 0; i < 150; i++) {
                float t = (i / 3) / 50f;
                double angle = spin + t * 5 + (i % 3) * 2.094 + ((i * 37) % 11 - 5) * 0.035;
                float x = (float) Math.cos(angle) * t, z = (float) Math.sin(angle) * t;
                float depth = 1f + 0.25f * z, y = z * 0.5f;
                float sx = cx + (x * 0.94f - y * 0.34f) * r * 0.85f * depth;
                float sy = cy + (x * 0.34f + y * 0.94f) * r * 0.85f * depth;
                p.setColor(i % 3 == 0 ? 0xFF7DF9FF : i % 3 == 1 ? 0xFFB388FF : 0xFFFF8AD8);
                p.setAlpha((int) (170 + 80 * z));
                cv.drawCircle(sx, sy, (2f + 2.5f * (1 - t)) * size * depth, p);
            }
            p.setAlpha(255);
            p.setShader(new RadialGradient(cx, cy, r * 0.32f, new int[]{0xFFFFFFFF, 0xAA9FA8FF, 0x00000000},
                null, Shader.TileMode.CLAMP));
            cv.drawCircle(cx, cy, r * 0.32f, p);
            p.setShader(null);
            postInvalidateDelayed(big ? 16 : 40);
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
                if (finishNow || (spoke && quiet >= (len < 30 ? 8 : 15)) || (!spoke && len >= 40) || len >= 200) {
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
        List<JSONObject> past = new ArrayList<>(talk);
        new Thread(() -> {
            try {
                String rules = "You are Neutron, a phone assistant. The user speaks English or Hinglish and speech-to-text may contain mistakes. "
                    + "To act, reply with up to 3 lines, each exactly one of: open APP | call NAME | send MESSAGE to NAME | ask ai QUESTION | "
                    + "search QUERY | torch on | torch off | volume up | volume down | go back | go home | scroll up | scroll down | "
                    + "tap LABEL | type TEXT | set alarm for H:MM am. 'text', 'message' or 'whatsapp' someone means send. If the user names instagram, facebook, telegram, snapchat or twitter, add ' on APPNAME' after NAME. "
                    + "Write names in English letters. Put a send or call line last. Never do payments or banking. "
                    + "If a detail such as the message text is missing, or the user is just asking or chatting, reply with one line: "
                    + "the word say, a colon, and then your real answer in English. In a normal conversation or question, answer naturally "
                    + "in up to 4 sentences, using the earlier messages. Examples: 'how are you' = say: I am doing great, sir. How are you? "
                    + "'naman ko bolo main aa raha hoon' = send main aa raha hoon to naman. "
                    + "'mummy ko phone lagao' = call mummy. 'light jala do' = torch on. "
                    + "'awaaz badhao' = volume up. 'subah 7 baje utha dena' = set alarm for 7:00 am. "
                    + "'gaane sunao' = open youtube. 'piche jao' = go back. 'chatgpt se recipe pucho' = ask ai recipe. 'biryani ki recipe dhundo' = search biryani recipe. Contact names can be ordinary words such as Will, May or Joy. If it is song lyrics or film dialogue, reply: ignore.";
                JSONArray msgs = new JSONArray().put(new JSONObject().put("role", "system").put("content", rules));
                for (JSONObject old : past) msgs.put(old);
                if (before != null) msgs.put(new JSONObject().put("role", "user").put("content", before));
                msgs.put(new JSONObject().put("role", "user").put("content", command));
                JSONObject q = new JSONObject().put("model", "openai/gpt-oss-120b").put("reasoning_effort", "low")
                    .put("messages", msgs);
                String a = new JSONObject(post("chat/completions", "application/json", q.toString().getBytes("UTF-8")))
                    .getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim();
                h.post(() -> {
                    if (my != turn) return;
                    if (a.equalsIgnoreCase("ignore")) return;
                    try {
                        talk.add(new JSONObject().put("role", "user").put("content", command));
                        talk.add(new JSONObject().put("role", "assistant").put("content", a));
                        while (talk.size() > 10) talk.remove(0);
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
                    ? "the free limit is over for now." : "I cannot understand that right now.";
                h.post(() -> sorry(why));
            }
        }).start();
    }

    private AccessibilityNodeInfo window() {
        return asleep || hidden ? null : getRootInActiveWindow();
    }

    private void showLogo() {
        logo.setVisibility(asleep || hidden ? View.GONE : View.VISIBLE);
    }

    private void setAsleep(boolean sleep) {
        asleep = sleep;
        getSharedPreferences("n", MODE_PRIVATE).edit().putBoolean("sleep", sleep).apply();
        job++;
        turn++;
        memo = null;
        textTo = null;
        talk.clear();
        closePanel();
        showLogo();
        say(sleep ? "Going to sleep, sir" : "I am awake, sir");
    }

    void say(String s) {
        logo.busyUntil = System.currentTimeMillis() + 1500;
        logo.invalidate();
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
        voice.speak(s, TextToSpeech.QUEUE_FLUSH, null, "n");
    }

    private void sorry(String why) { say("Sorry sir, " + why); }

    // ---------- Command engine ----------
    void run(String raw) {
        if (hidden || !unlocked()) return;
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
        if (c.isEmpty()) { say("Yes sir"); return; }
        if (pending != null && c.equals("yes")) { Runnable y = pending; closePanel(); y.run(); return; }
        if (c.equals("no")) { closePanel(); return; }
        if (c.equals("stop") || c.equals("cancel")) { memo = null; textTo = null; talk.clear(); voice.stop(); job++; closePanel(); say("Stopped, sir"); return; }
        if (c.matches(PRIVATE_WORDS)) { sorry("I cannot touch payments or private data."); return; }
        job++;
        closePanel();
        c = local(c).replaceFirst("^(chat ?gpt|gemini|claude) se (.+) (?:pucho|poocho|puchho)$", "$2 $1 se pucho");
        Matcher m;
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
        String verbs = "(?:send (?:a )?(?:message|msg|text) to|text(?: to)?|message(?: to)?|msg(?: to)?|whatsapp to)";
        String who = null, app = null, body = null;
        if ((m = match(verbs + " (.{1,40}?) (?:in|on|via) " + APPS + "(?: (?:saying|that))?(?: (.+))?", c)) != null) {
            who = m.group(1); app = m.group(2); body = m.group(3);
        } else if ((m = match(verbs + " (\\S+)(?: (?:saying|that))?(?: (.+))?", c)) != null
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
        if (pkg == null) sorry("I cannot find " + name);
        else if (blockedApp(label + " " + pkg)) sorry("I cannot open private or payment apps.");
        else if (go(pm.getLaunchIntentForPackage(pkg))) say("Opening " + label);
    }

    // Returns {name, number}, or null after telling the user why
    private String alias(String name) {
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
            if (near != null) return near;
        }
        sorry(found.isEmpty() ? "I cannot find " + name : "there are many contacts named " + name + ". Say the full name.");
        return null;
    }

    // Speech may spell a name slightly differently; the confirm panel shows who was chosen
    private String[] closest(String name) {
        String[] best = null;
        int matches = 0;
        try (Cursor r = getContentResolver().query(Phone.CONTENT_URI,
                new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null)) {
            while (r != null && r.moveToNext()) {
                String n = r.getString(0);
                if (n == null || r.getString(1) == null || distance(n.toLowerCase(Locale.ROOT).split(" ")[0], name) > 1) continue;
                if (best == null || !best[0].equals(n)) matches++;
                best = new String[]{n, r.getString(1)};
            }
        }
        return matches == 1 ? best : null;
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
        String[] p = contact(name);
        if (p == null) return;
        Runnable dial = () -> {
            if (checkSelfPermission(android.Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED)
                go(new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(p[1]))));
            else sorry("I need phone permission.");
        };
        String found = p[0].toLowerCase(Locale.ROOT);
        String real = alias(name);
        if (found.equals(real) || found.startsWith(real + " ")) { say("Calling " + p[0]); dial.run(); }
        else confirm("Call " + p[0] + "\n" + p[1], dial);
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
        if (exact) { say("Calling " + pick + " on WhatsApp"); go(i); }
        else confirm("WhatsApp call " + pick, () -> go(i));
    }

    // Other apps: search the name, open the chat, then ask before sending or calling
    private void social(String app, String spoken, String text) {
        String name = alias(spoken);
        String pkg = app.startsWith("insta") ? "com.instagram.android"
            : app.equals("facebook") || app.equals("messenger") ? "com.facebook.orca"
            : app.equals("telegram") ? "org.telegram.messenger"
            : app.equals("snapchat") ? "com.snapchat.android" : "com.twitter.android";
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) { sorry(app + " is not installed."); return; }
        if (go(i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK))) stage(pkg, name, text, 0, job, 12);
    }

    private void stage(String pkg, String name, String text, int step, int id, int tries) {
        h.postDelayed(() -> {
            if (id != job) return;
            AccessibilityNodeInfo root = window();
            boolean done = false;
            if (root != null && pkg.contentEquals(root.getPackageName())) {
                if (sensitive(root)) { sorry("I will not touch this screen."); return; }
                if (step == 0) {
                    done = click(find(root, "search"));
                    if (!done) click(find(root, "message", "messages", "messenger", "direct", "chats"));
                } else if (step == 1) {
                    done = fill(editBox(root), name);
                } else if (step == 2) {
                    for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText(name))
                        if (!n.isEditable() && click(n)) { done = true; break; }
                } else if (text == null) {
                    if (find(root, "audio call", "voice call", "start audio call", "call") != null) {
                        confirm("Call on this screen? Check the name first.", () -> {
                            AccessibilityNodeInfo now = window();
                            if (now != null && pkg.contentEquals(now.getPackageName()))
                                click(find(now, "audio call", "voice call", "start audio call", "call"));
                        });
                        return;
                    }
                } else if (step == 3) {
                    done = fill(editBox(root), text);
                } else {
                    confirm("Send \"" + text + "\" to this chat? Check the name first.", () -> {
                        AccessibilityNodeInfo now = window();
                        if (now == null || !pkg.contentEquals(now.getPackageName()) || !click(find(now, "send")))
                            sorry("I cannot press send.");
                    });
                    return;
                }
            }
            if (done) stage(pkg, name, text, step + 1, id, 12);
            else if (tries > 0) stage(pkg, name, text, step, id, tries - 1);
            else sorry("I cannot finish this in the app. Please do it yourself.");
        }, 900);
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

    private void message(String name, String text) {
        String[] p = contact(name.replaceAll(" (?:on|in) what'?s ?app$", ""));
        if (p == null) return;
        String num = p[1].replaceAll("[^0-9+]", "");
        if (num.startsWith("+")) num = num.substring(1);
        else {
            num = num.replaceFirst("^0+", "");
            if (num.length() == 10) num = "91" + num;
        }
        String url = "https://wa.me/" + num + "?text=" + Uri.encode(text);
        confirm("WhatsApp " + p[0] + ":\n" + text, () -> {
            if (go(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage("com.whatsapp")))
                pressSend(text, job, 15);
        });
    }

    private void pressSend(String text, int id, int tries) {
        h.postDelayed(() -> {
            if (id != job) return;
            AccessibilityNodeInfo root = window();
            if (root != null && "com.whatsapp".contentEquals(root.getPackageName())) {
                List<AccessibilityNodeInfo> box = root.findAccessibilityNodeInfosByViewId("com.whatsapp:id/entry");
                List<AccessibilityNodeInfo> send = root.findAccessibilityNodeInfosByViewId("com.whatsapp:id/send");
                if (!box.isEmpty() && !send.isEmpty() && text.contentEquals(String.valueOf(box.get(0).getText()))) {
                    if (send.get(0).performAction(AccessibilityNodeInfo.ACTION_CLICK)) say("Message sent, sir");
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
        String do_ = "(?: karo| kar do| kardo| lagao| laga do| kar)";
        String[][] rules = {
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
