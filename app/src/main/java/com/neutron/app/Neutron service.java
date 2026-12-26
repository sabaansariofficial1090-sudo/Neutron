package com.neutron.app;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.graphics.Color;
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
        ".*\\b(pay|payment|paytm|gpay|phonepe|bank|banking|upi|otp|password|pin|cvv|wallet|photo|photos|gallery)\\b.*";
    private static final String[] BLOCKED_APPS = {"pay", "paisa", "bank", "upi", "bhim", "wallet",
        "cash", "yono", "sbi", "hdfc", "kotak", "axis", "dreamplug", "photos", "gallery", "phonepe", "mobikwik", "freecharge", "icici",
        "bajaj", "groww", "zerodha", "upstox", "imobile"};
    // Tap, type and scroll work ONLY inside these apps
    private static final List<String> SAFE_APPS = Arrays.asList("com.whatsapp", "com.whatsapp.w4b",
        "com.instagram.android", "com.facebook.katana", "com.google.android.youtube",
        "com.twitter.android", "org.telegram.messenger", "com.snapchat.android", "com.openai.chatgpt");

    private final Handler h = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private TextView logo;
    private View panel;
    private TextToSpeech voice;
    private volatile boolean alive = true, wake = true, tapped, followUp;
    private boolean aiPass;
    private String memo;
    private int turn;
    private Runnable pending;
    private int job;

    @Override
    protected void onServiceConnected() {
        self = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        voice = new TextToSpeech(this, x -> { if (x == TextToSpeech.SUCCESS) voice.setLanguage(Locale.US); });
        logo = new TextView(this);
        logo.setText("N");
        logo.setTextSize(24);
        logo.setTextColor(Color.WHITE);
        logo.setGravity(Gravity.CENTER);
        paint(false);
        logo.setOnClickListener(v -> tapped = true);
        logo.setOnLongClickListener(v -> {
            wake = !wake;
            say(wake ? "Wake mode on" : "Wake mode off");
            return true;
        });
        WindowManager.LayoutParams p = params(150, 150);
        p.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        wm.addView(logo, p);
        new Thread(this::mic).start();
    }

    private WindowManager.LayoutParams params(int w, int height) {
        return new WindowManager.LayoutParams(w, height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
    }

    private void paint(boolean active) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(active ? 0xFF00BFA5 : 0xCC3949AB);
        logo.setBackground(d);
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
            Recognizer spot = new Recognizer(model, 16000f, "[\"neutron\", \"[unk]\"]");
            short[] b = new short[1600];
            ArrayDeque<short[]> recent = new ArrayDeque<>();
            ByteArrayOutputStream clip = null;
            boolean spoke = false, forced = false;
            int quiet = 0, len = 0;
            double floor = 300;
            while (alive) {
                if (!unlocked() || !(wake || tapped || followUp)
                        || checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    if (rec != null) { rec.release(); rec = null; }
                    clip = null;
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
                if (voice.isSpeaking()) { if (clip != null && forced) followUp = true; recent.clear(); clip = null; continue; }
                short[] chunk = Arrays.copyOf(b, n);
                double sum = 0;
                for (short v : chunk) sum += (double) v * v;
                double rms = Math.sqrt(sum / n);
                if (clip == null) {
                    recent.add(chunk);
                    if (recent.size() > 20) recent.poll();
                    forced = tapped || followUp;
                    boolean hit = forced;
                    if (!hit) {
                        String heard = spot.acceptWaveForm(chunk, n) ? spot.getResult() : spot.getPartialResult();
                        hit = heard.contains("neutron");
                    }
                    if (!hit) { floor = floor * 0.95 + rms * 0.05; continue; }
                    clip = new ByteArrayOutputStream();
                    if (!forced) for (short[] old : recent) add(clip, old);
                    tapped = followUp = spoke = false;
                    quiet = len = 0;
                    spot.reset();
                    h.post(() -> paint(true));
                    continue;
                }
                add(clip, chunk);
                len++;
                if (rms > floor * 2 + 250) { quiet = 0; spoke = true; } else quiet++;
                if ((spoke && quiet >= 6) || (!spoke && len >= 30) || len >= 100) {
                    if (spoke || !forced) send(clip.toByteArray(), forced);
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
                o.write(("--x\r\nContent-Disposition: form-data; name=\"model\"\r\n\r\nwhisper-large-v3-turbo\r\n"
                    + "--x\r\nContent-Disposition: form-data; name=\"language\"\r\n\r\nen\r\n"
                    + "--x\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.wav\"\r\n\r\n").getBytes());
                o.write(w.array());
                o.write(pcm);
                o.write("\r\n--x--\r\n".getBytes());
                String text = new JSONObject(post("audio/transcriptions",
                    "multipart/form-data; boundary=x", o.toByteArray())).getString("text");
                h.post(() -> run(forced ? "neutron " + text : text));
            } catch (Exception e) {
                h.post(() -> sorry("I cannot reach the server. Check the internet and API key."));
            }
        }).start();
    }

    private void understand(String command) {
        int my = turn;
        String before = memo;
        memo = null;
        new Thread(() -> {
            try {
                String rules = "You are Neutron, a phone assistant. The user speaks English or Hinglish and speech-to-text may contain mistakes. "
                    + "To act, reply with up to 3 lines, each exactly one of: open APP | call NAME | send MESSAGE to NAME | ask ai QUESTION | "
                    + "search QUERY | torch on | torch off | volume up | volume down | go back | go home | scroll up | scroll down | "
                    + "tap LABEL | type TEXT | set alarm for H:MM am. 'text', 'message' or 'whatsapp' someone means send. "
                    + "Write names in English letters. Put a send or call line last. Never do payments or banking. "
                    + "If a detail such as the message text is missing, or the user is just asking or chatting, reply with one line: "
                    + "say: your short English answer or question. No other words.";
                JSONArray msgs = new JSONArray().put(new JSONObject().put("role", "system").put("content", rules));
                if (before != null) msgs.put(new JSONObject().put("role", "user").put("content", before));
                msgs.put(new JSONObject().put("role", "user").put("content", command));
                JSONObject q = new JSONObject().put("model", "openai/gpt-oss-120b").put("reasoning_effort", "low")
                    .put("messages", msgs);
                String a = new JSONObject(post("chat/completions", "application/json", q.toString().getBytes("UTF-8")))
                    .getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim();
                h.post(() -> {
                    if (my != turn) return;
                    if (a.toLowerCase(Locale.ROOT).startsWith("say:")) {
                        String reply = a.substring(4).trim();
                        if (reply.endsWith("?")) {
                            memo = command + " (you asked: " + reply + ")";
                            followUp = true;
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

    void say(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
        voice.speak(s, TextToSpeech.QUEUE_FLUSH, null, "n");
    }

    private void sorry(String why) { say("Sorry sir, " + why); }

    // ---------- Command engine ----------
    void run(String raw) {
        if (!unlocked()) return;
        String t = raw.toLowerCase(Locale.ROOT).replaceAll("new ?tron|nutron|neuron", "neutron")
            .replaceAll("[,.!?]", " ").replaceAll("\\s+", " ").trim();
        if (!t.matches(".*\\bneutron\\b.*")) return;
        String c = t.replaceFirst("^((wake up|hello|hey|ok|okay|please|neutron|jaago|jago|utho)( |$))+", "")
            .replaceAll("\\bneutron\\b", "").replaceAll("( please)+$", "").replaceAll("\\s+", " ").trim();
        if (!aiPass) {
            turn++;
            if (memo != null && !c.equals("stop") && !c.equals("cancel")) {
                understand(t.replaceFirst("^neutron ", ""));
                return;
            }
        }
        if (c.isEmpty()) { followUp = true; say("Yes sir"); return; }
        if (pending != null && c.equals("yes")) { Runnable y = pending; closePanel(); y.run(); return; }
        if (c.equals("no")) { closePanel(); return; }
        if (c.equals("stop") || c.equals("cancel")) { memo = null; job++; closePanel(); say("Stopped, sir"); return; }
        if (c.matches(PRIVATE_WORDS)) { sorry("I cannot touch payments or private data."); return; }
        job++;
        closePanel();
        Matcher m;
        if ((m = match("(?:open (?!notification|recent|my notification)(.+)|(.+) (?:kholo|khol do|chalu karo|chalao))", c)) != null) open(m.group(1) != null ? m.group(1) : m.group(2));
        else if ((m = match("call (?:to )?(.+)", c)) != null) call(m.group(1));
        else if (aiPass && (m = match("send (.+) to (.+)", c)) != null) message(m.group(2), m.group(1));
        else if (aiPass && (m = match("message (.+?) (?:saying|that) (.+)", c)) != null) message(m.group(1), m.group(2));
        else if ((m = match("ask (?:chat ?gpt|ai) (.+)", c)) != null) askAi(m.group(1));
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
        else sorry("I cannot do that yet.");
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
    private String[] contact(String name) {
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
        if (found.equals(name) || found.startsWith(name + " ")) { say("Calling " + p[0]); dial.run(); }
        else confirm("Call " + p[0] + "\n" + p[1], dial);
    }

    private void message(String name, String text) {
        String[] p = contact(name.replaceAll(" on whats ?app$", ""));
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
            AccessibilityNodeInfo root = getRootInActiveWindow();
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

    private void askAi(String q) {
        if (go(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, q).setPackage("com.openai.chatgpt")))
            say("Please check and press send, sir");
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
        AccessibilityNodeInfo root = getRootInActiveWindow();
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

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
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
