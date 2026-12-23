package com.neutron.app;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;
import java.util.Locale;

public class MainActivity extends Activity {
    // Neutron never opens apps containing these words
    private static final String[] BLOCKED = {"pay", "paisa", "paytm", "bank",
        "upi", "bhim", "wallet", "cash", "yono", "sbi", "hdfc", "kotak",
        "axis", "dreamplug", "photos", "gallery"};
    private EditText input;
    private TextView status;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        layout.setPadding(48, 48, 48, 48);
        input = new EditText(this);
        input.setHint("Try: Neutron open Instagram");
        Button button = new Button(this);
        button.setText("Run");
        status = new TextView(this);
        layout.addView(input);
        layout.addView(button);
        layout.addView(status);
        setContentView(layout);
        button.setOnClickListener(v -> handle());
    }

    private static String clean(String s) {
        return s.replaceAll("[\\s'\\u2019-]", "");
    }

    private void handle() {
        String text = input.getText().toString().toLowerCase(Locale.ROOT)
            .replaceAll("[,.!?]", " ").replaceAll("\\s+", " ").trim();
        if (!text.matches(".*\\bneutron\\b.*")) {
            status.setText("Please say \"Neutron\" first.");
            return;
        }
        String command = text
            .replaceAll("\\b(wake up|hello|hey|neutron|please|jago|utho)\\b", " ")
            .replaceAll("\\s+", " ").trim();
        if (command.isEmpty()) { status.setText("Yes sir, I am listening."); return; }

        String name;
        if (command.startsWith("open ")) name = command.substring(5);
        else if (command.endsWith(" kholo")) name = command.substring(0, command.length() - 6);
        else { status.setText("Sorry sir, I cannot do that yet."); return; }
        String wanted = clean(name.replaceFirst("^the ", ""));
        if (wanted.isEmpty()) { status.setText("Sorry sir, which app?"); return; }

        PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        String foundLabel = null, foundPkg = null;
        for (ResolveInfo app : pm.queryIntentActivities(query, 0)) {
            String label = app.loadLabel(pm).toString().toLowerCase(Locale.ROOT);
            boolean exact = clean(label).equals(wanted);
            if (exact || (foundPkg == null && clean(label).contains(wanted))) {
                foundLabel = label;
                foundPkg = app.activityInfo.packageName;
                if (exact) break;
            }
        }
        if (foundPkg == null) { status.setText("Sorry sir, I cannot find " + name + "."); return; }
        for (String word : BLOCKED) {
            if ((foundLabel + " " + foundPkg).contains(word)) {
                status.setText("Sorry sir, I cannot open private or payment apps.");
                return;
            }
        }
        status.setText("Opening " + foundLabel + ", sir.");
        startActivity(pm.getLaunchIntentForPackage(foundPkg));
    }
}
