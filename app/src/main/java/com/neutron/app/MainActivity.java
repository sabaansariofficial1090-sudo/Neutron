package com.neutron.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;

public class MainActivity extends Activity {
    private LinearLayout layout;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 160, 48, 48);
        button("1. Allow mic, contacts and calls", () -> requestPermissions(new String[]{
            Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE, Manifest.permission.ANSWER_PHONE_CALLS}, 1));
        button("2. Turn on Neutron in Accessibility",
            () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        EditText key = new EditText(this);
        key.setHint("Paste Groq API key");
        key.setInputType(129);
        layout.addView(key);
        button("Save API key", () -> {
            getSharedPreferences("n", MODE_PRIVATE).edit().putString("key", key.getText().toString().trim()).apply();
            key.setText("");
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
        });
        EditText input = new EditText(this);
        input.setHint("Try: Neutron open YouTube");
        layout.addView(input);
        button("Run", () -> {
            if (NeutronService.self == null)
                Toast.makeText(this, "Please complete step 2 first", Toast.LENGTH_SHORT).show();
            else NeutronService.self.run(input.getText().toString());
        });
        button("Turn Neutron ON", () -> send("wake up neutron"));
        button("Turn Neutron OFF (sleep)", () -> send("neutron go to sleep"));
        setContentView(layout);
    }

    private void send(String command) {
        if (NeutronService.self == null)
            Toast.makeText(this, "Please complete step 2 first", Toast.LENGTH_SHORT).show();
        else NeutronService.self.run(command);
    }

    private void button(String text, Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setOnClickListener(v -> action.run());
        layout.addView(b);
    }
}
