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
    // In shabdon wale apps Neutron nahi kholega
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
        input.setHint("Jaise: open Instagram");
        Button button = new Button(this);
        button.setText("Run");
        status = new TextView(this);
        layout.addView(input);
        layout.addView(button);
        layout.addView(status);
        setContentView(layout);
        button.setOnClickListener(v -> handle());
    }

    private void handle() {
        String text = input.getText().toString().toLowerCase(Locale.ROOT).trim();
        String name;
        if (text.startsWith("open ")) name = text.substring(5).trim();
        else if (text.endsWith(" kholo")) name = text.substring(0, text.length() - 6).trim();
        else { status.setText("Likho: open <app ka naam>"); return; }

        PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        String foundLabel = null, foundPkg = null;
        for (ResolveInfo app : pm.queryIntentActivities(query, 0)) {
            String label = app.loadLabel(pm).toString().toLowerCase(Locale.ROOT);
            boolean exact = label.equals(name);
            if (exact || (foundPkg == null && label.contains(name))) {
                foundLabel = label;
                foundPkg = app.activityInfo.packageName;
                if (exact) break;
            }
        }
        if (foundPkg == null) { status.setText("App nahi mila: " + name); return; }
        for (String word : BLOCKED) {
            if ((foundLabel + " " + foundPkg).contains(word)) {
                status.setText("Privacy ke liye ye app nahi kholunga.");
                return;
            }
        }
        status.setText("Khol raha hoon: " + foundLabel);
        startActivity(pm.getLaunchIntentForPackage(foundPkg));
    }
}
