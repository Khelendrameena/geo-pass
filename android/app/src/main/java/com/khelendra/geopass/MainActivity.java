package com.khelendra.geopass;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * GeoPass — 6-character random password jo app me DIKHTA nahi hai,
 * sirf copy hota hai. Password dekhna ho to usi jagah jana padega
 * jo pehle fix ki gayi hai — fix ki gayi location ke radius (default
 * 5 m) ke andar hone par hi password khulta hai.
 */
public class MainActivity extends Activity implements LocationListener {

    private static final String PREFS = "geopass";
    private static final String LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final int REVEAL_SECONDS = 30;

    private SharedPreferences prefs;
    private LocationManager lm;
    private Location current;          // taaza GPS fix
    private boolean revealed = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable maskTask;

    private TextView passwordView, statusView, infoView;
    private Button revealBtn;
    private final List<Button> radiusBtns = new ArrayList<>();

    // ---------- lifecycle ----------

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Screenshot / screen-record / recent-apps preview me password na dikhe.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        buildUi();
        refreshPasswordView();
        refreshInfo();
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 42);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        startLocation();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (lm != null) lm.removeUpdates(this);
    }

    @SuppressWarnings("MissingPermission")
    private void startLocation() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            statusView.setText("⚠️ Location permission chahiye — bina iske jagah check nahi hogi");
            return;
        }
        try {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER))
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0.5f, this);
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER))
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1000, 0.5f, this);
            Location last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (last == null) last = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            if (last != null) onLocationChanged(last);
            else statusView.setText("📡 GPS signal dhoondh raha hoon… khule aasmaan ke neeche signal tez milega");
        } catch (Exception e) {
            statusView.setText("⚠️ Location shuru nahi ho paya: " + e.getMessage());
        }
    }

    // ---------- UI ----------

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button button(String label, int bg) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(16);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 10, 0, 0);
        b.setLayoutParams(lp);
        return b;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 56, 48, 48);
        root.setBackgroundColor(Color.rgb(11, 18, 32));

        TextView title = text("🔐 GeoPass", 28, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title);
        TextView sub = text("Password app me dikhta nahi — sirf copy hota hai.\nDekhna ho to fix ki gayi jagah par hi khulega.",
                13, Color.rgb(160, 175, 200), false);
        sub.setGravity(Gravity.CENTER);
        root.addView(sub);

        passwordView = text("— — — — — —", 40, Color.rgb(94, 234, 212), true);
        passwordView.setGravity(Gravity.CENTER);
        passwordView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        passwordView.setPadding(0, 56, 0, 8);
        root.addView(passwordView);

        statusView = text("", 15, Color.rgb(252, 211, 77), false);
        statusView.setGravity(Gravity.CENTER);
        root.addView(statusView);

        Button genBtn = button("🎲  New Password Banao (6 character)", Color.rgb(37, 99, 235));
        genBtn.setOnClickListener(v -> generatePassword());
        root.addView(genBtn);

        Button copyBtn = button("📋  Copy Karo (bina dekhe)", Color.rgb(71, 85, 105));
        copyBtn.setOnClickListener(v -> copyPassword());
        root.addView(copyBtn);

        revealBtn = button("👁  Password Dekho", Color.rgb(22, 163, 74));
        revealBtn.setOnClickListener(v -> tryReveal());
        root.addView(revealBtn);

        Button fixBtn = button("📍  Ye Jagah Fix Karo (yahi khulega)", Color.rgb(147, 51, 234));
        fixBtn.setOnClickListener(v -> fixLocation());
        root.addView(fixBtn);

        TextView rLabel = text("Kitne area me khule (radius):", 13, Color.rgb(160, 175, 200), false);
        rLabel.setPadding(0, 36, 0, 0);
        root.addView(rLabel);
        LinearLayout rRow = new LinearLayout(this);
        rRow.setOrientation(LinearLayout.HORIZONTAL);
        int[] radii = {5, 10, 25, 50};
        for (int r : radii) {
            Button rb = new Button(this);
            rb.setText(r + " m");
            rb.setTextSize(14);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(4, 6, 4, 0);
            rb.setLayoutParams(lp);
            rb.setOnClickListener(v -> {
                prefs.edit().putInt("radius_m", r).apply();
                paintRadiusBtns();
                refreshInfo();
            });
            radiusBtns.add(rb);
            rRow.addView(rb);
        }
        root.addView(rRow);
        paintRadiusBtns();

        infoView = text("", 12.5f, Color.rgb(130, 145, 170), false);
        infoView.setPadding(0, 36, 0, 0);
        root.addView(infoView);

        setContentView(root);
    }

    private void paintRadiusBtns() {
        int sel = prefs.getInt("radius_m", 5);
        int[] radii = {5, 10, 25, 50};
        for (int i = 0; i < radiusBtns.size(); i++) {
            radiusBtns.get(i).setBackgroundColor(
                    radii[i] == sel ? Color.rgb(37, 99, 235) : Color.rgb(51, 65, 85));
            radiusBtns.get(i).setTextColor(Color.WHITE);
        }
    }

    // ---------- password ----------

    private String getPassword() {
        return prefs.getString("password", null);
    }

    private void generatePassword() {
        SecureRandom rnd = new SecureRandom();
        List<Character> chars = new ArrayList<>();
        for (int i = 0; i < 3; i++) chars.add(LETTERS.charAt(rnd.nextInt(LETTERS.length())));
        for (int i = 0; i < 2; i++) chars.add(DIGITS.charAt(rnd.nextInt(DIGITS.length())));
        String all = LETTERS + DIGITS;
        chars.add(all.charAt(rnd.nextInt(all.length())));
        Collections.shuffle(chars, rnd);
        StringBuilder sb = new StringBuilder();
        for (char c : chars) sb.append(c);
        prefs.edit().putString("password", sb.toString()).apply();
        maskPassword();
        refreshPasswordView();
        refreshInfo();
        Toast.makeText(this, "Naya password ban gaya — chhupa hua hai, sirf copy hoga", Toast.LENGTH_SHORT).show();
    }

    private void copyPassword() {
        String pw = getPassword();
        if (pw == null) {
            Toast.makeText(this, "Pehle password banao", Toast.LENGTH_SHORT).show();
            return;
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("password", pw);
        // Android 13+ ke copy-popup me bhi password NA dikhe — sensitive flag.
        PersistableBundle extras = new PersistableBundle();
        extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
        clip.getDescription().setExtras(extras);
        cm.setPrimaryClip(clip);
        Toast.makeText(this, "📋 Copy ho gaya (dikhaya nahi gaya)", Toast.LENGTH_SHORT).show();
    }

    private void refreshPasswordView() {
        if (revealed && getPassword() != null) {
            passwordView.setText(getPassword());
        } else {
            passwordView.setText(getPassword() == null ? "— — — — — —" : "••••••");
        }
    }

    private void maskPassword() {
        revealed = false;
        if (maskTask != null) handler.removeCallbacks(maskTask);
        refreshPasswordView();
    }

    // ---------- location / reveal ----------

    private boolean hasFix() {
        return prefs.contains("fix_lat");
    }

    private double distanceToFix() {
        if (!hasFix() || current == null) return -1;
        float[] res = new float[1];
        Location.distanceBetween(
                (double) prefs.getFloat("fix_lat", 0), (double) prefs.getFloat("fix_lng", 0),
                current.getLatitude(), current.getLongitude(), res);
        return res[0];
    }

    private void fixLocation() {
        if (current == null) {
            Toast.makeText(this, "GPS fix ka wait karo — neeche status me signal dikhe to phir dabao", Toast.LENGTH_LONG).show();
            return;
        }
        prefs.edit()
                .putFloat("fix_lat", (float) current.getLatitude())
                .putFloat("fix_lng", (float) current.getLongitude())
                .apply();
        Toast.makeText(this, "📍 Jagah fix ho gayi — password sirf yahi khulega", Toast.LENGTH_SHORT).show();
        refreshInfo();
    }

    private void tryReveal() {
        if (getPassword() == null) {
            Toast.makeText(this, "Pehle password banao", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!hasFix()) {
            Toast.makeText(this, "Pehle wo jagah fix karo jahan password khule", Toast.LENGTH_LONG).show();
            return;
        }
        if (current == null) {
            Toast.makeText(this, "GPS fix ka wait karo…", Toast.LENGTH_SHORT).show();
            return;
        }
        double d = distanceToFix();
        int radius = prefs.getInt("radius_m", 5);
        if (d >= 0 && d <= radius) {
            revealed = true;
            refreshPasswordView();
            statusView.setText("🔓 Khul gaya — " + REVEAL_SECONDS + " second me phir chhup jayega");
            if (maskTask != null) handler.removeCallbacks(maskTask);
            maskTask = () -> {
                maskPassword();
                statusView.setText("🔒 Password phir chhup gaya");
            };
            handler.postDelayed(maskTask, REVEAL_SECONDS * 1000L);
        } else {
            Toast.makeText(this, "❌ Abhi " + Math.round(d) + " m door ho — "
                    + radius + " m ke andar aao tab khulega", Toast.LENGTH_LONG).show();
        }
    }

    private void refreshInfo() {
        StringBuilder sb = new StringBuilder();
        sb.append(getPassword() == null ? "Password: abhi bana nahi hai" : "Password: bana hua hai (chhupa hai)");
        if (hasFix()) {
            sb.append(String.format("\nFix jagah: %.5f, %.5f  •  Radius: %d m",
                    (double) prefs.getFloat("fix_lat", 0), (double) prefs.getFloat("fix_lng", 0),
                    prefs.getInt("radius_m", 5)));
        } else {
            sb.append("\nFix jagah: abhi set nahi hai — jis jagah kholna hai wahan khade hokar 📍 dabao");
        }
        infoView.setText(sb.toString());
    }

    // ---------- LocationListener ----------

    @Override
    public void onLocationChanged(Location loc) {
        if (loc == null) return;
        if (current == null || loc.getAccuracy() <= current.getAccuracy()
                || loc.getTime() > current.getTime()) {
            current = loc;
        }
        if (hasFix()) {
            double d = distanceToFix();
            int radius = prefs.getInt("radius_m", 5);
            if (revealed && d > radius) {  // jagah se bahar gaye to turant chhupao
                maskPassword();
                statusView.setText("🔒 Jagah se bahar nikal gaye — password chhup gaya");
                return;
            }
            if (!revealed) {
                statusView.setText(String.format(
                        "📍 Fix jagah se doori: %.0f m  (radius %d m)  •  GPS accuracy: ±%.0f m%s",
                        d, radius, (double) current.getAccuracy(),
                        d <= radius ? "  —  andar ho, 👁 dabao!" : ""));
            }
        } else if (!revealed) {
            statusView.setText(String.format("📡 GPS mil gaya (accuracy ±%.0f m) — ab 📍 se jagah fix kar sakte ho",
                    (double) current.getAccuracy()));
        }
    }

    @Override public void onStatusChanged(String provider, int status, Bundle extras) { }
    @Override public void onProviderEnabled(String provider) { }
    @Override public void onProviderDisabled(String provider) { }
}
