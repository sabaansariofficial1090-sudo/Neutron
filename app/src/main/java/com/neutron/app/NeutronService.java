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
import android.speech.*;
import android.speech.tts.TextToSpeech;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import java.util.*;
import java.util.regex.*;

public class NeutronService extends AccessibilityService implements RecognitionListener {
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
    private SpeechRecognizer ear;
    private TextToSpeech voice;
    private boolean listening, wake = true;
    private int job;

    private final Runnable loop = new Runnable() {
        public void run() {
            if (wake && !listening && unlocked() && !voice.isSpeaking()) listen();
            h.postDelayed(this, 1200);
        }
    };

    @Override
    protected void onServiceConnected() {
        self = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        voice = new TextToSpeech(this, s -> { if (s == TextToSpeech.SUCCESS) voice.setLanguage(Locale.US); });
        ear = SpeechRecognizer.createSpeechRecognizer(this);
        ear.setRecognitionListener(this);
        logo = new TextView(this);
        logo.setText("N");
        logo.setTextSize(24);
        logo.setTextColor(Color.WHITE);
        logo.setGravity(Gravity.CENTER);
        paint(false);
        logo.setOnClickListener(v -> listen());
        logo.setOnLongClickListener(v -> {
            wake = !wake;
            if (!wake) { ear.cancel(); listening = false; paint(false); }
            say(wake ? "Wake mode on" : "Wake mode off");
            return true;
        });
        WindowManager.LayoutParams p = params(150, 150);
        p.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        wm.addView(logo, p);
        h.post(loop);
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

    private void listen() {
        if (!unlocked()) return;
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return;
        listening = true;
        ear.cancel();
        ear.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN"));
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
        String c = t.replaceAll("\\b(wake up|hello|hey|neutron|please|jaago|jago|utho)\\b", " ")
            .replaceAll("\\s+", " ").trim();
        if (c.isEmpty()) { say("Yes sir"); return; }
        if (c.equals("stop") || c.equals("cancel")) { job++; closePanel(); say("Stopped, sir"); return; }
        if (c.matches(PRIVATE_WORDS)) { sorry("I cannot touch payments or private data."); return; }
        job++;
        closePanel();
        Matcher m;
        if ((m = match("(?:open (?!notification|recent|my notification)(.+)|(.+) kholo)", c)) != null) open(m.group(1) != null ? m.group(1) : m.group(2));
        else if ((m = match("call (.+)", c)) != null) call(m.group(1));
        else if ((m = match("send (.+) to (.+)", c)) != null) message(m.group(2), m.group(1));
        else if ((m = match("message (.+?) (?:saying|that) (.+)", c)) != null) message(m.group(1), m.group(2));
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
                if (n.toLowerCase(Locale.ROOT).contains(name)) found.put(n, num);
            }
        }
        if (found.size() == 1) {
            String n = found.keySet().iterator().next();
            return new String[]{n, found.get(n)};
        }
        sorry(found.isEmpty() ? "I cannot find " + name : "there are many contacts named " + name + ". Say the full name.");
        return null;
    }

    private void call(String name) {
        String[] p = contact(name);
        if (p == null) return;
        confirm("Call " + p[0] + "\n" + p[1], () -> {
            if (checkSelfPermission(android.Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED)
                go(new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(p[1]))));
            else sorry("I need phone permission.");
        });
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
                pressSend(text, job, 10);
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
        say("Please confirm, sir");
    }

    private void closePanel() {
        if (panel != null) { wm.removeView(panel); panel = null; }
    }

    // ---------- Speech callbacks ----------
    @Override public void onResults(Bundle b) {
        listening = false;
        paint(false);
        ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        if (r != null && !r.isEmpty()) run(r.get(0));
    }
    @Override public void onError(int e) { listening = false; paint(false); }
    @Override public void onReadyForSpeech(Bundle b) { paint(true); }
    @Override public void onBeginningOfSpeech() {}
    @Override public void onRmsChanged(float v) {}
    @Override public void onBufferReceived(byte[] b) {}
    @Override public void onEndOfSpeech() {}
    @Override public void onPartialResults(Bundle b) {}
    @Override public void onEvent(int e, Bundle b) {}

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    @Override
    public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        closePanel();
        if (logo != null) wm.removeView(logo);
        if (ear != null) ear.destroy();
        if (voice != null) voice.shutdown();
        self = null;
        super.onDestroy();
    }
}
