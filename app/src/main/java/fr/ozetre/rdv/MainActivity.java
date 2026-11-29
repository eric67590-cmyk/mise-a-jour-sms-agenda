package fr.ozetre.rdv;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;
import java.util.UUID;

public class MainActivity extends Activity {
    private static final int REQ_PERMS = 10;
    private static final int REQ_IMPORT = 20;
    private static final int REQ_PICK_CONTACT = 40;
    private static final int REQ_EXPORT = 50;
    private static final int REQ_PICK_GROUP = 60;
    private static final int REQ_PICK_PHOTO = 70;
    private static final int REQ_CONTACTS_PERM = 80;
    private static final int REQ_CONTACTS_PICK = 90;
    private static final int REQ_PICK_LOGO = 100;
    private static final int REQ_PDF = 110;
    private static final int REQ_SYNC = 120;
    private static final int REQ_PICK_PHOTO_SINGLE = 130;
    private LinearLayout root, content, tabs;
    private final java.util.LinkedHashMap<String, Button> tabButtons = new java.util.LinkedHashMap<>();
    private int cPrimary, cLight, cPage;
    private static final int[][] THEMES = {
        {0xFF35688C, 0xFFE6EEF6, 0xFFF2F6FA},
        {0xFF315B55, 0xFFE9F1ED, 0xFFF4F7F5},
        {0xFF6A5A8C, 0xFFEEEAF6, 0xFFF6F4FA},
        {0xFFB06A4F, 0xFFF6EAE4, 0xFFFAF5F2},
        {0xFF4A5568, 0xFFECEEF2, 0xFFF5F6F8},
        {0xFFCE7E57, 0xFFFBEEE6, 0xFFFEF9F5},
        {0xFFB76E79, 0xFFF7EAEC, 0xFFFDF7F8},
        {0xFF2E7D6B, 0xFFE2F1EC, 0xFFF2F9F6},
        {0xFF4C5BA0, 0xFFE8EAF6, 0xFFF4F5FB},
        {0xFF149B91, 0xFFDFF3F0, 0xFFF2FAF8}
    };
    private String currentTab = "Accueil";
    private String addDate = "", addTime = "10:00", addEndTime = "11:00", addPrestation = "";
    private int addRemDays, addRemHour, addDurMin = 60;
    private static final int[] DUR_MIN = {15, 30, 45, 60, 75, 90, 105, 120, 135, 150};
    private static final int[] PRESTA_COLORS = {0xFF2E7D6B, 0xFF4C5BA0, 0xFFB76E79, 0xFFCE7E57, 0xFF6D9E3F, 0xFF9B59B6, 0xFFE0A526, 0xFF5D6D7E};
    private EditText addLast, addFirst, addPhone;
    private EditText smsFirst, smsLast, smsPhone, smsBody;
    private String sfDraftFirst, sfDraftLast, sfDraftPhone, sfDraftBody;
    private String smsDate = "", smsTime = "10:00";
    private boolean pickingForSms = false;
    private final ArrayList<String[]> groupRecipients = new ArrayList<>();
    private String groupMessage = "";
    private boolean groupGreeting = true;
    private EditText groupMsgField;
    private Uri groupPhoto;
    private String groupPhotoPath;
    private Uri singlePhoto;
    private String singlePhotoPath;
    private final ArrayList<String[]> allContacts = new ArrayList<>();
    private Calendar calCursor;
    private String calSelectedDay = "";
    private String calView = "month";
    private String calWeekAnchor = "";
    private String prefillLast, prefillFirst, prefillPhone;
    private JSONObject currentClient;
    private ArrayList<JSONObject> pdfAppts;
    private String pdfTitle = "";
    private boolean agendaShowPast = false;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        applyTheme();
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(cPage);
        String cnH = Store.companyName(this); TextView brand = text(cnH.isEmpty() ? "MON AGENDA PRO" : cnH.toUpperCase(Locale.ROOT), 13, 0xFFC2912F); brand.setPadding(dp(20), dp(18), dp(20), dp(4)); root.addView(brand);
        TextView title = text("Rendez-vous, rappels & agenda", 22, 0xFF24312F); title.setPadding(dp(20), 0, dp(20), dp(12)); root.addView(title);
        ScrollView scroll = new ScrollView(this); content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL); content.setPadding(dp(16), dp(4), dp(16), dp(24)); scroll.addView(content); root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        tabs = new LinearLayout(this); tabs.setBackgroundColor(0xFFFFFFFF); tabs.setPadding(dp(2), dp(6), dp(2), dp(6)); root.addView(tabs);
        setContentView(root);
        root.setOnApplyWindowInsetsListener((v, insets) -> { int l, t, r, bo; if (Build.VERSION.SDK_INT >= 30) { android.graphics.Insets bi = insets.getInsets(android.view.WindowInsets.Type.systemBars()); l = bi.left; t = bi.top; r = bi.right; bo = bi.bottom; } else { l = insets.getSystemWindowInsetLeft(); t = insets.getSystemWindowInsetTop(); r = insets.getSystemWindowInsetRight(); bo = insets.getSystemWindowInsetBottom(); } v.setPadding(l, t, r, bo); return insets; });
        addTab("Accueil"); addTab("RDV"); addTab("SMS"); addTab("Agenda"); addTab("Calendrier"); addTab("Clients"); addTab("Réglages");
        autoBackupIfDue();
        licenseGate();
    }
    // ---------------- Licence / abonnement ----------------
    private static final String DB_URL = "https://sms-et-agenda-default-rtdb.europe-west1.firebasedatabase.app";
    private static final String MASTER_KEY = "OZ-ADMIN-GRATHWOHL";
    private interface LicCb { void onResult(boolean valid, String msg); }
    private void afterLicenseOk() {
        tabs.setVisibility(View.VISIBLE);
        if (Store.lockEnabled(this) && !Store.lockPin(this).isEmpty()) showLockScreen();
        else { requestPerms(); showHome(); }
        checkUpdate();
    }
    private int currentVersionCode() { try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode; } catch (Exception e) { return 0; } }
    private void checkUpdate() {
        final int cur = currentVersionCode();
        new Thread(() -> {
            try {
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(DB_URL + "/appinfo.json").openConnection();
                c.setConnectTimeout(8000); c.setReadTimeout(8000);
                int code = c.getResponseCode();
                java.io.InputStream in = code == 200 ? c.getInputStream() : null;
                StringBuilder sb = new StringBuilder();
                if (in != null) { byte[] b = new byte[2048]; int r; while ((r = in.read(b)) > 0) sb.append(new String(b, 0, r, "UTF-8")); in.close(); }
                c.disconnect();
                String body = sb.toString().trim();
                if (code == 200 && body.startsWith("{")) {
                    org.json.JSONObject o = new org.json.JSONObject(body);
                    Store.setUpdate(this, o.optInt("versionCode", 0), o.optString("versionName", ""), o.optString("url", ""), o.optString("note", ""));
                    if (o.optInt("versionCode", 0) > cur && !o.optString("url", "").isEmpty()) runOnUiThread(() -> { if ("Accueil".equals(currentTab)) showHome(); });
                }
            } catch (Exception e) { /* ignore */ }
        }).start();
    }
    private boolean licCacheValid() {
        if (!Store.licActive(this)) return false;
        String e = Store.licExpiry(this); if (e.isEmpty()) return true;
        return e.compareTo(todayYmd()) >= 0;
    }
    private void licenseGate() {
        String key = Store.licKey(this);
        if (key.isEmpty()) { showLicenseScreen(null); return; }
        if (key.equalsIgnoreCase(MASTER_KEY)) { afterLicenseOk(); return; }
        final boolean cacheOk = licCacheValid();
        if (cacheOk) afterLicenseOk(); else showVerifying();
        verifyOnline(key, (valid, msg) -> { if (valid) { if (!cacheOk) afterLicenseOk(); } else showBlocked(msg); });
    }
    private void verifyOnline(final String key, final LicCb cb) {
        final String today = todayYmd();
        new Thread(() -> {
            boolean valid; String msg = "";
            try {
                java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(DB_URL + "/licenses/" + java.net.URLEncoder.encode(key, "UTF-8") + ".json").openConnection();
                c.setConnectTimeout(8000); c.setReadTimeout(8000);
                int code = c.getResponseCode();
                java.io.InputStream in = code == 200 ? c.getInputStream() : c.getErrorStream();
                StringBuilder sb = new StringBuilder();
                if (in != null) { byte[] b = new byte[2048]; int r; while ((r = in.read(b)) > 0) sb.append(new String(b, 0, r, "UTF-8")); in.close(); }
                c.disconnect();
                String body = sb.toString().trim();
                if (code == 200 && body.startsWith("{")) {
                    org.json.JSONObject o = new org.json.JSONObject(body);
                    boolean active = o.optBoolean("active", false);
                    String expiry = o.optString("expiry", ""); String name = o.optString("name", "");
                    Store.setLic(this, active, expiry, name, System.currentTimeMillis());
                    String dev = o.optString("device", ""); String myDev = deviceId();
                    if (!dev.isEmpty() && !myDev.isEmpty() && !dev.equals(myDev)) {
                        valid = false; msg = "Cette clé est déjà utilisée sur un autre téléphone. Contactez Éric Grathwohl pour la libérer.";
                    } else {
                        if (dev.isEmpty() && !myDev.isEmpty()) claimDevice(key, myDev);
                        valid = active && (expiry.isEmpty() || expiry.compareTo(today) >= 0);
                        if (!valid) msg = !active ? "Votre abonnement est désactivé." : "Votre abonnement a expiré le " + Store.fmtDate(expiry) + ".";
                    }
                } else {
                    valid = false; msg = "Clé de licence inconnue. Vérifiez la clé saisie.";
                }
            } catch (Exception e) {
                valid = licCacheValid();
                msg = valid ? "" : "Pas de connexion internet : impossible de vérifier l'abonnement. Réessayez connecté.";
            }
            final boolean fv = valid; final String fm = msg;
            runOnUiThread(() -> cb.onResult(fv, fm));
        }).start();
    }
    private String deviceId() {
        try { String a = android.provider.Settings.Secure.getString(getContentResolver(), android.provider.Settings.Secure.ANDROID_ID); return a == null ? "" : a; } catch (Exception e) { return ""; }
    }
    private void claimDevice(String key, String dev) {
        try {
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(DB_URL + "/licenses/" + java.net.URLEncoder.encode(key, "UTF-8") + "/device.json").openConnection();
            c.setRequestMethod("PUT"); c.setDoOutput(true); c.setConnectTimeout(8000); c.setReadTimeout(8000);
            java.io.OutputStream os = c.getOutputStream(); os.write(("\"" + dev + "\"").getBytes("UTF-8")); os.close();
            c.getResponseCode(); c.disconnect();
        } catch (Exception e) { /* best effort */ }
    }
    private void showVerifying() {
        tabs.setVisibility(View.GONE); content.removeAllViews();
        heading("Vérification de l'abonnement…");
        paragraph("Merci de patienter un instant.");
    }
    private void showLicenseScreen(String error) {
        tabs.setVisibility(View.GONE); content.removeAllViews();
        heading("🔑 Activation de l'application");
        paragraph("Entrez la clé de licence qui vous a été fournie pour activer l'abonnement.");
        final EditText k = new EditText(this); k.setHint("Clé (ex. OZ-XXXX-XXXX)"); k.setText(Store.licKey(this)); k.setTextColor(0xFF24312F); k.setBackground(roundedBorder(0xFFFFFFFF, 0xFFD6DEE6, dp(12), dp(1))); k.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.setMargins(0, dp(8), 0, dp(8)); content.addView(k, lp);
        if (error != null && !error.isEmpty()) { TextView er = text("⚠️ " + error, 13, 0xFFC0564B); er.setPadding(dp(4), 0, dp(4), dp(8)); content.addView(er); }
        action("Activer", () -> {
            String key = k.getText().toString().trim();
            if (key.isEmpty()) { Toast.makeText(this, "Entrez une clé.", Toast.LENGTH_SHORT).show(); return; }
            Store.setLicKey(this, key);
            if (key.equalsIgnoreCase(MASTER_KEY)) { afterLicenseOk(); return; }
            showVerifying();
            verifyOnline(key, (valid, msg) -> { if (valid) afterLicenseOk(); else showLicenseScreen(msg == null || msg.isEmpty() ? "Clé invalide." : msg); });
        });
        paragraph("Pas encore de clé ? Contactez Éric Grathwohl pour vous abonner.");
    }
    private void showBlocked(String msg) {
        tabs.setVisibility(View.GONE); content.removeAllViews();
        heading("⛔ Abonnement à renouveler");
        paragraph(msg == null || msg.isEmpty() ? "Votre abonnement n'est pas actif." : msg);
        paragraph("Vos données sont conservées. Dès que votre abonnement est réactivé, l'application se débloque automatiquement.");
        TextView kk = text("Votre clé : " + Store.licKey(this), 13, 0xFF687673); kk.setPadding(dp(4), dp(4), dp(4), dp(8)); content.addView(kk);
        action("Réessayer", () -> { showVerifying(); verifyOnline(Store.licKey(this), (valid, m) -> { if (valid) afterLicenseOk(); else showBlocked(m); }); });
        secondary("Changer de clé", () -> showLicenseScreen(null));
        paragraph("Pour renouveler votre abonnement, contactez Éric Grathwohl.");
    }
    private void showLockScreen() {
        tabs.setVisibility(View.GONE);
        content.removeAllViews();
        heading("🔒 Application verrouillée");
        paragraph("Entrez votre code PIN pour accéder à vos rendez-vous et à vos clients.");
        final EditText pin = new EditText(this); pin.setHint("Code PIN"); pin.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD); pin.setTextColor(0xFF24312F); pin.setBackground(roundedBorder(0xFFFFFFFF, 0xFFD6DEE6, dp(12), dp(1))); pin.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2); pp.setMargins(0, dp(8), 0, dp(8)); content.addView(pin, pp);
        action("Déverrouiller", () -> { if (pin.getText().toString().equals(Store.lockPin(this))) unlockApp(); else Toast.makeText(this, "Code incorrect.", Toast.LENGTH_SHORT).show(); });
        if (Store.lockBio(this)) { secondary("👆 Déverrouiller par empreinte", this::promptBiometric); promptBiometric(); }
    }
    private void unlockApp() { tabs.setVisibility(View.VISIBLE); requestPerms(); showHome(); }
    private void promptBiometric() {
        if (Build.VERSION.SDK_INT < 28) { Toast.makeText(this, "Empreinte non disponible sur cette version d'Android.", Toast.LENGTH_SHORT).show(); return; }
        try {
            android.hardware.biometrics.BiometricPrompt bp = new android.hardware.biometrics.BiometricPrompt.Builder(this)
                    .setTitle("Déverrouiller Oz-Être RDV")
                    .setDescription("Confirmez votre identité")
                    .setNegativeButton("Utiliser le code", getMainExecutor(), (d, w) -> { })
                    .build();
            bp.authenticate(new android.os.CancellationSignal(), getMainExecutor(), new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                @Override public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult r) { runOnUiThread(() -> unlockApp()); }
            });
        } catch (Exception e) { /* repli sur le code PIN */ }
    }
    private void askNewPin(final Switch lockSwitch) {
        final EditText e = new EditText(this); e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD); e.setHint("Code PIN (4 à 8 chiffres)");
        LinearLayout w = new LinearLayout(this); w.setPadding(dp(20), dp(8), dp(20), 0); w.addView(e);
        new AlertDialog.Builder(this).setTitle("Définir le code PIN").setView(w)
                .setNegativeButton("Annuler", (d, ww) -> { if (lockSwitch != null) lockSwitch.setChecked(Store.lockEnabled(this)); })
                .setPositiveButton("Valider", (d, ww) -> {
                    String p = e.getText().toString().trim();
                    if (p.length() < 4) { Toast.makeText(this, "Au moins 4 chiffres.", Toast.LENGTH_LONG).show(); if (lockSwitch != null) lockSwitch.setChecked(Store.lockEnabled(this)); return; }
                    Store.setLockPin(this, p); Store.setLockEnabled(this, true);
                    Toast.makeText(this, "Verrouillage activé.", Toast.LENGTH_SHORT).show();
                    showSettings();
                }).show();
    }

    private void applyTheme() { int p = Store.themePreset(this); if (p < 0 || p >= THEMES.length) p = 0; cPrimary = THEMES[p][0]; cLight = THEMES[p][1]; cPage = THEMES[p][2]; }
    private GradientDrawable roundedBg(int color, int radius) { GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(radius); return g; }
    private GradientDrawable roundedBorder(int fill, int stroke, int radius, int sw) { GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(radius); g.setStroke(sw, stroke); return g; }
    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }
    private TextView text(String s, int size, int color) { TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); return t; }
    private void heading(String s) { TextView t = text(s, 18, 0xFF24312F); t.setPadding(dp(4), dp(14), dp(4), dp(8)); content.addView(t); }
    private void paragraph(String s) { TextView t = text(s, 14, 0xFF687673); t.setPadding(dp(4), 0, dp(4), dp(10)); content.addView(t); }
    private Button action(String label, Runnable run) {
        Button b = new Button(this); b.setText(label); b.setAllCaps(false); b.setTextSize(15); b.setTextColor(0xFFFFFFFF);
        b.setBackground(roundedBg(cPrimary, dp(16)));
        b.setMaxLines(2); b.setGravity(Gravity.CENTER); b.setPadding(dp(12), dp(6), dp(12), dp(6)); b.setMinHeight(dp(50)); b.setMinimumHeight(dp(50));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(0, dp(5), 0, dp(5)); content.addView(b, p);
        b.setOnClickListener(v -> run.run()); return b;
    }
    private Button secondary(String label, Runnable run) {
        Button b = new Button(this); b.setText(label); b.setAllCaps(false); b.setTextSize(14); b.setTextColor(cPrimary);
        b.setBackground(roundedBg(cLight, dp(16)));
        b.setMaxLines(2); b.setGravity(Gravity.CENTER); b.setPadding(dp(12), dp(6), dp(12), dp(6)); b.setMinHeight(dp(46)); b.setMinimumHeight(dp(46));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(0, dp(4), 0, dp(4)); content.addView(b, p);
        b.setOnClickListener(v -> run.run()); return b;
    }
    private EditText field(String hint) { EditText e = new EditText(this); e.setHint(hint); e.setTextColor(0xFF24312F); e.setBackground(roundedBorder(0xFFFFFFFF, 0xFFD6DEE6, dp(12), dp(1))); e.setPadding(dp(14), dp(12), dp(14), dp(12)); LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2); fp.setMargins(0, dp(4), 0, dp(4)); content.addView(e, fp); return e; }
    // Bouton « événement perso » en orange, pour le distinguer du bouton « rendez-vous » (couleur du thème).
    private Button persoButton(Runnable run) {
        Button b = secondary("➕ Ajouter un événement perso", run);
        GradientDrawable g = new GradientDrawable(); g.setColor(0xFFCE7E57); g.setCornerRadius(dp(16)); b.setBackground(g);
        b.setTextColor(0xFFFFFFFF);
        return b;
    }

    private void setTab(String name) { currentTab = name; content.removeAllViews(); refreshTabHighlight(); }
    private void refreshTabHighlight() {
        for (java.util.Map.Entry<String, Button> en : tabButtons.entrySet()) {
            boolean active = en.getKey().equals(currentTab);
            Button b = en.getValue();
            b.setTextColor(active ? cPrimary : 0xFF9AA7A3);
            b.setTypeface(null, active ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            b.setBackground(active ? roundedBg(cLight, dp(10)) : null);
        }
    }
    private void addTab(String name) {
        Button b = new Button(this); b.setText(name); b.setAllCaps(false); b.setTextColor(cPrimary);
        b.setBackgroundColor(0xFFFFFFFF); b.setPadding(dp(1), 0, dp(1), 0); b.setMaxLines(1); b.setGravity(Gravity.CENTER);
        try { b.setAutoSizeTextTypeUniformWithConfiguration(7, 11, 1, android.util.TypedValue.COMPLEX_UNIT_SP); } catch (Exception e) { b.setTextSize(9); }
        tabs.addView(b, new LinearLayout.LayoutParams(0, dp(46), 1));
        tabButtons.put(name, b);
        b.setOnClickListener(v -> {
            currentTab = name;
            if (name.equals("Accueil")) showHome();
            else if (name.equals("RDV")) showAdd();
            else if (name.equals("SMS")) showSmsFree();
            else if (name.equals("Agenda")) showAgenda();
            else if (name.equals("Calendrier")) showCalendar();
            else if (name.equals("Clients")) showClients();
            else if (name.equals("Réglages")) showSettings();
        });
    }

    private boolean hasSms() { return checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED; }

    private void requestPerms() {
        ArrayList<String> need = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.SEND_SMS);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.POST_NOTIFICATIONS);
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), REQ_PERMS);
    }
    @Override public void onRequestPermissionsResult(int req, String[] p, int[] r) {
        super.onRequestPermissionsResult(req, p, r);
        if (req == REQ_CONTACTS_PERM) { if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) { loadAllContacts(); showGroupPicker(); } else Toast.makeText(this, "Accès aux contacts refusé. Autorisez l'accès aux contacts pour la recherche.", Toast.LENGTH_LONG).show(); return; }
        if (req == REQ_CONTACTS_PICK) { if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) showContactChooser(); else Toast.makeText(this, "Accès aux contacts refusé.", Toast.LENGTH_LONG).show(); return; }
        if (req == REQ_SYNC) { if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) syncContacts(); else Toast.makeText(this, "Accès aux contacts refusé.", Toast.LENGTH_LONG).show(); return; }
        if (currentTab.equals("Accueil")) showHome();
    }

    private boolean sendSmsNow(String phone, String body, String name, String type) {
        if (!hasSms()) { Toast.makeText(this, "Autorisez d'abord l'envoi de SMS (onglet Réglages).", Toast.LENGTH_LONG).show(); requestPerms(); return false; }
        try { Store.sendSms(this, phone, body, name, type); return true; }
        catch (Exception e) { Toast.makeText(this, "Échec de l'envoi : " + e.getMessage(), Toast.LENGTH_LONG).show(); return false; }
    }

    // ---------------- Accueil ----------------
    private void showHome() {
        setTab("Accueil");
        java.io.File lf = logoFile();
        String cn = Store.companyName(this);
        if (lf.exists() || !cn.isEmpty()) {
            LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setGravity(Gravity.CENTER_HORIZONTAL); box.setPadding(dp(4), dp(10), dp(4), dp(6));
            if (lf.exists()) {
                android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeFile(lf.getAbsolutePath());
                if (bmp != null) { ImageView iv = new ImageView(this); iv.setImageBitmap(bmp); iv.setAdjustViewBounds(true); LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-2, dp(110)); ip.setMargins(0, 0, 0, dp(8)); box.addView(iv, ip); }
            }
            if (!cn.isEmpty()) { TextView t = text(cn, 21, cPrimary); t.setGravity(Gravity.CENTER); box.addView(t); }
            content.addView(box, new LinearLayout.LayoutParams(-1, -2));
        }
        if (Store.updVer(this) > currentVersionCode() && !Store.updUrl(this).isEmpty()) {
            LinearLayout up = new LinearLayout(this); up.setOrientation(LinearLayout.VERTICAL); up.setBackground(roundedBorder(0xFFFFF6E0, 0xFFC2912F, dp(14), dp(2))); up.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(-1, -2); ulp.setMargins(0, dp(6), 0, dp(8)); content.addView(up, ulp);
            TextView ut = text("⬆️ Mise à jour disponible" + (Store.updName(this).isEmpty() ? "" : " (" + Store.updName(this) + ")"), 15, 0xFFB07A1E); ut.setTypeface(null, android.graphics.Typeface.BOLD); up.addView(ut);
            if (!Store.updNote(this).isEmpty()) up.addView(text(Store.updNote(this), 13, 0xFF687673));
            Button ub = new Button(this); ub.setText("Télécharger la mise à jour"); ub.setAllCaps(false); ub.setTextColor(0xFFFFFFFF); ub.setBackground(roundedBg(0xFFB07A1E, dp(12)));
            ub.setOnClickListener(v -> { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Store.updUrl(this)))); } catch (Exception e) { Toast.makeText(this, "Lien de mise à jour invalide.", Toast.LENGTH_SHORT).show(); } });
            LinearLayout.LayoutParams ublp = new LinearLayout.LayoutParams(-1, dp(46)); ublp.setMargins(0, dp(8), 0, 0); up.addView(ub, ublp);
        }
        heading("Aujourd'hui");
        String today = String.format(Locale.FRANCE, "%1$tY-%1$tm-%1$td", Calendar.getInstance());
        JSONArray ap = Store.appts(this);
        int pending = 0, weekCount = 0;
        ArrayList<JSONObject> todayL = new ArrayList<>();
        final ArrayList<JSONObject> upcoming = new ArrayList<>();
        Calendar mc = Calendar.getInstance(); int wdow = (mc.get(Calendar.DAY_OF_WEEK) + 5) % 7; mc.add(Calendar.DAY_OF_MONTH, -wdow);
        String monday = ymdOf(mc); Calendar sc = (Calendar) mc.clone(); sc.add(Calendar.DAY_OF_MONTH, 6); String sunday = ymdOf(sc);
        for (int i = 0; i < ap.length(); i++) {
            JSONObject a = ap.optJSONObject(i); if (a == null) continue;
            String st = a.optString("status", "active");
            if (st.equals("cancelled") || st.equals("completed")) continue;
            String d = a.optString("date");
            if (d.equals(today)) todayL.add(a);
            if (d.compareTo(monday) >= 0 && d.compareTo(sunday) <= 0) weekCount++;
            if (!a.optBoolean("perso") && d.compareTo(today) > 0) upcoming.add(a);
            if (Store.apptTime(a) > System.currentTimeMillis() && !a.optBoolean("reminderSent")) pending++;
        }
        todayL.sort((x, y) -> x.optString("time").compareTo(y.optString("time")));
        if (todayL.isEmpty()) paragraph("Aucun rendez-vous aujourd'hui.");
        else for (JSONObject a : todayL) {
            LinearLayout rc = new LinearLayout(this); rc.setOrientation(LinearLayout.HORIZONTAL); rc.setGravity(Gravity.CENTER_VERTICAL);
            rc.setBackground(roundedBorder(cLight, 0xFFC2912F, dp(14), dp(2))); rc.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2); rp.setMargins(0, dp(4), 0, dp(4)); content.addView(rc, rp);
            TextView tt = text(a.optString("time"), 20, 0xFFB07A1E); tt.setTypeface(null, android.graphics.Typeface.BOLD); rc.addView(tt);
            rc.addView(text("   " + (a.optString("first") + " " + a.optString("last")).trim(), 17, 0xFF24312F));
        }
        paragraph(pending + " rappel(s) programmé(s) à venir.");

        LinearLayout stats = new LinearLayout(this); stats.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2); slp.setMargins(0, dp(6), 0, dp(2)); content.addView(stats, slp);
        stats.addView(statTile("RDV aujourd'hui", String.valueOf(todayL.size())));
        stats.addView(statTile("RDV cette semaine", String.valueOf(weekCount)));
        if (!upcoming.isEmpty()) {
            upcoming.sort((x, y) -> (x.optString("date") + x.optString("time")).compareTo(y.optString("date") + y.optString("time")));
            heading("Prochaines séances");
            int shown = 0;
            for (JSONObject a : upcoming) {
                if (shown++ >= 3) break;
                TextView t = text("• " + Store.fmtDate(a.optString("date")) + " à " + a.optString("time") + " — " + (a.optString("first") + " " + a.optString("last")).trim(), 14, 0xFF445B55);
                t.setPadding(dp(6), dp(2), dp(4), dp(2)); content.addView(t);
            }
        }

        if (!hasSms()) {
            paragraph("⚠️ L'envoi de SMS n'est pas encore autorisé. Sans cette autorisation, l'app ne peut rien envoyer.");
            action("Autoriser l'envoi de SMS", this::requestPerms);
        } else {
            paragraph("✅ Envoi de SMS autorisé.");
        }
        action("Nouveau rendez-vous", this::showAdd);
        persoButton(() -> showAddPerso(todayYmd()));
        secondary("Voir l'agenda", this::showAgenda);
        secondary("📅 Voir le calendrier", this::showCalendar);
        secondary("Réglages des rappels", this::showSettings);
        secondary("📒 Journal des SMS envoyés", this::showSentLog);
        secondary("📊 Chiffre d'affaires & statistiques", this::showStats);
        secondary("📖 Mode d'emploi", this::showHelp);
        TextView v = text("Version " + ver(), 12, 0xFF9AA8A3); v.setPadding(dp(4), dp(18), dp(4), dp(4)); content.addView(v);
    }
    private String ver() { try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return "?"; } }
    private void showSentLog() {
        setTab("Accueil");
        heading("Journal des SMS envoyés");
        secondary("← Retour à l'accueil", this::showHome);
        secondary("⏳ Voir les SMS en attente (programmés)", this::showPendingSms);
        secondary("🧹 Effacer le journal avant une date…", this::purgeLog);
        paragraph("Les SMS envoyés par l'application n'apparaissent pas dans Google Messages (l'app les envoie directement), mais ils sont bien reçus. ✅ = parti, ❌ = échec, 📨 = affiche envoyée via Messages.");
        JSONArray log = Store.sentLog(this);
        if (log.length() == 0) { paragraph("Aucun SMS envoyé pour le moment."); return; }
        for (int i = log.length() - 1; i >= 0; i--) {
            JSONObject e = log.optJSONObject(i); if (e == null) continue;
            LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setBackground(roundedBg(0xFFFFFFFF, dp(16))); card.setElevation(dp(1)); card.setPadding(dp(12), dp(8), dp(12), dp(8));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.setMargins(0, dp(3), 0, dp(3)); content.addView(card, cp);
            String stt = e.optString("status"); String icon = "fail".equals(stt) ? "❌ Échec" : "sent".equals(stt) ? "✅ Envoyé" : "pending".equals(stt) ? "⏳ En cours" : "mms".equals(stt) ? "📨 Affiche envoyée" : "•";
            card.addView(text(icon + " · " + e.optString("when") + " · " + e.optString("type"), 12, "fail".equals(stt) ? 0xFF963C32 : 0xFF687673));
            card.addView(text((e.optString("name") + " · " + e.optString("phone")).trim(), 14, 0xFF24312F));
            String bdy = e.optString("body"); if (!bdy.isEmpty()) { TextView bt = text("« " + bdy + " »", 12, 0xFF445B55); bt.setPadding(0, dp(2), 0, 0); card.addView(bt); }
            String img = e.optString("image");
            if (!img.isEmpty() && new java.io.File(img).exists()) {
                android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeFile(img);
                if (bmp != null) { ImageView iv = new ImageView(this); iv.setImageBitmap(bmp); iv.setAdjustViewBounds(true); iv.setScaleType(ImageView.ScaleType.FIT_START); LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-2, dp(140)); ip.setMargins(0, dp(6), 0, dp(2)); card.addView(iv, ip); }
            }
            if ("fail".equals(stt)) {
                final String rPhone = e.optString("phone"), rBody = bdy, rName = e.optString("name"), rType = e.optString("type").isEmpty() ? "SMS" : e.optString("type");
                card.addView(chip("🔄 Renvoyer ce SMS", () -> {
                    if (rPhone.isEmpty() || rBody.isEmpty()) { Toast.makeText(this, "Impossible : numéro ou texte manquant.", Toast.LENGTH_LONG).show(); return; }
                    if (sendSmsNow(rPhone, rBody, rName, rType)) { Toast.makeText(this, "Renvoi en cours…", Toast.LENGTH_SHORT).show(); showSentLog(); }
                }));
            }
        }
    }
    private void showPendingSms() {
        setTab("Accueil");
        heading("SMS en attente");
        secondary("← Retour au journal", this::showSentLog);
        paragraph("Les rappels programmés qui ne sont pas encore partis. Ils seront envoyés tout seuls à l'heure prévue (téléphone allumé, avec réseau).");
        if (!Store.autoReminder(this)) paragraph("⚠️ L'envoi automatique des rappels est désactivé dans Réglages : ces rappels ne partiront pas seuls.");
        JSONArray ap = Store.appts(this);
        long now = System.currentTimeMillis();
        ArrayList<JSONObject> pend = new ArrayList<>();
        for (int i = 0; i < ap.length(); i++) {
            JSONObject a = ap.optJSONObject(i); if (a == null) continue;
            if (a.optBoolean("perso")) continue;
            String st = a.optString("status", "active"); if (st.equals("cancelled") || st.equals("completed")) continue;
            if (a.optBoolean("reminderSent") || a.optBoolean("reminder")) continue;
            if (a.optString("phone").isEmpty()) continue;
            if (Store.apptTime(a) <= now) continue;
            pend.add(a);
        }
        pend.sort((x, y) -> Long.compare(Store.reminderTime(this, x), Store.reminderTime(this, y)));
        if (pend.isEmpty()) { paragraph("Aucun SMS en attente pour le moment."); return; }
        for (final JSONObject a : pend) {
            LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setBackground(roundedBg(0xFFFFFFFF, dp(16))); card.setElevation(dp(1)); card.setPadding(dp(12), dp(8), dp(12), dp(8));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.setMargins(0, dp(3), 0, dp(3)); content.addView(card, cp);
            java.util.Calendar rc = java.util.Calendar.getInstance(); rc.setTimeInMillis(Store.reminderTime(this, a));
            String when = String.format(Locale.FRANCE, "%1$td/%1$tm/%1$tY à %1$tHh%1$tM", rc);
            card.addView(text("⏳ Rappel prévu le " + when, 12, 0xFFB07A1E));
            card.addView(text((a.optString("first") + " " + a.optString("last")).trim() + " · " + a.optString("phone"), 14, 0xFF24312F));
            card.addView(text("Rendez-vous le " + Store.fmtDate(a.optString("date")) + " à " + a.optString("time"), 12, 0xFF445B55));
            card.addView(chip("Envoyer le rappel maintenant", () -> {
                if (sendSmsNow(a.optString("phone"), Store.buildMessage(Store.remindText(this), a), (a.optString("first") + " " + a.optString("last")).trim(), "Rappel")) {
                    try { a.put("reminderSent", true); a.put("reminder", true); } catch (Exception e) { /* ignore */ }
                    Store.cancelReminder(this, a.optString("id")); Store.updateAppt(this, a);
                    Toast.makeText(this, "Rappel envoyé.", Toast.LENGTH_SHORT).show(); showPendingSms();
                }
            }));
            card.addView(chip("✏️ Modifier la date/heure d'envoi", () -> {
                java.util.Calendar init = java.util.Calendar.getInstance(); init.setTimeInMillis(Store.reminderTime(this, a));
                new DatePickerDialog(this, (dp0, y, m, day) -> new TimePickerDialog(this, (tp, h, mi) -> {
                    java.util.Calendar nc = java.util.Calendar.getInstance(); nc.set(y, m, day, h, mi, 0); nc.set(java.util.Calendar.MILLISECOND, 0);
                    try { a.put("reminderAt", nc.getTimeInMillis()); a.put("reminderSent", false); a.put("reminder", false); } catch (Exception e) { /* ignore */ }
                    Store.cancelReminder(this, a.optString("id")); Store.updateAppt(this, a); Store.scheduleReminder(this, a);
                    Toast.makeText(this, "Rappel reprogrammé.", Toast.LENGTH_SHORT).show(); showPendingSms();
                }, init.get(java.util.Calendar.HOUR_OF_DAY), init.get(java.util.Calendar.MINUTE), true).show(),
                        init.get(java.util.Calendar.YEAR), init.get(java.util.Calendar.MONTH), init.get(java.util.Calendar.DAY_OF_MONTH)).show();
            }));
            Button delR = chip("🗑️ Supprimer ce rappel", () -> new AlertDialog.Builder(this).setTitle("Supprimer ce rappel ?")
                    .setMessage("Le SMS de rappel ne sera pas envoyé pour « " + (a.optString("first") + " " + a.optString("last")).trim() + " ». (Le rendez-vous, lui, reste dans l'agenda.)")
                    .setNegativeButton("Annuler", null)
                    .setPositiveButton("Supprimer", (d, w) -> { try { a.put("reminderSent", true); a.put("reminder", false); a.put("reminderAt", 0); } catch (Exception e) { /* ignore */ } Store.cancelReminder(this, a.optString("id")); Store.updateAppt(this, a); Toast.makeText(this, "Rappel supprimé.", Toast.LENGTH_SHORT).show(); showPendingSms(); }).show());
            delR.setTextColor(0xFFFFFFFF); delR.setBackgroundColor(0xFFC0564B); card.addView(delR);
        }
    }
    private LinearLayout statTile(String label, String value) {
        LinearLayout t = new LinearLayout(this); t.setOrientation(LinearLayout.VERTICAL); t.setGravity(Gravity.CENTER);
        t.setBackground(roundedBg(cLight, dp(14))); t.setPadding(dp(8), dp(12), dp(8), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f); lp.setMargins(dp(3), 0, dp(3), 0); t.setLayoutParams(lp);
        TextView v = text(value, 26, cPrimary); v.setTypeface(null, android.graphics.Typeface.BOLD); v.setGravity(Gravity.CENTER); t.addView(v);
        TextView l = text(label, 12, 0xFF687673); l.setGravity(Gravity.CENTER); t.addView(l);
        return t;
    }
    private String fmtCA(double v) { return v > 0 ? Store.fmtPrix(v) : "0 €"; }
    private void showStats() {
        setTab("Accueil");
        heading("Chiffre d'affaires & statistiques");
        secondary("← Retour à l'accueil", this::showHome);
        paragraph("Le chiffre d'affaires est calculé à partir des tarifs des prestations (les rendez-vous sans prestation/tarif comptent 0 €).");
        String today = todayYmd();
        Calendar mc = Calendar.getInstance(); int dow = (mc.get(Calendar.DAY_OF_WEEK) + 5) % 7; mc.add(Calendar.DAY_OF_MONTH, -dow);
        String monday = ymdOf(mc); Calendar sc = (Calendar) mc.clone(); sc.add(Calendar.DAY_OF_MONTH, 6); String sunday = ymdOf(sc);
        String monthPrefix = today.length() >= 7 ? today.substring(0, 7) : today;
        JSONArray ap = Store.appts(this);
        int weekN = 0, monthN = 0; double weekCA = 0, monthCA = 0;
        java.util.LinkedHashMap<String, int[]> cnt = new java.util.LinkedHashMap<>();
        java.util.LinkedHashMap<String, double[]> ca = new java.util.LinkedHashMap<>();
        for (int i = 0; i < ap.length(); i++) {
            JSONObject a = ap.optJSONObject(i); if (a == null || a.optBoolean("perso")) continue;
            String st = a.optString("status", "active"); if (st.equals("cancelled")) continue;
            String d = a.optString("date"); double price = apptPrice(a);
            if (d.compareTo(monday) >= 0 && d.compareTo(sunday) <= 0) { weekN++; weekCA += price; }
            if (d.startsWith(monthPrefix)) {
                monthN++; monthCA += price;
                String pn = a.optString("prestation"); if (pn.isEmpty()) pn = "(sans prestation)";
                int[] c0 = cnt.get(pn); if (c0 == null) { c0 = new int[]{0}; cnt.put(pn, c0); } c0[0]++;
                double[] s0 = ca.get(pn); if (s0 == null) { s0 = new double[]{0}; ca.put(pn, s0); } s0[0] += price;
            }
        }
        heading("Cette semaine (lun → dim)");
        LinearLayout r1 = new LinearLayout(this); r1.setOrientation(LinearLayout.HORIZONTAL); content.addView(r1, new LinearLayout.LayoutParams(-1, -2));
        r1.addView(statTile("Séances", String.valueOf(weekN))); r1.addView(statTile("CA", fmtCA(weekCA)));
        heading("Ce mois-ci");
        LinearLayout r2 = new LinearLayout(this); r2.setOrientation(LinearLayout.HORIZONTAL); content.addView(r2, new LinearLayout.LayoutParams(-1, -2));
        r2.addView(statTile("Séances", String.valueOf(monthN))); r2.addView(statTile("CA", fmtCA(monthCA)));
        heading("Répartition par prestation (ce mois)");
        if (cnt.isEmpty()) paragraph("Aucune séance ce mois-ci.");
        else for (String pn : cnt.keySet()) paragraph("• " + pn + " : " + cnt.get(pn)[0] + " séance(s) · " + fmtCA(ca.get(pn)[0]));
    }
    private void exportCsv() {
        try {
            if (Build.VERSION.SDK_INT < 29) { Toast.makeText(this, "L'export CSV nécessite Android 10 ou plus.", Toast.LENGTH_LONG).show(); return; }
            StringBuilder sb = new StringBuilder();
            sb.append("Date;Heure debut;Heure fin;Client;Telephone;Prestation;Duree (min);Tarif;Statut\n");
            JSONArray ap = Store.appts(this);
            ArrayList<JSONObject> list = new ArrayList<>();
            for (int i = 0; i < ap.length(); i++) { JSONObject a = ap.optJSONObject(i); if (a == null || a.optBoolean("perso")) continue; list.add(a); }
            list.sort((x, y) -> (x.optString("date") + x.optString("time")).compareTo(y.optString("date") + y.optString("time")));
            for (JSONObject a : list) {
                double price = apptPrice(a);
                String st = a.optString("status", "active"); String stl = st.equals("cancelled") ? "Annule" : st.equals("completed") ? "Termine" : "Actif";
                sb.append(csvCell(Store.fmtDate(a.optString("date")))).append(";").append(csvCell(a.optString("time"))).append(";").append(csvCell(a.optString("endTime"))).append(";")
                        .append(csvCell((a.optString("first") + " " + a.optString("last")).trim())).append(";").append(csvCell(a.optString("phone"))).append(";")
                        .append(csvCell(a.optString("prestation"))).append(";").append(a.optInt("durationMin", 0) > 0 ? String.valueOf(a.optInt("durationMin")) : "").append(";")
                        .append(price > 0 ? String.format(Locale.FRANCE, "%.2f", price) : "").append(";").append(csvCell(stl)).append("\n");
            }
            String name = "OzEtre-agenda-" + String.format(Locale.FRANCE, "%1$tY%1$tm%1$td", Calendar.getInstance()) + ".csv";
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name); cv.put(android.provider.MediaStore.Downloads.MIME_TYPE, "text/csv");
            Uri uri = getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) { Toast.makeText(this, "Export impossible.", Toast.LENGTH_LONG).show(); return; }
            java.io.OutputStream os = getContentResolver().openOutputStream(uri); os.write(("﻿" + sb).getBytes("UTF-8")); os.close();
            Toast.makeText(this, "CSV enregistré dans Téléchargements : " + name, Toast.LENGTH_LONG).show();
        } catch (Exception e) { Toast.makeText(this, "Échec de l'export CSV : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }
    private void faqItem(String q, String ans) {
        TextView tq = text("• " + q, 14, 0xFF24312F); tq.setTypeface(null, android.graphics.Typeface.BOLD); tq.setPadding(dp(4), dp(10), dp(4), dp(2)); content.addView(tq);
        TextView ta = text(ans, 13, 0xFF687673); ta.setPadding(dp(12), 0, dp(4), dp(4)); content.addView(ta);
    }
    private void showHelp() {
        setTab("Accueil");
        heading("Mode d'emploi");
        secondary("← Retour à l'accueil", this::showHome);
        paragraph("Version " + ver() + ". Cette appli crée vos rendez-vous et envoie toute seule les SMS de confirmation et de rappel à vos clients.");

        heading("1. Créer un rendez-vous");
        paragraph("Onglet RDV. Pour un client déjà enregistré : commencez à taper son nom (ou son numéro) dans « Clients déjà dans l'appli » ; les clients correspondants s'affichent, appuyez sur le bon et ses infos se remplissent toutes seules. Sinon, « Ajouter depuis le répertoire du téléphone » ou saisie à la main. Indiquez la date et l'heure, puis « Enregistrer ». Le SMS de confirmation part aussitôt.");
        paragraph("Civilité : vous pouvez choisir Monsieur / Madame pour que le SMS s'adresse au nom plutôt qu'au prénom (variables {prenom}, {nom}, {civilite} dans les textes).");
        paragraph("Anti-chevauchement : si le créneau (de l'heure de début à l'heure de fin) chevauche un autre rendez-vous ou un événement perso le même jour, l'appli vous prévient et demande confirmation. Ce n'est PAS un blocage : vous pouvez créer quand même.");
        paragraph("Durée & heure de fin : indiquez soit la durée, soit l'heure de fin — l'autre se calcule automatiquement. Prestation (facultatif) : choisir une prestation pré-remplit la durée, et le SMS de confirmation mentionne alors la prestation et la durée (si aucune prestation, le SMS reste votre message habituel). Les prestations (nom + durée) se gèrent dans Réglages.");

        heading("2. Confirmation & rappel automatiques");
        paragraph("Le SMS de confirmation part tout seul à la création. Le SMS de rappel part tout seul avant le rendez-vous, au moment choisi (par défaut la veille à 18h), modifiable par rendez-vous et par défaut dans Réglages. Une notification sur VOTRE téléphone peut aussi vous prévenir avant chaque RDV.");
        paragraph("Sur chaque rendez-vous (Agenda, Calendrier, fiche client), les boutons « SMS confirmation » et « SMS rappel » servent à RENVOYER ces SMS à la main si besoin (client qui dit ne pas l'avoir reçu, RDV créé sans SMS…). L'envoi automatique reste la règle.");

        heading("3. L'agenda");
        paragraph("Onglet Agenda : les rendez-vous du jour en haut (encadrés), puis les suivants par date, et l'historique repliable en bas. Un rendez-vous annulé reste visible en rouge avec la mention « Annulé ». Chaque RDV a ses boutons (2 par ligne) : SMS confirmation, SMS rappel, Déplacer, Annuler, Supprimer. Vous pouvez aussi exporter l'agenda en PDF.");

        heading("4. Le calendrier");
        paragraph("Onglet Calendrier : vue par mois ou par semaine. Appuyez sur un jour pour voir ses rendez-vous. Le bouton orange « ➕ Ajouter un événement perso » (aussi sur l'Accueil et l'Agenda) permet de bloquer du temps sans SMS : titre, date de début ET de fin (par défaut le même jour), heure de début, puis durée OU heure de fin (l'autre se calcule). Un événement perso se modifie ensuite avec son bouton « ✏️ Modifier ». Points bleus = clients, points orange = perso ; la date du jour est mise en évidence.");

        heading("5. Déplacer / annuler / supprimer");
        paragraph("Déplacer : choisissez la nouvelle date/heure ; si le nouveau créneau en chevauche un autre, l'appli vous prévient et demande confirmation. Le client reçoit un SMS « rendez-vous décalé » et le rappel est reprogrammé. Annuler : l'appli propose d'envoyer un SMS d'annulation au client (ou « Sans SMS ») ; le RDV reste ensuite affiché en rouge (« Annulé ») et les rappels sont arrêtés. Supprimer : efface définitivement le rendez-vous (bouton rouge). Les textes du SMS de déplacement et d'annulation se modifient dans Réglages.");

        heading("6. La fiche client");
        paragraph("Onglet Clients : une recherche, et en appuyant sur un client vous voyez TOUS ses rendez-vous (pris, déplacés, annulés). Vous pouvez le modifier, lui ajouter une NOTE (préférences, contexte), l'appeler, « Reprendre un rendez-vous » (nom et numéro déjà remplis), ou le retirer de l'appli. Retirer un client de l'appli ne touche PAS vos contacts Google.");

        heading("7. Envoyer un SMS seul");
        paragraph("Onglet SMS : un message à une personne, avec option de programmer aussi un rappel. Vous pouvez joindre une AFFICHE (photo) : comme une image passe en MMS, l'appli ouvre Messages avec le texte et l'image (vous tapez « Envoyer »).");

        heading("8. SMS à plusieurs (groupé)");
        paragraph("Onglet SMS → « Envoyer à plusieurs » : cochez des contacts (la recherche évite de scroller), écrivez un message, chacun le reçoit avec son prénom. Sans photo l'envoi est automatique ; avec une affiche, l'appli ouvre Messages pour l'envoi.");

        heading("9. Journal des SMS");
        paragraph("Depuis l'accueil : l'historique de ce qui a été envoyé (confirmations, rappels, annulations), avec le texte exact, ✅ parti / ❌ échec, un bouton « Renvoyer » en cas d'échec, et la VIGNETTE de l'affiche quand il y en avait une. Le bouton « SMS en attente » liste les rappels programmés pas encore partis : vous pouvez les envoyer tout de suite, MODIFIER leur date/heure d'envoi, ou les SUPPRIMER (le rendez-vous reste dans l'agenda). Si vous renommez un client, ses rappels en attente prennent automatiquement le nouveau nom. Vous pouvez effacer le journal avant une date.");

        heading("10. Réglages & sauvegarde");
        paragraph("Onglet Réglages : couleur de l'interface, nom et logo de l'entreprise (affichés en haut), textes des SMS, moment du rappel, et les réglages de FIABILITÉ (autoriser les SMS, batterie, démarrage auto).");
        paragraph("Sécurité & sauvegarde auto (dans Réglages) : une SAUVEGARDE AUTOMATIQUE se fait toute seule environ une fois par jour. Les sauvegardes (manuelle, « Envoyer ma sauvegarde » et automatique) déposent aussi une copie datée dans le dossier TÉLÉCHARGEMENTS (facile à retrouver, et qui reste même si vous désinstallez). À la réinstallation, « Importer ma sauvegarde » retrouve tout seul ces copies de Téléchargements. Vous pouvez aussi VERROUILLER l'application par un code PIN (et l'empreinte si le téléphone la gère) — désactivé par défaut.");
        paragraph("Tout en bas de Réglages, section « Sauvegarde de mes données » : « Sauvegarder mes données » crée une sauvegarde numérotée (n°1, n°2, …). L'appli garde automatiquement les DEUX plus récentes (la nouvelle + la précédente) et supprime les plus anciennes. « Importer ma sauvegarde » propose ces deux versions (et un bouton pour choisir un autre fichier) ; si vous choisissez l'ancienne alors qu'une plus récente existe, un avertissement s'affiche. « Envoyer ma sauvegarde » envoie une copie à jour par mail / WhatsApp (utile pour un autre téléphone). La sauvegarde contient tout — clients, rendez-vous, textes, réglages, nom, logo ET les affiches. Compatible avec vos anciennes sauvegardes JSON.");

        heading("11. Prestations, durée & heure de fin");
        paragraph("Dans Réglages → « Prestations », créez vos prestations : nom, durée, un TARIF (facultatif) et une COULEUR. La couleur apparaît comme un repère à gauche du nom dans l'agenda et le calendrier, pour reconnaître les types de séances d'un coup d'œil. Le tarif (s'il est renseigné) apparaît dans l'export PDF de l'agenda. Vous pouvez ajouter, modifier ou supprimer une prestation.");
        paragraph("Dans l'onglet RDV (et pour un événement perso), vous indiquez soit la DURÉE, soit l'HEURE DE FIN : l'autre se calcule automatiquement. Choisir une prestation pré-remplit la durée. Les durées vont de 15 min à 2 h 30, par quart d'heure.");
        paragraph("SMS avec prestation : si vous choisissez une prestation pour un rendez-vous, le SMS de confirmation utilise un texte spécial (modifiable dans Réglages) qui indique la prestation et la durée. Sans prestation, c'est votre message de confirmation habituel, inchangé.");

        heading("12. Les variables des SMS (important)");
        paragraph("Dans vos textes, les mots entre accolades sont des variables remplacées à l'envoi : {prenom} (prénom, ou Monsieur/Madame + Nom selon la civilité), {nom}, {civilite}, {date}, {heure}, {prestation}, {duree}.");
        paragraph("⚠️ Ces variables sont OBLIGATOIRES selon le message : vous pouvez changer tout le texte autour, mais pas les supprimer. Si une variable essentielle manque, l'enregistrement des réglages est refusé et l'appli vous dit laquelle remettre. Cela évite d'envoyer par erreur un SMS sans la date, l'heure ou le nom.");

        heading("13. Suivi, chiffre d'affaires & export");
        paragraph("Modifier un RDV : chaque rendez-vous client a un bouton « ✏️ Modifier » pour changer après coup le nom, la date, l'heure, la durée, la prestation et la précision (en plus de Déplacer / Annuler).");
        paragraph("Chiffre d'affaires & statistiques (bouton sur l'Accueil) : nombre de séances et CA de la semaine et du mois, avec la répartition par prestation. Le CA vient des tarifs des prestations (un RDV sans tarif compte 0 €).");
        paragraph("Fiche client : en haut de chaque fiche, un résumé indique le nombre de séances passées, la date de la dernière venue et le CA généré par ce client.");
        paragraph("Export CSV (onglet Agenda) : enregistre tous les rendez-vous dans un fichier .csv (dans Téléchargements) ouvrable dans Excel / par votre comptable, avec date, horaires, client, prestation, durée, tarif et statut.");

        heading("Questions fréquentes (FAQ)");
        faqItem("Mes SMS n'apparaissent pas dans Messages, c'est normal ?", "Oui. L'appli envoie les SMS directement ; ils ne s'affichent pas dans Google Messages mais sont bien reçus par le client. Le Journal des SMS en garde la trace.");
        faqItem("À quoi servent « SMS confirmation » et « SMS rappel » si c'est automatique ?", "À renvoyer ce SMS à la main en cas de besoin (non reçu, RDV créé sans SMS). L'envoi automatique reste actif par défaut.");
        faqItem("Un rappel n'est pas parti, que faire ?", "Vérifiez dans Réglages : SMS autorisés, optimisation batterie désactivée, démarrage auto autorisé (surtout sur Xiaomi). Le téléphone doit être allumé avec du réseau à l'heure prévue.");
        faqItem("Puis-je joindre une affiche à un SMS ?", "Oui, dans « Envoyer un SMS » et dans l'envoi groupé. L'image passe en MMS : l'appli ouvre Messages, vous tapez « Envoyer ». L'affiche est gardée dans le Journal.");
        faqItem("Si je supprime un client, est-il effacé de mon téléphone ?", "Non. Le retirer de l'appli ne touche jamais vos contacts Google / du téléphone. Ses rendez-vous déjà enregistrés restent dans l'agenda.");
        faqItem("Comment changer d'appareil sans rien perdre ?", "Onglet Réglages → section « Sauvegarde de mes données » → « Sauvegarder mes données » (ou « Envoyer ma sauvegarde »), puis sur le nouveau téléphone « Importer ma sauvegarde ». Le fichier contient tout, y compris logo et affiches.");
        faqItem("Où sont passés les boutons de sauvegarde ?", "Ils sont désormais dans l'onglet Réglages (tout en bas, section « Sauvegarde de mes données »), et non plus dans l'onglet Clients.");
        faqItem("Pourquoi un RDV affiche « Sans rappel » ?", "Parce qu'il a été créé sans programmer de rappel. « Rappel programmé » = prévu, « Rappel envoyé » = déjà parti.");
        faqItem("L'appli m'a demandé Contacts, SMS, Notifications mais pas Téléphone ?", "Normal : « Appeler » ouvre le clavier d'appel (vous lancez l'appel vous-même), ce qui ne nécessite pas d'autorisation Téléphone.");
        faqItem("Comment installer une mise à jour sans tout refaire ?", "Installez simplement le nouvel APK PAR-DESSUS l'ancien (sans désinstaller) : vos données et autorisations sont conservées. Note : la toute première fois après cette version, il faut encore désinstaller puis réinstaller une dernière fois ; ensuite, les mises à jour s'installent par-dessus.");
        faqItem("J'ai reçu « does not have permission SEND_SMS » ?", "C'est que l'autorisation d'envoi de SMS n'était pas accordée au moment d'un envoi. Autorisez les SMS dans Réglages → Fiabilité. Pour un rendez-vous SANS SMS (ex. en ligne), créez-le sans cocher le rappel : aucun SMS ne sera tenté.");

        heading("À savoir");
        paragraph("Chaque SMS utilise votre forfait. Le téléphone doit être allumé avec du réseau au moment de l'envoi. Sur Xiaomi, autorisez les SMS (parfois via « paramètres restreints ») et désactivez l'optimisation batterie.");
    }

    // ---------------- Nouveau RDV ----------------
    private void showAdd() {
        setTab("RDV");
        heading("Nouveau rendez-vous");
        final JSONArray people = Store.people(this);
        final ArrayList<String> ids = new ArrayList<>();
        TextView listLbl = text("Clients déjà dans l'appli", 14, 0xFFB07A1E); listLbl.setTypeface(null, android.graphics.Typeface.BOLD); listLbl.setPadding(dp(4), dp(6), dp(4), dp(2)); content.addView(listLbl);
        final EditText clientSearch = new EditText(this); clientSearch.setHint("🔍 Tapez un nom ou un numéro, puis appuyez sur le client"); clientSearch.setSingleLine(true); clientSearch.setTextColor(0xFF24312F); clientSearch.setBackground(roundedBorder(0xFFFFFFFF, 0xFFD6DEE6, dp(10), dp(1))); clientSearch.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams csp = new LinearLayout.LayoutParams(-1, -2); csp.setMargins(0, dp(2), 0, dp(4)); content.addView(clientSearch, csp);
        final LinearLayout clientResults = new LinearLayout(this); clientResults.setOrientation(LinearLayout.VERTICAL); content.addView(clientResults, new LinearLayout.LayoutParams(-1, -2));
        final Spinner[] civH = {null};
        clientSearch.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable s) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {
                clientResults.removeAllViews();
                String qq = s.toString().trim().toLowerCase(Locale.FRANCE);
                if (qq.isEmpty()) return;
                int shown = 0;
                for (int i = 0; i < people.length(); i++) {
                    final JSONObject p = people.optJSONObject(i); if (p == null) continue;
                    String label = (p.optString("last") + " " + p.optString("first")).trim();
                    String ph = p.optString("phone");
                    String qph = normPhone(qq);
                    boolean nameMatch = label.toLowerCase(Locale.FRANCE).contains(qq);
                    boolean phoneMatch = !qph.isEmpty() && normPhone(ph).contains(qph);
                    if (!nameMatch && !phoneMatch) continue;
                    LinearLayout row = new LinearLayout(MainActivity.this); row.setOrientation(LinearLayout.VERTICAL); row.setBackground(roundedBg(0xFFFFFFFF, dp(10))); row.setPadding(dp(12), dp(8), dp(12), dp(8));
                    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2); rlp.setMargins(0, dp(2), 0, dp(2)); clientResults.addView(row, rlp);
                    row.addView(text(label.isEmpty() ? ph : label, 15, 0xFF24312F));
                    if (!ph.isEmpty()) row.addView(text(ph, 12, 0xFF687673));
                    row.setOnClickListener(v -> {
                        if (addLast != null) addLast.setText(p.optString("last"));
                        if (addFirst != null) addFirst.setText(p.optString("first"));
                        if (addPhone != null) addPhone.setText(p.optString("phone"));
                        if (civH[0] != null) civH[0].setSelection(civToIndex(p.optString("civ")));
                        clientResults.removeAllViews();
                        Toast.makeText(MainActivity.this, "Client sélectionné : " + (p.optString("first") + " " + p.optString("last")).trim(), Toast.LENGTH_SHORT).show();
                    });
                    if (++shown >= 8) { clientResults.addView(text("… affinez la recherche", 12, 0xFF9AA8A3)); break; }
                }
                if (shown == 0) clientResults.addView(text("Aucun client trouvé.", 13, 0xFF687673));
            }
        });
        secondary("📇 Ajouter depuis le répertoire du téléphone", this::pickContactForRdv);
        addLast = field("Nom");
        addFirst = field("Prénom");
        addPhone = field("Téléphone (06…)"); addPhone.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
        TextView civLbl = text("Civilité (pour écrire au nom dans les SMS)", 14, 0xFFB07A1E); civLbl.setTypeface(null, android.graphics.Typeface.BOLD); civLbl.setPadding(dp(4), dp(10), dp(4), dp(2)); content.addView(civLbl);
        final String[] civLabels = {"— (prénom seul)", "Monsieur", "Madame"};
        final Spinner civSpin = new Spinner(this); civSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, civLabels)); civSpin.setBackground(roundedBorder(cLight, 0xFFC2912F, dp(10), dp(2))); content.addView(civSpin, new LinearLayout.LayoutParams(-1, dp(48)));
        civH[0] = civSpin;
        addDate = ""; addTime = "10:00"; addPrestation = ""; addDurMin = 60; addEndTime = addMinutes(addTime, addDurMin);
        final Button dateBtn = secondary("Choisir la date", null);
        dateBtn.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            new DatePickerDialog(this, (dp, y, m, d) -> { addDate = String.format(Locale.FRANCE, "%04d-%02d-%02d", y, m + 1, d); dateBtn.setText("Date : " + Store.fmtDate(addDate)); }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });
        final Button[] endBtnH = {null}; final boolean[] sync = {false};
        final Button timeBtn = secondary("Heure de début : " + addTime, null);
        timeBtn.setOnClickListener(v -> { String[] p = addTime.split(":"); new TimePickerDialog(this, (tp, h, min) -> { addTime = String.format(Locale.FRANCE, "%02d:%02d", h, min); timeBtn.setText("Heure de début : " + addTime); addEndTime = addMinutes(addTime, addDurMin); if (endBtnH[0] != null) endBtnH[0].setText("Heure de fin : " + addEndTime); }, Integer.parseInt(p[0]), Integer.parseInt(p[1]), true).show(); });
        final JSONArray prestas = Store.prestations(this);
        TextView presLbl = text("🏷️ Prestation (facultatif — pré-remplit la durée, et apparaît dans le SMS)", 13, 0xFFB07A1E); presLbl.setTypeface(null, android.graphics.Typeface.BOLD); presLbl.setPadding(dp(4), dp(8), dp(4), dp(2)); content.addView(presLbl);
        final ArrayList<String> presLabels = new ArrayList<>(); presLabels.add("— Aucune —");
        for (int i = 0; i < prestas.length(); i++) { JSONObject p = prestas.optJSONObject(i); if (p != null) presLabels.add(p.optString("name") + " (" + Store.fmtDuree(p.optInt("min")) + ")"); }
        final Spinner presSpin = new Spinner(this); presSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, presLabels)); presSpin.setBackground(roundedBorder(cLight, 0xFFC2912F, dp(10), dp(2))); content.addView(presSpin, new LinearLayout.LayoutParams(-1, dp(48)));
        content.addView(text("Durée (ou choisissez l'heure de fin) :", 13, cPrimary));
        final Spinner durSpin = new Spinner(this); durSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, durLabels())); content.addView(durSpin, new LinearLayout.LayoutParams(-1, dp(48)));
        { int di = durIndexOf(addDurMin); if (di >= 0) durSpin.setSelection(di); }
        final Button endBtn = secondary("Heure de fin : " + addEndTime, null); endBtnH[0] = endBtn;
        durSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> a, View v, int pos, long id) { if (sync[0]) return; addDurMin = DUR_MIN[pos]; addEndTime = addMinutes(addTime, addDurMin); endBtn.setText("Heure de fin : " + addEndTime); }
            public void onNothingSelected(AdapterView<?> a) {}
        });
        endBtn.setOnClickListener(v -> { String[] p = addEndTime.split(":"); new TimePickerDialog(this, (tp, h, min) -> { addEndTime = String.format(Locale.FRANCE, "%02d:%02d", h, min); endBtn.setText("Heure de fin : " + addEndTime); int diff = minutesDiff(addTime, addEndTime); if (diff <= 0) diff = 15; addDurMin = diff; int di = durIndexOf(addDurMin); sync[0] = true; if (di >= 0) durSpin.setSelection(di); sync[0] = false; }, Integer.parseInt(p[0]), Integer.parseInt(p[1]), true).show(); });
        presSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> a, View v, int pos, long id) {
                if (pos == 0) { addPrestation = ""; return; }
                JSONObject p = prestas.optJSONObject(pos - 1); if (p == null) return;
                addPrestation = p.optString("name"); addDurMin = p.optInt("min", 60); addEndTime = addMinutes(addTime, addDurMin);
                int di = durIndexOf(addDurMin); sync[0] = true; if (di >= 0) durSpin.setSelection(di); sync[0] = false;
                endBtn.setText("Heure de fin : " + addEndTime);
            }
            public void onNothingSelected(AdapterView<?> a) {}
        });
        final EditText extra = field("Précision (facultatif)");
        addRemDays = Store.reminderDays(this); addRemHour = Store.reminderHour(this);
        content.addView(text("⏰ Rappel SMS automatique — quand l'envoyer :", 13, cPrimary));
        final String[] remDayLabels = {"Le jour même", "La veille (J-1)", "2 jours avant (J-2)", "3 jours avant (J-3)"};
        final Spinner remDaySpin = new Spinner(this); remDaySpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, remDayLabels));
        if (addRemDays < 0 || addRemDays > 3) addRemDays = 1; remDaySpin.setSelection(addRemDays);
        remDaySpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() { public void onItemSelected(AdapterView<?> a, View v, int pos, long id) { addRemDays = pos; } public void onNothingSelected(AdapterView<?> a) {} });
        content.addView(remDaySpin, new LinearLayout.LayoutParams(-1, dp(48)));
        final ArrayList<String> remHours = new ArrayList<>(); for (int h = 6; h <= 21; h++) remHours.add(h + " h");
        final Spinner remHourSpin = new Spinner(this); remHourSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, remHours));
        if (addRemHour < 6) addRemHour = 6; if (addRemHour > 21) addRemHour = 21; remHourSpin.setSelection(addRemHour - 6);
        remHourSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() { public void onItemSelected(AdapterView<?> a, View v, int pos, long id) { addRemHour = pos + 6; } public void onNothingSelected(AdapterView<?> a) {} });
        content.addView(remHourSpin, new LinearLayout.LayoutParams(-1, dp(48)));
        final Switch swConfirm = new Switch(this); swConfirm.setText("Envoyer le SMS de confirmation maintenant"); swConfirm.setChecked(true); swConfirm.setPadding(dp(4), dp(10), dp(4), dp(2)); content.addView(swConfirm);
        final Switch swRem = new Switch(this); swRem.setText("Programmer un rappel SMS automatique"); swRem.setChecked(true); swRem.setPadding(dp(4), dp(2), dp(4), dp(8)); content.addView(swRem);
        action("Enregistrer le rendez-vous", () -> saveAppt(addLast.getText().toString().trim(), addFirst.getText().toString().trim(), addPhone.getText().toString().trim(), extra.getText().toString().trim(), swConfirm.isChecked(), swRem.isChecked(), civFromIndex(civSpin.getSelectedItemPosition())));
        paragraph("Pour un client qui vient sur place (rendez-vous libre) : décochez « Envoyer le SMS de confirmation » (et le rappel si besoin). La date/heure du haut = le rendez-vous ; les menus au-dessus = quand part le rappel.");
        if (prefillPhone != null) {
            if (addLast != null) addLast.setText(prefillLast == null ? "" : prefillLast);
            if (addFirst != null) addFirst.setText(prefillFirst == null ? "" : prefillFirst);
            if (addPhone != null) addPhone.setText(prefillPhone);
            prefillLast = null; prefillFirst = null; prefillPhone = null;
        }
    }

    private JSONObject findPerson(JSONArray people, String id) { for (int i = 0; i < people.length(); i++) { JSONObject p = people.optJSONObject(i); if (p != null && id.equals(p.optString("id"))) return p; } return null; }
    private void fillClientSpinner(Spinner sp, JSONArray people, ArrayList<String> ids, String q) {
        ArrayList<String> labels = new ArrayList<>(); ids.clear();
        labels.add("— Nouveau client (saisie à la main) —"); ids.add("");
        String qq = q.trim().toLowerCase(Locale.FRANCE);
        for (int i = 0; i < people.length(); i++) {
            JSONObject p = people.optJSONObject(i); if (p == null) continue;
            String label = (p.optString("last") + " " + p.optString("first") + " · " + p.optString("phone")).trim();
            if (qq.isEmpty() || label.toLowerCase(Locale.FRANCE).contains(qq)) { ids.add(p.optString("id")); labels.add(label); }
        }
        sp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels));
    }
    private String normPhone(String s) { return s == null ? "" : s.replaceAll("[^\\d+]", ""); }
    private int civToIndex(String civ) { if ("M.".equals(civ)) return 1; if ("Mme".equals(civ)) return 2; return 0; }
    private String civFromIndex(int i) { return i == 1 ? "M." : i == 2 ? "Mme" : ""; }
    private String[] durLabels() { String[] out = new String[DUR_MIN.length]; for (int i = 0; i < DUR_MIN.length; i++) out[i] = Store.fmtDuree(DUR_MIN[i]); return out; }
    private int durIndexOf(int min) { for (int i = 0; i < DUR_MIN.length; i++) if (DUR_MIN[i] == min) return i; return -1; }
    private JSONObject prestaByName(String name) {
        if (name == null || name.isEmpty()) return null;
        JSONArray arr = Store.prestations(this);
        for (int i = 0; i < arr.length(); i++) { JSONObject p = arr.optJSONObject(i); if (p != null && name.equals(p.optString("name"))) return p; }
        return null;
    }
    private int prestaColorOf(JSONObject a) {
        int c = a.optInt("prestaColor", 0); if (c != 0) return c;
        JSONObject p = prestaByName(a.optString("prestation")); return p != null ? p.optInt("color", 0) : 0;
    }
    private double apptPrice(JSONObject a) { JSONObject p = prestaByName(a.optString("prestation")); return p != null ? p.optDouble("price", 0) : 0; }
    private String csvCell(String s) { if (s == null) return ""; if (s.contains(";") || s.contains("\n") || s.contains("\"")) return "\"" + s.replace("\"", "\"\"") + "\""; return s; }
    // Reprend le SMS de confirmation habituel et y insère la prestation + la durée (juste après « rendez-vous »).
    private String deriveConfirmPresta(String tpl) {
        if (tpl == null) tpl = "";
        String phrase = " pour une {prestation} (durée : {duree})";
        int idx = tpl.toLowerCase(Locale.FRANCE).indexOf("rendez-vous");
        if (idx >= 0) { int after = idx + "rendez-vous".length(); return tpl.substring(0, after) + phrase + tpl.substring(after); }
        return tpl + "\n(Prestation : {prestation}, durée : {duree})";
    }
    private int toMin(String hhmm) { try { String[] p = hhmm.split(":"); return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]); } catch (Exception e) { return 0; } }
    private String addMinutes(String hhmm, int add) { int t = (toMin(hhmm) + add) % (24 * 60); if (t < 0) t += 24 * 60; return String.format(Locale.FRANCE, "%02d:%02d", t / 60, t % 60); }
    private int minutesDiff(String start, String end) { int d = toMin(end) - toMin(start); if (d < 0) d += 24 * 60; return d; }
    private void appendMissingVars(StringBuilder sb, String label, String text, String[] req) {
        java.util.ArrayList<String> miss = new java.util.ArrayList<>();
        for (String v : req) if (text == null || !text.contains(v)) miss.add(v);
        if (!miss.isEmpty()) sb.append("• ").append(label).append(" : ").append(android.text.TextUtils.join(", ", miss)).append("\n");
    }
    private String varProblems(String confirm, String confirmPresta, String remind, String move, String cancel) {
        StringBuilder sb = new StringBuilder();
        appendMissingVars(sb, "SMS de confirmation", confirm, new String[]{"{prenom}", "{date}", "{heure}"});
        appendMissingVars(sb, "SMS de confirmation avec prestation", confirmPresta, new String[]{"{prenom}", "{prestation}", "{duree}", "{date}", "{heure}"});
        appendMissingVars(sb, "SMS de rappel", remind, new String[]{"{prenom}", "{heure}"});
        appendMissingVars(sb, "SMS de déplacement", move, new String[]{"{prenom}", "{date}", "{heure}"});
        appendMissingVars(sb, "SMS d'annulation", cancel, new String[]{"{prenom}", "{date}", "{heure}"});
        return sb.toString();
    }

    private void saveAppt(String last, String first, String phone, String extra, boolean sendConfirm, boolean scheduleRem, String civ) {
        if (last.isEmpty() || first.isEmpty() || addDate.isEmpty()) { Toast.makeText(this, "Nom, prénom et date sont obligatoires.", Toast.LENGTH_LONG).show(); return; }
        if ((sendConfirm || scheduleRem) && phone.isEmpty()) { Toast.makeText(this, "Un téléphone est requis pour le SMS ou le rappel. Sinon décochez ces options.", Toast.LENGTH_LONG).show(); return; }
        int ns = toMin(addTime); int ne = ns + addDurMin; if (ne <= ns) ne = ns + 60;
        String conflict = findOverlap(addDate, ns, ne, null);
        if (conflict != null) {
            new AlertDialog.Builder(this).setTitle("⚠️ Chevauchement de rendez-vous")
                    .setMessage("Ce créneau (" + addTime + " → " + addEndTime + ") chevauche un autre rendez-vous :\n\n" + conflict + "\n\nVoulez-vous quand même le créer ?")
                    .setNegativeButton("Annuler", null)
                    .setPositiveButton("Créer quand même", (d, w) -> doSaveAppt(last, first, phone, extra, sendConfirm, scheduleRem, civ)).show();
            return;
        }
        doSaveAppt(last, first, phone, extra, sendConfirm, scheduleRem, civ);
    }
    // Renvoie une description du 1er rendez-vous qui chevauche le creneau demande le jour 'date', ou null. excludeId = RDV a ignorer.
    private String findOverlap(String date, int startMin, int endMin, String excludeId) {
        JSONArray ap = Store.appts(this);
        for (int i = 0; i < ap.length(); i++) {
            JSONObject a = ap.optJSONObject(i); if (a == null) continue;
            if (excludeId != null && excludeId.equals(a.optString("id"))) continue;
            String st = a.optString("status", "active"); if (st.equals("cancelled") || st.equals("completed")) continue;
            String ad = a.optString("date"); String aed = a.optString("endDate", ad); if (aed.isEmpty()) aed = ad;
            boolean sameDay = date.equals(ad);
            boolean multiCover = !aed.equals(ad) && ad.compareTo(date) <= 0 && date.compareTo(aed) <= 0;
            if (!sameDay && !multiCover) continue;
            String nm = a.optBoolean("perso") ? a.optString("first") : (a.optString("first") + " " + a.optString("last")).trim();
            if (nm.isEmpty()) nm = "Rendez-vous";
            if (multiCover && !sameDay) return nm + " (toute la journée)";
            int es = toMin(a.optString("time"));
            int dur = a.optInt("durationMin", 0);
            int ee;
            if (dur > 0) ee = es + dur;
            else { String et = a.optString("endTime"); ee = !et.isEmpty() ? toMin(et) : es + 60; }
            if (ee <= es) ee = es + 60;
            if (startMin < ee && es < endMin) return nm + " de " + a.optString("time") + " à " + String.format(Locale.FRANCE, "%02d:%02d", (ee / 60) % 24, ee % 60);
        }
        return null;
    }
    private void doSaveAppt(String last, String first, String phone, String extra, boolean sendConfirm, boolean scheduleRem, String civ) {
        try {
            if (!phone.isEmpty()) {
                JSONArray people = Store.people(this);
                JSONObject person = null;
                for (int i = 0; i < people.length(); i++) { JSONObject p = people.optJSONObject(i); if (p != null && normPhone(p.optString("phone")).equals(normPhone(phone))) { person = p; break; } }
                if (person == null) { person = new JSONObject(); person.put("id", UUID.randomUUID().toString()); person.put("first", first); person.put("last", last); person.put("phone", phone); person.put("civ", civ); people.put(person); }
                else { person.put("first", first); person.put("last", last); person.put("phone", phone); person.put("civ", civ); }
                Store.savePeople(this, people);
            }
            JSONObject a = new JSONObject();
            a.put("id", UUID.randomUUID().toString()); a.put("first", first); a.put("last", last); a.put("phone", phone); a.put("civ", civ);
            a.put("date", addDate); a.put("time", addTime); a.put("extra", extra); a.put("reminderDays", addRemDays); a.put("reminderHour", addRemHour);
            a.put("endTime", addEndTime); a.put("endDate", addDate); a.put("durationMin", addDurMin); a.put("prestation", addPrestation);
            { JSONObject pp = prestaByName(addPrestation); if (pp != null) a.put("prestaColor", pp.optInt("color", 0)); }
            a.put("status", "active"); a.put("confirmed", false); a.put("reminder", false); a.put("reminderSent", false);
            JSONArray appts = Store.appts(this); appts.put(a);
            String resultMsg;
            if (sendConfirm && !phone.isEmpty() && hasSms()) {
                String tpl = addPrestation.isEmpty() ? Store.confirmText(this) : Store.confirmPrestaText(this);
                boolean ok = sendSmsNow(phone, Store.buildMessage(tpl, a), first + " " + last, "Confirmation");
                if (ok) { a.put("confirmed", true); resultMsg = "✅ Rendez-vous enregistré.\n\nLe SMS de confirmation a été envoyé à " + (first + " " + last).trim() + ".\n\nEn cas de problème d'envoi, vous recevrez une alerte, et le statut ✅ / ❌ apparaît dans le Journal des SMS."; }
                else { resultMsg = "Rendez-vous enregistré, mais le SMS de confirmation n'a pas pu être lancé."; }
            } else if (sendConfirm) {
                resultMsg = "Rendez-vous enregistré.\n\n⚠️ La confirmation n'a pas été envoyée : l'envoi de SMS n'est pas autorisé (voir Réglages).";
            } else {
                resultMsg = "Rendez-vous enregistré (sans SMS).";
            }
            if (!scheduleRem || phone.isEmpty()) a.put("reminderSent", true);
            Store.saveAppts(this, appts);
            if (scheduleRem && !phone.isEmpty()) Store.scheduleReminder(this, a);
            Store.scheduleNotify(this, a);
            showAgenda();
            new AlertDialog.Builder(this).setTitle("Confirmation").setMessage(resultMsg).setPositiveButton("OK", null).show();
        } catch (Exception e) { Toast.makeText(this, "Erreur : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    // ---------------- SMS libre ----------------
    private void showSmsFree() {
        setTab("SMS");
        heading("Envoyer un SMS");
        paragraph("Envoyez un SMS seul. Vous pouvez joindre une affiche (photo) et, si vous le souhaitez, programmer un rappel de rendez-vous. Avec une affiche, l'app ouvre Messages (MMS) pour l'envoi.");
        secondary("👥 Envoyer à plusieurs (SMS groupé)", this::showGroup);
        secondary("📒 Journal des SMS envoyés", this::showSentLog);
        secondary("⏳ SMS en attente (programmés)", this::showPendingSms);
        secondary("📇 Ajouter depuis le répertoire du téléphone", this::pickContactForSms);
        smsFirst = field("Prénom (facultatif)");
        smsLast = field("Nom (facultatif)");
        smsPhone = field("Téléphone"); smsPhone.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
        smsDate = ""; smsTime = "10:00";
        final String[] tpl = {"Message libre", "Texte de confirmation", "Texte de rappel"};
        final Spinner tplSpin = new Spinner(this); tplSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, tpl)); content.addView(tplSpin, new LinearLayout.LayoutParams(-1, dp(48)));
        smsBody = new EditText(this); smsBody.setHint("Texte du message"); smsBody.setMinLines(3); content.addView(smsBody, new LinearLayout.LayoutParams(-1, -2));
        if (sfDraftBody != null) { smsFirst.setText(sfDraftFirst); smsLast.setText(sfDraftLast); smsPhone.setText(sfDraftPhone); smsBody.setText(sfDraftBody); sfDraftFirst = sfDraftLast = sfDraftPhone = sfDraftBody = null; }
        final Switch swRdv = new Switch(this); swRdv.setText("Programmer aussi un rappel pour ce rendez-vous"); swRdv.setChecked(false); swRdv.setPadding(dp(4), dp(10), dp(4), dp(6)); content.addView(swRdv);
        final Button dateBtn = secondary("Date du RDV (si rappel)", null);
        dateBtn.setOnClickListener(v -> { Calendar c = Calendar.getInstance(); new DatePickerDialog(this, (d2, y, m, d) -> { smsDate = String.format(Locale.FRANCE, "%04d-%02d-%02d", y, m + 1, d); dateBtn.setText("Date : " + Store.fmtDate(smsDate)); }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show(); });
        final Button timeBtn = secondary("Heure : 10:00", null);
        timeBtn.setOnClickListener(v -> new TimePickerDialog(this, (t2, h, min) -> { smsTime = String.format(Locale.FRANCE, "%02d:%02d", h, min); timeBtn.setText("Heure : " + smsTime); }, 10, 0, true).show());
        tplSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> a, View v, int pos, long id) {
                if (pos == 0) return;
                JSONObject tmp = new JSONObject();
                try { tmp.put("first", smsFirst.getText().toString().trim()); tmp.put("last", smsLast.getText().toString().trim()); tmp.put("date", smsDate); tmp.put("time", smsTime); } catch (Exception e) { /* ignore */ }
                smsBody.setText(Store.buildMessage(pos == 1 ? Store.confirmText(MainActivity.this) : Store.remindText(MainActivity.this), tmp));
            }
            public void onNothingSelected(AdapterView<?> a) {}
        });
        if (singlePhoto != null) {
            if (singlePhotoPath != null && new java.io.File(singlePhotoPath).exists()) {
                android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeFile(singlePhotoPath);
                if (bmp != null) { ImageView iv = new ImageView(this); iv.setImageBitmap(bmp); iv.setAdjustViewBounds(true); iv.setScaleType(ImageView.ScaleType.FIT_START); LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-2, dp(120)); ip.setMargins(dp(4), dp(8), dp(4), dp(2)); content.addView(iv, ip); }
            }
            paragraph("📷 Une affiche est jointe. En envoyant, l'app ouvre Messages (vous tapez « Envoyer »), car une image passe en MMS.");
            secondary("Retirer l'affiche", () -> { stashSmsDraft(); singlePhoto = null; singlePhotoPath = null; showSmsFree(); });
        } else {
            secondary("📷 Ajouter une photo (affiche)", this::pickSinglePhoto);
        }
        action("Envoyer le SMS", () -> sendFreeSms(swRdv.isChecked()));
    }
    private void stashSmsDraft() {
        try { sfDraftFirst = smsFirst.getText().toString(); sfDraftLast = smsLast.getText().toString(); sfDraftPhone = smsPhone.getText().toString(); sfDraftBody = smsBody.getText().toString(); } catch (Exception e) { /* ignore */ }
    }
    private void pickSinglePhoto() {
        stashSmsDraft();
        try {
            Intent i;
            if (Build.VERSION.SDK_INT >= 33) { i = new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES); i.setType("image/*"); }
            else { i = new Intent(Intent.ACTION_GET_CONTENT); i.setType("image/*"); i.addCategory(Intent.CATEGORY_OPENABLE); }
            startActivityForResult(i, REQ_PICK_PHOTO_SINGLE);
        } catch (Exception e) {
            try { Intent i2 = new Intent(Intent.ACTION_GET_CONTENT); i2.setType("image/*"); startActivityForResult(Intent.createChooser(i2, "Choisir une image"), REQ_PICK_PHOTO_SINGLE); }
            catch (Exception e2) { Toast.makeText(this, "Impossible d'ouvrir les images.", Toast.LENGTH_LONG).show(); }
        }
    }
    private void openSinglePhotoComposer(String phone, String body) {
        try {
            Intent i = new Intent(Intent.ACTION_SEND); i.setType("image/*");
            i.putExtra(Intent.EXTRA_STREAM, singlePhoto);
            i.putExtra(Intent.EXTRA_TEXT, body); i.putExtra("sms_body", body); i.putExtra("address", phone);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            String pkg = android.provider.Telephony.Sms.getDefaultSmsPackage(this);
            if (pkg != null) i.setPackage(pkg);
            startActivity(i);
        } catch (Exception e) { Toast.makeText(this, "Impossible d'ouvrir Messages : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }
    private String saveAfficheCopy(Uri src) {
        try {
            android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeStream(getContentResolver().openInputStream(src));
            if (bmp == null) return null;
            int max = 900, w = bmp.getWidth(), h = bmp.getHeight();
            if (w > max || h > max) { float sc = Math.min((float) max / w, (float) max / h); bmp = android.graphics.Bitmap.createScaledBitmap(bmp, Math.max(1, Math.round(w * sc)), Math.max(1, Math.round(h * sc)), true); }
            java.io.File dir = new java.io.File(getFilesDir(), "affiches"); dir.mkdirs();
            java.io.File f = new java.io.File(dir, System.currentTimeMillis() + ".jpg");
            java.io.OutputStream out = new java.io.FileOutputStream(f);
            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out); out.close();
            return f.getAbsolutePath();
        } catch (Exception e) { return null; }
    }
    private void sendFreeSms(boolean withReminder) {
        String phone = smsPhone.getText().toString().trim();
        String body = smsBody.getText().toString().trim();
        String first = smsFirst.getText().toString().trim();
        String last = smsLast.getText().toString().trim();
        if (phone.isEmpty() || body.isEmpty()) { Toast.makeText(this, "Renseignez le téléphone et le message.", Toast.LENGTH_LONG).show(); return; }
        if (withReminder && smsDate.isEmpty()) { Toast.makeText(this, "Choisissez la date du rendez-vous pour programmer le rappel.", Toast.LENGTH_LONG).show(); return; }
        boolean hasAffiche = singlePhoto != null;
        if (hasAffiche) {
            openSinglePhotoComposer(phone, body);
            Store.logAffiche(this, (first + " " + last).trim(), phone, "Affiche (MMS)", body, singlePhotoPath);
            singlePhoto = null; singlePhotoPath = null;
        } else {
            if (!sendSmsNow(phone, body, (first + " " + last).trim(), "SMS libre")) return;
        }
        String okMsg = hasAffiche ? "Messages s'est ouvert avec l'affiche. Appuyez sur « Envoyer »." : "SMS envoyé.";
        try {
            if (withReminder) {
                JSONArray people = Store.people(this);
                boolean found = false;
                for (int i = 0; i < people.length(); i++) { JSONObject p = people.optJSONObject(i); if (p != null && normPhone(p.optString("phone")).equals(normPhone(phone))) { found = true; break; } }
                if (!found) { JSONObject p = new JSONObject(); p.put("id", UUID.randomUUID().toString()); p.put("first", first); p.put("last", last); p.put("phone", phone); people.put(p); Store.savePeople(this, people); }
                JSONObject a = new JSONObject();
                a.put("id", UUID.randomUUID().toString()); a.put("first", first); a.put("last", last); a.put("phone", phone);
                a.put("date", smsDate); a.put("time", smsTime); a.put("extra", "");
                a.put("status", "active"); a.put("confirmed", true); a.put("reminder", false); a.put("reminderSent", false);
                JSONArray appts = Store.appts(this); appts.put(a); Store.saveAppts(this, appts);
                Store.scheduleReminder(this, a); Store.scheduleNotify(this, a);
                Toast.makeText(this, okMsg + " Rappel programmé.", Toast.LENGTH_LONG).show();
                showAgenda();
            } else {
                Toast.makeText(this, okMsg, Toast.LENGTH_LONG).show();
                if (hasAffiche) showSmsFree();
            }
        } catch (Exception e) { Toast.makeText(this, okMsg + " (erreur sur le rappel : " + e.getMessage() + ")", Toast.LENGTH_LONG).show(); }
    }

    // ---------------- Agenda ----------------
    private void showAgenda() {
        setTab("Agenda");
        heading("Agenda");
        action("➕ Nouveau rendez-vous", this::showAdd);
        persoButton(() -> showAddPerso(todayYmd()));
        secondary("📄 Exporter l'agenda en PDF", this::exportAgendaPdf);
        secondary("📊 Exporter en CSV (Excel / comptable)", this::exportCsv);
        secondary("🧹 Effacer les RDV avant une date…", this::purgeAppts);
        String today = String.format(Locale.FRANCE, "%1$tY-%1$tm-%1$td", Calendar.getInstance());
        JSONArray ap = Store.appts(this);
        ArrayList<JSONObject> todayL = new ArrayList<>(), future = new ArrayList<>(), past = new ArrayList<>();
        for (int i = 0; i < ap.length(); i++) {
            JSONObject o = ap.optJSONObject(i); if (o == null) continue;
            String st = o.optString("status", "active");
            if (st.equals("completed")) { past.add(o); continue; }
            int cmp = o.optString("date").compareTo(today);
            if (cmp == 0) todayL.add(o); else if (cmp > 0) future.add(o); else past.add(o);
        }
        todayL.sort((x, y) -> x.optString("time").compareTo(y.optString("time")));
        future.sort((x, y) -> (x.optString("date") + x.optString("time")).compareTo(y.optString("date") + y.optString("time")));
        past.sort((x, y) -> (y.optString("date") + y.optString("time")).compareTo(x.optString("date") + x.optString("time")));
        heading("📌 Aujourd'hui");
        if (todayL.isEmpty()) paragraph("Aucun rendez-vous aujourd'hui.");
        else for (JSONObject a : todayL) addApptCard(a, true);
        if (!future.isEmpty()) {
            heading("À venir");
            String lastDate = "";
            for (JSONObject a : future) { String d = a.optString("date"); if (!d.equals(lastDate)) { lastDate = d; TextView h = text(dayHeader(d), 15, cPrimary); h.setPadding(dp(4), dp(14), dp(4), dp(6)); content.addView(h); } addApptCard(a, false); }
        }
        if (!past.isEmpty()) {
            secondary((agendaShowPast ? "▾ Masquer" : "▸ Voir") + " les rendez-vous passés et l'historique (" + past.size() + ")", () -> { agendaShowPast = !agendaShowPast; showAgenda(); });
            if (agendaShowPast) for (JSONObject a : past) addApptCard(a, false);
        }
    }
    private String dayHeader(String ymd) {
        try {
            String[] p = ymd.split("-");
            Calendar c = Calendar.getInstance(); c.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]));
            String[] days = {"dimanche", "lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi"};
            String[] months = {"janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre"};
            String dayName = days[c.get(Calendar.DAY_OF_WEEK) - 1];
            return dayName.substring(0, 1).toUpperCase(Locale.FRANCE) + dayName.substring(1) + " " + Integer.parseInt(p[2]) + " " + months[Integer.parseInt(p[1]) - 1] + " " + p[0];
        } catch (Exception e) { return Store.fmtDate(ymd); }
    }
    private void addApptCard(JSONObject a) { addApptCard(a, false); }
    private void addApptCard(final JSONObject a, boolean highlight) {
        LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setBackground(highlight ? roundedBorder(0xFFFFFFFF, 0xFFC2912F, dp(16), dp(3)) : roundedBg(0xFFFFFFFF, dp(16))); card.setElevation(dp(1)); card.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.setMargins(0, dp(4), 0, dp(4)); content.addView(card, cp);
        final boolean perso = a.optBoolean("perso");
        String st = a.optString("status", "active");
        boolean cancelled = st.equals("cancelled");
        if (cancelled) card.setBackground(roundedBorder(0xFFFDEDEB, 0xFFC0564B, dp(16), dp(2)));
        TextView n = text((perso ? "🔸 " : "") + (a.optString("first") + " " + a.optString("last")).trim(), 16, cancelled ? 0xFFC0564B : 0xFF24312F);
        n.setTypeface(null, android.graphics.Typeface.BOLD);
        int pcolor = prestaColorOf(a);
        if (pcolor != 0 && !cancelled) {
            LinearLayout hr = new LinearLayout(this); hr.setOrientation(LinearLayout.HORIZONTAL); hr.setGravity(android.view.Gravity.CENTER_VERTICAL);
            View bar = new View(this); GradientDrawable bg = new GradientDrawable(); bg.setColor(pcolor); bg.setCornerRadius(dp(3)); bar.setBackground(bg);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(6), dp(22)); blp.setMargins(0, 0, dp(8), 0); hr.addView(bar, blp);
            hr.addView(n); card.addView(hr);
        } else card.addView(n);
        String meta;
        String et = a.optString("endTime");
        if (perso) {
            String ex = a.optString("extra");
            String ed = a.optString("endDate");
            String span;
            if (!ed.isEmpty() && !ed.equals(a.optString("date"))) span = "du " + Store.fmtDate(a.optString("date")) + " " + a.optString("time") + " au " + Store.fmtDate(ed) + (et.isEmpty() ? "" : " " + et);
            else span = Store.fmtDate(a.optString("date")) + " de " + a.optString("time") + (et.isEmpty() ? "" : " à " + et);
            meta = span + " · " + (st.equals("cancelled") ? "Annulé" : "Événement perso") + (ex.isEmpty() ? "" : "\n" + ex);
        } else {
            String base = a.optBoolean("moved") ? "Déplacé" : (a.optBoolean("confirmed") ? "Confirmé" : "Non confirmé");
            String remPart = a.optBoolean("reminder") ? "Rappel envoyé" : (a.optBoolean("reminderSent") ? "Sans rappel" : "Rappel programmé");
            String stLabel = st.equals("cancelled") ? "Annulé" : st.equals("completed") ? "Terminé" : base + " · " + remPart;
            String endSuffix = (!et.isEmpty() && !et.equals(a.optString("time"))) ? " → " + et : "";
            String pres = a.optString("prestation");
            String presLine = pres.isEmpty() ? "" : "\n🏷️ " + pres + (a.optInt("durationMin", 0) > 0 ? " (" + Store.fmtDuree(a.optInt("durationMin")) + ")" : "");
            meta = Store.fmtDate(a.optString("date")) + " à " + a.optString("time") + endSuffix + " · " + a.optString("phone") + "\n" + stLabel + presLine;
        }
        card.addView(text(meta, 12, cancelled ? 0xFFC0564B : 0xFF687673));
        java.util.ArrayList<Button> chips = new java.util.ArrayList<>();
        if (!perso && !cancelled) {
            chips.add(chipC("SMS confirmation", 0xFF2E9E5B, 0xFFFFFFFF, () -> { String tpl = a.optString("prestation").isEmpty() ? Store.confirmText(this) : Store.confirmPrestaText(this); if (sendSmsNow(a.optString("phone"), Store.buildMessage(tpl, a), a.optString("first") + " " + a.optString("last"), "Confirmation")) { try { a.put("confirmed", true); } catch (Exception e) {} Store.updateAppt(this, a); Toast.makeText(this, "SMS de confirmation envoyé.", Toast.LENGTH_SHORT).show(); refreshCurrent(); } }));
            chips.add(chip("SMS rappel", () -> { if (sendSmsNow(a.optString("phone"), Store.buildMessage(Store.remindText(this), a), a.optString("first") + " " + a.optString("last"), "Rappel")) { try { a.put("reminderSent", true); a.put("reminder", true); } catch (Exception e) {} Store.cancelReminder(this, a.optString("id")); Store.updateAppt(this, a); Toast.makeText(this, "SMS de rappel envoyé.", Toast.LENGTH_SHORT).show(); refreshCurrent(); } }));
        }
        if (perso && !cancelled) chips.add(chipC("✏️ Modifier", 0xFFE0801E, 0xFFFFFFFF, () -> showAddPerso(a.optString("date"), a)));
        if (!perso && !cancelled) chips.add(chipC("✏️ Modifier", 0xFFE0801E, 0xFFFFFFFF, () -> showEditAppt(a)));
        if (!cancelled) chips.add(chipC("Déplacer", 0xFF2F6FB0, 0xFFFFFFFF, () -> moveAppt(a)));
        if (!cancelled) chips.add(chipC("Annuler", 0xFFF2C200, 0xFF3A2E00, () -> cancelAppt(a)));
        Button del = chip("Supprimer", () -> confirmDelete(a)); del.setTextColor(0xFFFFFFFF); del.setBackgroundColor(0xFFC0564B); chips.add(del);
        LinearLayout gridRow = null;
        for (int ci = 0; ci < chips.size(); ci++) {
            if (ci % 2 == 0) { gridRow = new LinearLayout(this); gridRow.setOrientation(LinearLayout.HORIZONTAL); LinearLayout.LayoutParams grp = new LinearLayout.LayoutParams(-1, -2); grp.setMargins(0, dp(2), 0, 0); card.addView(gridRow, grp); }
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, dp(52), 1f); bp.setMargins(dp(3), dp(4), dp(3), 0); gridRow.addView(chips.get(ci), bp);
        }
        if (gridRow != null && chips.size() % 2 != 0) { View sp = new View(this); gridRow.addView(sp, new LinearLayout.LayoutParams(0, dp(52), 1f)); }
    }
    private Button chipC(String label, int bg, int fg, Runnable run) { Button b = chip(label, run); b.setBackgroundColor(bg); b.setTextColor(fg); return b; }
    private Button chip(String label, Runnable run) {
        Button b = new Button(this); b.setText(label); b.setAllCaps(false); b.setTextSize(11); b.setTextColor(cPrimary); b.setBackgroundColor(cLight);
        b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0); b.setPadding(dp(6), dp(2), dp(6), dp(2));
        b.setMaxLines(2); b.setLineSpacing(0, 0.95f); b.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(44)); p.setMargins(dp(3), dp(4), dp(3), 0); b.setLayoutParams(p);
        b.setOnClickListener(v -> run.run()); return b;
    }
    private void cancelAppt(final JSONObject a) {
        final boolean perso = a.optBoolean("perso");
        final String phone = a.optString("phone");
        final Runnable doCancel = () -> { try { a.put("status", "cancelled"); } catch (Exception e) { /* ignore */ } Store.cancelReminder(this, a.optString("id")); Store.cancelNotify(this, a.optString("id")); Store.updateAppt(this, a); refreshCurrent(); };
        if (perso || phone.isEmpty()) { doCancel.run(); Toast.makeText(this, "Rendez-vous annulé.", Toast.LENGTH_SHORT).show(); return; }
        new AlertDialog.Builder(this).setTitle("Annuler ce rendez-vous ?")
                .setMessage("Prévenir « " + (a.optString("first") + " " + a.optString("last")).trim() + " » par un SMS d'annulation ?")
                .setPositiveButton("Oui, prévenir par SMS", (d, w) -> {
                    boolean ok = sendSmsNow(phone, Store.buildMessage(Store.cancelText(this), a), (a.optString("first") + " " + a.optString("last")).trim(), "Annulation");
                    doCancel.run();
                    Toast.makeText(this, ok ? "Rendez-vous annulé. SMS envoyé." : "Rendez-vous annulé.", Toast.LENGTH_LONG).show();
                })
                .setNeutralButton("Sans SMS", (d, w) -> { doCancel.run(); Toast.makeText(this, "Rendez-vous annulé (sans SMS).", Toast.LENGTH_SHORT).show(); })
                .setNegativeButton("Retour", null)
                .show();
    }
    private void editPrestation(final JSONObject existing) {
        LinearLayout form = new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(20), dp(8), dp(20), 0);
        final EditText name = new EditText(this); name.setHint("Nom de la prestation (ex. Séance de TCC)"); if (existing != null) name.setText(existing.optString("name")); form.addView(name);
        TextView dl = text("Durée :", 13, 0xFF687673); dl.setPadding(dp(2), dp(10), dp(2), dp(2)); form.addView(dl);
        final Spinner durSpin = new Spinner(this); durSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, durLabels())); form.addView(durSpin);
        int di = durIndexOf(existing != null ? existing.optInt("min", 60) : 60); if (di < 0) di = durIndexOf(60); durSpin.setSelection(di);
        TextView pl = text("Tarif en € (facultatif, 0 = non affiché) :", 13, 0xFF687673); pl.setPadding(dp(2), dp(10), dp(2), dp(2)); form.addView(pl);
        final EditText price = new EditText(this); price.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL); price.setHint("ex. 60"); if (existing != null && existing.optDouble("price", 0) > 0) price.setText(Store.fmtPrix(existing.optDouble("price")).replace(" €", "")); form.addView(price);
        TextView cl = text("Couleur (repère dans l'agenda et le calendrier) :", 13, 0xFF687673); cl.setPadding(dp(2), dp(10), dp(2), dp(2)); form.addView(cl);
        final int[] selColor = { existing != null ? existing.optInt("color", PRESTA_COLORS[0]) : PRESTA_COLORS[0] };
        final View[] sw = new View[PRESTA_COLORS.length];
        final Runnable redraw = () -> { for (int i = 0; i < sw.length; i++) { GradientDrawable g = new GradientDrawable(); g.setColor(PRESTA_COLORS[i]); g.setCornerRadius(dp(8)); if (PRESTA_COLORS[i] == selColor[0]) g.setStroke(dp(3), 0xFF24312F); sw[i].setBackground(g); } };
        LinearLayout colRow = new LinearLayout(this); colRow.setOrientation(LinearLayout.HORIZONTAL); colRow.setPadding(dp(2), dp(2), dp(2), dp(2));
        for (int i = 0; i < PRESTA_COLORS.length; i++) { final int idx = i; View v = new View(this); sw[i] = v; LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(32)); lp.setMargins(dp(3), dp(2), dp(3), dp(2)); v.setLayoutParams(lp); v.setOnClickListener(x -> { selColor[0] = PRESTA_COLORS[idx]; redraw.run(); }); colRow.addView(v); }
        HorizontalScrollView hsv = new HorizontalScrollView(this); hsv.setHorizontalScrollBarEnabled(false); hsv.addView(colRow); form.addView(hsv);
        redraw.run();
        new AlertDialog.Builder(this).setTitle(existing == null ? "Ajouter une prestation" : "Modifier la prestation").setView(form).setNegativeButton("Annuler", null)
                .setPositiveButton("Enregistrer", (d, w) -> {
                    String nm = name.getText().toString().trim(); if (nm.isEmpty()) { Toast.makeText(this, "Indiquez un nom.", Toast.LENGTH_LONG).show(); return; }
                    int min = DUR_MIN[durSpin.getSelectedItemPosition()];
                    double pr = 0; try { String s = price.getText().toString().trim().replace(",", "."); if (!s.isEmpty()) pr = Double.parseDouble(s); } catch (Exception e) { /* ignore */ }
                    final double prf = pr;
                    try {
                        JSONArray arr = Store.prestations(this);
                        if (existing == null) arr.put(Store.presta(nm, min, selColor[0], prf));
                        else { for (int i = 0; i < arr.length(); i++) { JSONObject x = arr.optJSONObject(i); if (x != null && existing.optString("id").equals(x.optString("id"))) { x.put("name", nm); x.put("min", min); x.put("color", selColor[0]); x.put("price", prf); break; } } }
                        Store.savePrestations(this, arr);
                        Toast.makeText(this, "Prestation enregistrée.", Toast.LENGTH_SHORT).show();
                        showSettings();
                    } catch (Exception e) { Toast.makeText(this, "Erreur : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
                }).show();
    }
    private void deletePrestation(final String id) {
        new AlertDialog.Builder(this).setTitle("Supprimer cette prestation ?").setNegativeButton("Annuler", null)
                .setPositiveButton("Supprimer", (d, w) -> {
                    JSONArray arr = Store.prestations(this); JSONArray keep = new JSONArray();
                    for (int i = 0; i < arr.length(); i++) { JSONObject x = arr.optJSONObject(i); if (x != null && !id.equals(x.optString("id"))) keep.put(x); }
                    Store.savePrestations(this, keep); Toast.makeText(this, "Prestation supprimée.", Toast.LENGTH_SHORT).show(); showSettings();
                }).show();
    }
    private void showEditAppt(final JSONObject a) {
        content.removeAllViews();
        heading("Modifier le rendez-vous");
        secondary("← Retour", this::refreshCurrent);
        addLast = field("Nom"); addLast.setText(a.optString("last"));
        addFirst = field("Prénom"); addFirst.setText(a.optString("first"));
        addPhone = field("Téléphone (06…)"); addPhone.setInputType(android.text.InputType.TYPE_CLASS_PHONE); addPhone.setText(a.optString("phone"));
        TextView civLbl = text("Civilité (pour écrire au nom dans les SMS)", 14, 0xFFB07A1E); civLbl.setTypeface(null, android.graphics.Typeface.BOLD); civLbl.setPadding(dp(4), dp(10), dp(4), dp(2)); content.addView(civLbl);
        final String[] civLabels = {"— (prénom seul)", "Monsieur", "Madame"};
        final Spinner civSpin = new Spinner(this); civSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, civLabels)); civSpin.setBackground(roundedBorder(cLight, 0xFFC2912F, dp(10), dp(2))); civSpin.setSelection(civToIndex(a.optString("civ"))); content.addView(civSpin, new LinearLayout.LayoutParams(-1, dp(48)));
        addDate = a.optString("date"); addTime = a.optString("time", "10:00"); addPrestation = a.optString("prestation");
        addDurMin = a.optInt("durationMin", 0) > 0 ? a.optInt("durationMin") : 60;
        addEndTime = !a.optString("endTime").isEmpty() ? a.optString("endTime") : addMinutes(addTime, addDurMin);
        final Button dateBtn = secondary("Date : " + Store.fmtDate(addDate), null);
        dateBtn.setOnClickListener(v -> { Calendar c = Calendar.getInstance(); try { String[] s = addDate.split("-"); c.set(Integer.parseInt(s[0]), Integer.parseInt(s[1]) - 1, Integer.parseInt(s[2])); } catch (Exception e) {} new DatePickerDialog(this, (dp, y, m, d) -> { addDate = String.format(Locale.FRANCE, "%04d-%02d-%02d", y, m + 1, d); dateBtn.setText("Date : " + Store.fmtDate(addDate)); }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show(); });
        final Button[] endBtnH = {null}; final boolean[] sync = {false};
        final Button timeBtn = secondary("Heure de début : " + addTime, null);
        timeBtn.setOnClickListener(v -> { String[] p = addTime.split(":"); new TimePickerDialog(this, (tp, h, min) -> { addTime = String.format(Locale.FRANCE, "%02d:%02d", h, min); timeBtn.setText("Heure de début : " + addTime); addEndTime = addMinutes(addTime, addDurMin); if (endBtnH[0] != null) endBtnH[0].setText("Heure de fin : " + addEndTime); }, Integer.parseInt(p[0]), Integer.parseInt(p[1]), true).show(); });
        final JSONArray prestas = Store.prestations(this);
        TextView presLbl = text("🏷️ Prestation (facultatif)", 13, 0xFFB07A1E); presLbl.setTypeface(null, android.graphics.Typeface.BOLD); presLbl.setPadding(dp(4), dp(8), dp(4), dp(2)); content.addView(presLbl);
        final ArrayList<String> presLabels = new ArrayList<>(); presLabels.add("— Aucune —");
        int presSel = 0;
        for (int i = 0; i < prestas.length(); i++) { JSONObject p = prestas.optJSONObject(i); if (p != null) { presLabels.add(p.optString("name") + " (" + Store.fmtDuree(p.optInt("min")) + ")"); if (!addPrestation.isEmpty() && addPrestation.equals(p.optString("name"))) presSel = i + 1; } }
        final Spinner presSpin = new Spinner(this); presSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, presLabels)); presSpin.setBackground(roundedBorder(cLight, 0xFFC2912F, dp(10), dp(2))); content.addView(presSpin, new LinearLayout.LayoutParams(-1, dp(48)));
        content.addView(text("Durée (ou choisissez l'heure de fin) :", 13, cPrimary));
        final Spinner durSpin = new Spinner(this); durSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, durLabels())); content.addView(durSpin, new LinearLayout.LayoutParams(-1, dp(48)));
        { int di = durIndexOf(addDurMin); if (di >= 0) durSpin.setSelection(di); }
        final Button endBtn = secondary("Heure de fin : " + addEndTime, null); endBtnH[0] = endBtn;
        durSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> av, View v, int pos, long id) { if (sync[0]) return; addDurMin = DUR_MIN[pos]; addEndTime = addMinutes(addTime, addDurMin); endBtn.setText("Heure de fin : " + addEndTime); }
            public void onNothingSelected(AdapterView<?> av) {}
        });
        endBtn.setOnClickListener(v -> { String[] p = addEndTime.split(":"); new TimePickerDialog(this, (tp, h, min) -> { addEndTime = String.format(Locale.FRANCE, "%02d:%02d", h, min); endBtn.setText("Heure de fin : " + addEndTime); int diff = minutesDiff(addTime, addEndTime); if (diff <= 0) diff = 15; addDurMin = diff; int di = durIndexOf(addDurMin); sync[0] = true; if (di >= 0) durSpin.setSelection(di); sync[0] = false; }, Integer.parseInt(p[0]), Integer.parseInt(p[1]), true).show(); });
        presSpin.setSelection(presSel);
        presSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> av, View v, int pos, long id) {
                if (pos == 0) { addPrestation = ""; return; }
                JSONObject p = prestas.optJSONObject(pos - 1); if (p == null) return;
                addPrestation = p.optString("name"); addDurMin = p.optInt("min", 60); addEndTime = addMinutes(addTime, addDurMin);
                int di = durIndexOf(addDurMin); sync[0] = true; if (di >= 0) durSpin.setSelection(di); sync[0] = false;
                endBtn.setText("Heure de fin : " + addEndTime);
            }
            public void onNothingSelected(AdapterView<?> av) {}
        });
        final EditText extra = field("Précision (facultatif)"); extra.setText(a.optString("extra"));
        action("Enregistrer les modifications", () -> {
            String nl = addLast.getText().toString().trim(), nf = addFirst.getText().toString().trim(), np = addPhone.getText().toString().trim();
            if (nl.isEmpty() && nf.isEmpty()) { Toast.makeText(this, "Indiquez un nom ou un prénom.", Toast.LENGTH_LONG).show(); return; }
            if (addDate.isEmpty()) { Toast.makeText(this, "Choisissez une date.", Toast.LENGTH_LONG).show(); return; }
            try {
                a.put("last", nl); a.put("first", nf); a.put("phone", np); a.put("civ", civFromIndex(civSpin.getSelectedItemPosition()));
                a.put("date", addDate); a.put("time", addTime); a.put("endTime", addEndTime); a.put("endDate", addDate); a.put("durationMin", addDurMin); a.put("prestation", addPrestation); a.put("extra", extra.getText().toString().trim());
                JSONObject pp = prestaByName(addPrestation); a.put("prestaColor", pp != null ? pp.optInt("color", 0) : 0);
                Store.updateAppt(this, a);
                Store.cancelReminder(this, a.optString("id")); Store.scheduleReminder(this, a);
                Store.cancelNotify(this, a.optString("id")); Store.scheduleNotify(this, a);
                Toast.makeText(this, "Rendez-vous modifié.", Toast.LENGTH_SHORT).show();
                refreshCurrent();
            } catch (Exception e) { Toast.makeText(this, "Erreur : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
        });
    }
    private void confirmDelete(final JSONObject a) {
        new AlertDialog.Builder(this).setTitle("Supprimer ?").setMessage("Supprimer définitivement ce rendez-vous ?").setNegativeButton("Annuler", null)
                .setPositiveButton("Supprimer", (d, w) -> {
                    Store.cancelReminder(this, a.optString("id")); Store.cancelNotify(this, a.optString("id"));
                    JSONArray ap = Store.appts(this); JSONArray keep = new JSONArray();
                    for (int i = 0; i < ap.length(); i++) { JSONObject o = ap.optJSONObject(i); if (o != null && !a.optString("id").equals(o.optString("id"))) keep.put(o); }
                    Store.saveAppts(this, keep); refreshCurrent();
                }).show();
    }

    // ---------------- Clients ----------------
    private void showClients() {
        setTab("Clients"); currentClient = null;
        heading("Répertoire des clients");
        paragraph("Appuyez sur un client pour voir ses rendez-vous, en reprendre un, ou en déplacer un.");
        secondary("➕ Ajouter des contacts à mon répertoire (depuis le téléphone)", this::syncContacts);
        final JSONArray people = Store.people(this);
        if (people.length() == 0) { paragraph("Aucun client pour l'instant. Créez un rendez-vous en choisissant un contact du téléphone."); return; }
        final EditText search = new EditText(this); search.setHint("🔎 Rechercher un client…"); search.setSingleLine(true); search.setTextColor(0xFF24312F); search.setBackground(roundedBorder(0xFFFFFFFF, 0xFFD6DEE6, dp(12), dp(1))); search.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2); sp.setMargins(0, dp(6), 0, dp(6)); content.addView(search, sp);
        final LinearLayout listBox = new LinearLayout(this); listBox.setOrientation(LinearLayout.VERTICAL); content.addView(listBox, new LinearLayout.LayoutParams(-1, -2));
        renderClientList(listBox, people, "");
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) { renderClientList(listBox, people, s.toString()); }
            public void afterTextChanged(android.text.Editable e) {}
        });
    }
    private void renderClientList(LinearLayout box, JSONArray people, String query) {
        box.removeAllViews();
        String q = query == null ? "" : query.toLowerCase(Locale.ROOT).trim();
        String qp = normPhone(q);
        int shown = 0;
        for (int i = 0; i < people.length(); i++) {
            final JSONObject p = people.optJSONObject(i); if (p == null) continue;
            String label = (p.optString("last") + " " + p.optString("first")).trim();
            if (!q.isEmpty() && !label.toLowerCase(Locale.ROOT).contains(q) && (qp.isEmpty() || !normPhone(p.optString("phone")).contains(qp))) continue;
            LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setBackground(roundedBg(0xFFFFFFFF, dp(16))); card.setElevation(dp(1)); card.setPadding(dp(12), dp(10), dp(12), dp(10));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.setMargins(0, dp(3), 0, dp(3)); box.addView(card, cp);
            card.addView(text(p.optString("last") + " " + p.optString("first"), 15, 0xFF24312F));
            card.addView(text(p.optString("phone") + "   ›   voir ses rendez-vous", 12, 0xFF687673));
            card.setOnClickListener(v -> showClientDetail(p));
            shown++;
        }
        if (shown == 0) box.addView(text("Aucun client trouvé.", 13, 0xFF687673));
    }
    private void showClientDetail(final JSONObject p) {
        setTab("Clients"); currentClient = p;
        heading((p.optString("last") + " " + p.optString("first")).trim());
        secondary("← Retour aux clients", this::showClients);
        paragraph("Téléphone : " + p.optString("phone"));
        if (!p.optString("note").isEmpty()) {
            TextView nt = text("📝 " + p.optString("note"), 14, 0xFF445B55);
            nt.setBackground(roundedBg(0xFFFFF6E0, dp(10))); nt.setPadding(dp(12), dp(10), dp(12), dp(10));
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            nlp.setMargins(dp(4), dp(2), dp(4), dp(8)); nt.setLayoutParams(nlp); content.addView(nt);
        }
        action("↩️ Reprendre un rendez-vous", () -> showAddForClient(p.optString("last"), p.optString("first"), p.optString("phone")));
        secondary("✏️ Modifier ce client", () -> editClient(p));
        if (!p.optString("phone").isEmpty()) secondary("📞 Appeler", () -> { try { startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + p.optString("phone")))); } catch (Exception e) { Toast.makeText(this, "Impossible d'ouvrir le téléphone.", Toast.LENGTH_SHORT).show(); } });
        secondary("🗑️ Supprimer ce client du répertoire", () -> deleteClient(p));
        {
            String today0 = todayYmd(); JSONArray ap0 = Store.appts(this); String ph0 = normPhone(p.optString("phone"));
            int past = 0; String lastVisit = ""; double caClient = 0;
            for (int i = 0; i < ap0.length(); i++) {
                JSONObject a = ap0.optJSONObject(i); if (a == null || a.optBoolean("perso")) continue;
                if (ph0.isEmpty() || !normPhone(a.optString("phone")).equals(ph0)) continue;
                if (a.optString("status", "active").equals("cancelled")) continue;
                String d = a.optString("date"); if (d.compareTo(today0) <= 0) { past++; caClient += apptPrice(a); if (d.compareTo(lastVisit) > 0) lastVisit = d; }
            }
            TextView summary = text("📈 " + past + " séance(s) passée(s)" + (lastVisit.isEmpty() ? "" : " · dernière le " + Store.fmtDate(lastVisit)) + " · CA généré : " + fmtCA(caClient), 13, 0xFF445B55);
            summary.setBackground(roundedBg(cLight, dp(10))); summary.setPadding(dp(12), dp(10), dp(12), dp(10));
            LinearLayout.LayoutParams smlp = new LinearLayout.LayoutParams(-1, -2); smlp.setMargins(dp(4), dp(6), dp(4), dp(4)); summary.setLayoutParams(smlp); content.addView(summary);
        }
        heading("Ses rendez-vous (pris, déplacés, annulés)");
        JSONArray ap = Store.appts(this);
        ArrayList<JSONObject> list = new ArrayList<>();
        String ph = normPhone(p.optString("phone"));
        for (int i = 0; i < ap.length(); i++) { JSONObject a = ap.optJSONObject(i); if (a == null) continue; if (!ph.isEmpty() && normPhone(a.optString("phone")).equals(ph)) list.add(a); }
        list.sort((x, y) -> (y.optString("date") + y.optString("time")).compareTo(x.optString("date") + x.optString("time")));
        if (list.isEmpty()) paragraph("Aucun rendez-vous pour ce client.");
        for (JSONObject a : list) addApptCard(a);
    }
    private void showAddForClient(String last, String first, String phone) { prefillLast = last; prefillFirst = first; prefillPhone = phone; showAdd(); }
    private void deleteClient(final JSONObject p) {
        new AlertDialog.Builder(this).setTitle("Supprimer ce client ?").setMessage("Retirer « " + (p.optString("first") + " " + p.optString("last")).trim() + " » de votre répertoire ?\n\n(Ses rendez-vous déjà enregistrés resteront dans l'agenda.)").setNegativeButton("Annuler", null)
                .setPositiveButton("Supprimer", (d, w) -> {
                    JSONArray people = Store.people(this); JSONArray keep = new JSONArray();
                    for (int i = 0; i < people.length(); i++) { JSONObject x = people.optJSONObject(i); if (x != null && !p.optString("id").equals(x.optString("id"))) keep.put(x); }
                    Store.savePeople(this, keep);
                    Toast.makeText(this, "Client retiré du répertoire.", Toast.LENGTH_SHORT).show();
                    showClients();
                }).show();
    }
    private void editClient(final JSONObject p) {
        LinearLayout form = new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(20), dp(8), dp(20), 0);
        final EditText last = new EditText(this); last.setText(p.optString("last")); last.setHint("Nom"); form.addView(last);
        final EditText first = new EditText(this); first.setText(p.optString("first")); first.setHint("Prénom"); form.addView(first);
        final EditText phone = new EditText(this); phone.setText(p.optString("phone")); phone.setHint("Téléphone"); phone.setInputType(android.text.InputType.TYPE_CLASS_PHONE); form.addView(phone);
        final String[] civLabels = {"— (prénom seul)", "Monsieur", "Madame"};
        final Spinner civSpin = new Spinner(this); civSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, civLabels)); civSpin.setSelection(civToIndex(p.optString("civ"))); form.addView(civSpin);
        final EditText note = new EditText(this); note.setText(p.optString("note")); note.setHint("Note (préférences, contexte, infos utiles…)"); note.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE); note.setMinLines(2); note.setGravity(android.view.Gravity.TOP); form.addView(note);
        new AlertDialog.Builder(this).setTitle("Modifier le client").setView(form).setNegativeButton("Annuler", null)
                .setPositiveButton("Enregistrer", (d, w) -> {
                    try {
                        String nl = last.getText().toString().trim(), nf = first.getText().toString().trim(), np = phone.getText().toString().trim();
                        if (nl.isEmpty() && nf.isEmpty()) { Toast.makeText(this, "Indiquez au moins un nom ou un prénom.", Toast.LENGTH_LONG).show(); return; }
                        String civ = civFromIndex(civSpin.getSelectedItemPosition());
                        String nn = note.getText().toString().trim();
                        JSONArray people = Store.people(this);
                        for (int i = 0; i < people.length(); i++) { JSONObject x = people.optJSONObject(i); if (x != null && p.optString("id").equals(x.optString("id"))) { x.put("last", nl); x.put("first", nf); x.put("phone", np); x.put("civ", civ); x.put("note", nn); break; } }
                        Store.savePeople(this, people);
                        // Répercuter sur les rendez-vous de ce client (donc sur les rappels déjà programmés / en attente)
                        String oldPhone = p.optString("phone");
                        if (!normPhone(oldPhone).isEmpty()) {
                            JSONArray appts = Store.appts(this); boolean aChanged = false;
                            for (int i = 0; i < appts.length(); i++) {
                                JSONObject x = appts.optJSONObject(i); if (x == null || x.optBoolean("perso")) continue;
                                if (normPhone(x.optString("phone")).equals(normPhone(oldPhone))) { x.put("first", nf); x.put("last", nl); x.put("civ", civ); x.put("phone", np); aChanged = true; }
                            }
                            if (aChanged) Store.saveAppts(this, appts);
                        }
                        p.put("last", nl); p.put("first", nf); p.put("phone", np); p.put("civ", civ); p.put("note", nn);
                        Toast.makeText(this, "Client modifié.", Toast.LENGTH_SHORT).show();
                        showClientDetail(p);
                    } catch (Exception e) { Toast.makeText(this, "Erreur : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
                }).show();
    }
    // ---------------- SMS groupé ----------------
    private void showGroup() {
        setTab("SMS");
        heading("SMS à plusieurs");
        secondary("← Retour au SMS simple", () -> { saveGroupMsg(); showSmsFree(); });
        paragraph("Ajoutez des contacts, écrivez un message : il part à chacun avec son prénom. Sans photo, l'envoi est automatique. Avec photo, l'app ouvre Messages pour chaque personne (vous tapez Envoyer).");
        action("🔎 Rechercher / cocher dans mes contacts", this::openGroupSearch);
        content.addView(text(groupRecipients.size() + " destinataire(s) :", 13, 0xFF687673));
        for (int i = 0; i < groupRecipients.size(); i++) {
            final int idx = i; final String[] rc = groupRecipients.get(i);
            LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(0, dp(2), 0, dp(2));
            TextView t = text(rc[0] + " · " + rc[1], 14, 0xFF24312F); row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            if (groupPhoto != null) { Button open = chipBtn("Ouvrir Messages"); open.setOnClickListener(v -> openPhotoComposer(rc[0], rc[1])); row.addView(open); }
            Button rm = chipBtn("✕"); rm.setTextColor(0xFF963C32); rm.setOnClickListener(v -> { saveGroupMsg(); groupRecipients.remove(idx); showGroup(); }); row.addView(rm);
            content.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        final Switch sw = new Switch(this); sw.setText("Commencer par « Bonjour <prénom>, »"); sw.setChecked(groupGreeting); sw.setPadding(dp(4), dp(10), dp(4), dp(4)); sw.setOnCheckedChangeListener((b, ch) -> groupGreeting = ch); content.addView(sw);
        content.addView(text("Message (astuce : {prenom} = le prénom)", 13, 0xFF687673));
        groupMsgField = new EditText(this); groupMsgField.setHint("Votre message…"); groupMsgField.setMinLines(3); groupMsgField.setText(groupMessage); content.addView(groupMsgField, new LinearLayout.LayoutParams(-1, -2));
        if (groupPhoto != null) {
            action("📨 Envoyer la photo à tous en une fois", this::sendPhotoToAll);
            paragraph("« En une fois » = un seul message de groupe, même texte pour tous (sans le prénom). Sinon, pour un texte personnalisé, appuyez sur « Ouvrir Messages » à côté de chaque personne.");
            secondary("Retirer la photo", () -> { saveGroupMsg(); groupPhoto = null; showGroup(); });
        } else {
            secondary("📷 Ajouter une photo (affiche)", this::pickGroupPhoto);
            action("Envoyer le texte à tous (" + groupRecipients.size() + ")", this::confirmSendGroupText);
        }
    }
    private Button chipBtn(String label) { Button b = new Button(this); b.setText(label); b.setAllCaps(false); b.setTextSize(12); b.setTextColor(cPrimary); b.setBackground(roundedBg(cLight, dp(14))); b.setMinWidth(0); b.setMinimumWidth(0); b.setPadding(dp(12), dp(2), dp(12), dp(2)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(38)); p.setMargins(dp(3), 0, 0, 0); b.setLayoutParams(p); return b; }
    private void saveGroupMsg() { if (groupMsgField != null) groupMessage = groupMsgField.getText().toString(); }
    private void pickGroupContact() { saveGroupMsg(); try { Intent i = new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI); startActivityForResult(i, REQ_PICK_GROUP); } catch (Exception e) { Toast.makeText(this, "Impossible d'ouvrir les contacts.", Toast.LENGTH_LONG).show(); } }
    private void pickGroupPhoto() {
        saveGroupMsg();
        try {
            Intent i;
            if (Build.VERSION.SDK_INT >= 33) { i = new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES); i.setType("image/*"); }
            else { i = new Intent(Intent.ACTION_GET_CONTENT); i.setType("image/*"); i.addCategory(Intent.CATEGORY_OPENABLE); }
            startActivityForResult(i, REQ_PICK_PHOTO);
        } catch (Exception e) {
            try { Intent i2 = new Intent(Intent.ACTION_GET_CONTENT); i2.setType("image/*"); startActivityForResult(Intent.createChooser(i2, "Choisir une image"), REQ_PICK_PHOTO); }
            catch (Exception e2) { Toast.makeText(this, "Impossible d'ouvrir les images.", Toast.LENGTH_LONG).show(); }
        }
    }
    private String buildGroupMessage(String first) {
        String b = groupMessage == null ? "" : groupMessage;
        boolean hasVar = b.contains("{prenom}");
        b = b.replace("{prenom}", first);
        if (groupGreeting && !hasVar) b = "Bonjour " + first + ", " + b;
        return b.trim();
    }
    private void confirmSendGroupText() {
        saveGroupMsg();
        if (groupRecipients.isEmpty()) { Toast.makeText(this, "Ajoutez au moins un contact.", Toast.LENGTH_LONG).show(); return; }
        if (groupMessage.trim().isEmpty()) { Toast.makeText(this, "Écrivez un message.", Toast.LENGTH_LONG).show(); return; }
        if (!hasSms()) { requestPerms(); return; }
        new AlertDialog.Builder(this).setTitle("Envoyer à " + groupRecipients.size() + " personne(s) ?")
                .setMessage("Exemple pour « " + groupRecipients.get(0)[0] + " » :\n\n" + buildGroupMessage(groupRecipients.get(0)[0]))
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Envoyer", (d, w) -> {
                    int sent = 0, fail = 0;
                    for (String[] rc : groupRecipients) { try { Store.sendSms(this, rc[1], buildGroupMessage(rc[0]), rc[0], "Groupé"); sent++; } catch (Exception e) { fail++; } }
                    Toast.makeText(this, sent + " SMS envoyé(s)" + (fail > 0 ? ", " + fail + " échec(s)." : "."), Toast.LENGTH_LONG).show();
                }).show();
    }
    private void openPhotoComposer(String first, String phone) {
        try {
            Intent i = new Intent(Intent.ACTION_SEND); i.setType("image/*");
            i.putExtra(Intent.EXTRA_STREAM, groupPhoto);
            i.putExtra(Intent.EXTRA_TEXT, buildGroupMessage(first));
            i.putExtra("sms_body", buildGroupMessage(first));
            i.putExtra("address", phone);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            String pkg = android.provider.Telephony.Sms.getDefaultSmsPackage(this);
            if (pkg != null) i.setPackage(pkg);
            startActivity(i);
            Store.logAffiche(this, first, phone, "Affiche groupée", buildGroupMessage(first), groupPhotoPath);
        } catch (Exception e) { Toast.makeText(this, "Impossible d'ouvrir Messages : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }
    private String buildGroupCommon() {
        String b = groupMessage == null ? "" : groupMessage;
        boolean hasVar = b.contains("{prenom}");
        b = b.replace("{prenom}", "").replace("  ", " ");
        if (groupGreeting && !hasVar) b = "Bonjour, " + b;
        return b.trim();
    }
    private void sendPhotoToAll() {
        saveGroupMsg();
        if (groupRecipients.isEmpty()) { Toast.makeText(this, "Ajoutez des contacts.", Toast.LENGTH_LONG).show(); return; }
        StringBuilder addr = new StringBuilder();
        for (String[] rc : groupRecipients) { if (addr.length() > 0) addr.append(";"); addr.append(rc[1]); }
        try {
            Intent i = new Intent(Intent.ACTION_SEND); i.setType("image/*");
            i.putExtra(Intent.EXTRA_STREAM, groupPhoto);
            i.putExtra(Intent.EXTRA_TEXT, buildGroupCommon());
            i.putExtra("sms_body", buildGroupCommon());
            i.putExtra("address", addr.toString());
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            String pkg = android.provider.Telephony.Sms.getDefaultSmsPackage(this);
            if (pkg != null) i.setPackage(pkg);
            startActivity(i);
            for (String[] rc : groupRecipients) Store.logAffiche(this, rc[0], rc[1], "Affiche groupée", buildGroupCommon(), groupPhotoPath);
        } catch (Exception e) { Toast.makeText(this, "Impossible d'ouvrir Messages : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }
    private void openGroupSearch() {
        saveGroupMsg();
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) { requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, REQ_CONTACTS_PERM); return; }
        loadAllContacts();
        showGroupPicker();
    }
    private void loadAllContacts() {
        allContacts.clear();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        try {
            android.database.Cursor c = getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER}, null, null,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC");
            if (c != null) {
                while (c.moveToNext()) {
                    String name = c.getString(0); String num = c.getString(1);
                    if (num == null) continue; String np = normPhone(num); if (np.isEmpty() || seen.contains(np)) continue; seen.add(np);
                    String first = "", last = "";
                    if (name != null) { name = name.trim(); int sp = name.indexOf(' '); if (sp > 0) { first = name.substring(0, sp); last = name.substring(sp + 1); } else first = name; }
                    allContacts.add(new String[]{first, last, num.trim()});
                }
                c.close();
            }
        } catch (Exception e) { Toast.makeText(this, "Lecture des contacts impossible : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }
    private boolean isSelected(String phone) { for (String[] rc : groupRecipients) if (normPhone(rc[1]).equals(normPhone(phone))) return true; return false; }
    private void showGroupPicker() {
        setTab("SMS");
        heading("Choisir des contacts");
        secondary("← Retour au message groupé", this::showGroup);
        paragraph(allContacts.size() + " contact(s). Tapez pour rechercher, cochez pour ajouter, décochez pour retirer.");
        final EditText search = new EditText(this); search.setHint("Rechercher un nom ou un numéro…"); search.setSingleLine(true); content.addView(search, new LinearLayout.LayoutParams(-1, -2));
        final LinearLayout listBox = new LinearLayout(this); listBox.setOrientation(LinearLayout.VERTICAL); content.addView(listBox, new LinearLayout.LayoutParams(-1, -2));
        renderPickerList(listBox, "");
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int d) {}
            public void onTextChanged(CharSequence s, int a, int b, int d) { renderPickerList(listBox, s.toString()); }
            public void afterTextChanged(android.text.Editable e) {}
        });
        action("Terminé", this::showGroup);
    }
    private void renderPickerList(LinearLayout box, String query) {
        box.removeAllViews();
        String q = query == null ? "" : query.toLowerCase(Locale.ROOT).trim();
        int shown = 0;
        for (final String[] ct : allContacts) {
            String label = (ct[0] + " " + ct[1]).trim();
            String qp = normPhone(q); if (!q.isEmpty() && !label.toLowerCase(Locale.ROOT).contains(q) && (qp.isEmpty() || !normPhone(ct[2]).contains(qp))) continue;
            CheckBox cb = new CheckBox(this); cb.setText(label + " · " + ct[2]); cb.setTextSize(14); cb.setChecked(isSelected(ct[2]));
            cb.setOnCheckedChangeListener((b, checked) -> {
                if (checked) { if (!isSelected(ct[2])) groupRecipients.add(new String[]{ct[0], ct[2]}); }
                else { for (int i = groupRecipients.size() - 1; i >= 0; i--) if (normPhone(groupRecipients.get(i)[1]).equals(normPhone(ct[2]))) groupRecipients.remove(i); }
            });
            box.addView(cb);
            shown++; if (shown >= 500) break;
        }
        if (shown == 0) { TextView t = text("Aucun contact trouvé.", 13, 0xFF687673); box.addView(t); }
    }
    private void pickContactForRdv() { pickingForSms = false; launchContactPicker(); }
    private void pickContactForSms() { pickingForSms = true; launchContactPicker(); }
    private void launchContactPicker() {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) { requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, REQ_CONTACTS_PICK); return; }
        showContactChooser();
    }
    private void showContactChooser() {
        loadAllContacts();
        if (allContacts.isEmpty()) { Toast.makeText(this, "Aucun contact avec numéro trouvé.", Toast.LENGTH_LONG).show(); return; }
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(16), dp(8), dp(16), 0);
        final EditText search = new EditText(this); search.setHint("Rechercher un nom ou un numéro…"); search.setSingleLine(true); box.addView(search);
        ScrollView sv = new ScrollView(this); final LinearLayout list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); sv.addView(list); box.addView(sv, new LinearLayout.LayoutParams(-1, dp(360)));
        final AlertDialog dlg = new AlertDialog.Builder(this).setTitle("Choisir un contact").setView(box).setNegativeButton("Fermer", null).create();
        renderChooser(list, "", dlg);
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int d) {}
            public void onTextChanged(CharSequence s, int a, int b, int d) { renderChooser(list, s.toString(), dlg); }
            public void afterTextChanged(android.text.Editable e) {}
        });
        dlg.show();
    }
    private void renderChooser(LinearLayout list, String q, final AlertDialog dlg) {
        list.removeAllViews();
        String query = q == null ? "" : q.toLowerCase(Locale.ROOT).trim();
        int shown = 0;
        for (final String[] ct : allContacts) {
            String label = (ct[0] + " " + ct[1]).trim();
            String qp = normPhone(query); if (!query.isEmpty() && !label.toLowerCase(Locale.ROOT).contains(query) && (qp.isEmpty() || !normPhone(ct[2]).contains(qp))) continue;
            TextView row = text(label + " · " + ct[2], 15, 0xFF24312F); row.setPadding(dp(6), dp(14), dp(6), dp(14));
            final String cf = ct[0], cl = ct[1], cp = ct[2];
            row.setOnClickListener(v -> { fillPicked(cf, cl, cp); dlg.dismiss(); });
            list.addView(row);
            shown++; if (shown >= 500) break;
        }
        if (shown == 0) list.addView(text("Aucun contact trouvé.", 13, 0xFF687673));
    }
    private void fillPicked(String first, String last, String phone) {
        if (pickingForSms) { if (smsFirst != null) smsFirst.setText(first); if (smsLast != null) smsLast.setText(last); if (smsPhone != null) smsPhone.setText(phone); }
        else { if (addFirst != null) addFirst.setText(first); if (addLast != null) addLast.setText(last); if (addPhone != null) addPhone.setText(phone); }
    }
    private java.io.File backupsDir() { java.io.File base = getExternalFilesDir(null); if (base == null) base = getFilesDir(); java.io.File d = new java.io.File(base, "backups"); d.mkdirs(); return d; }
    private int backupNumberOf(String name) {
        try { java.util.regex.Matcher m = java.util.regex.Pattern.compile("sauv_sms_(\\d+)\\.json").matcher(name); if (m.matches()) return Integer.parseInt(m.group(1)); } catch (Exception e) { /* ignore */ }
        return -1;
    }
    private ArrayList<java.io.File> listBackups() {
        ArrayList<java.io.File> out = new ArrayList<>();
        java.io.File[] fs = backupsDir().listFiles();
        if (fs != null) for (java.io.File f : fs) if (backupNumberOf(f.getName()) >= 0) out.add(f);
        out.sort((a, b) -> Integer.compare(backupNumberOf(b.getName()), backupNumberOf(a.getName())));
        return out;
    }
    // Sauvegarde roulante : garde les 2 plus récentes (la nouvelle + la précédente), supprime les plus anciennes.
    private int writeRollingBackup() {
        try {
            int n = Store.backupNum(this) + 1;
            java.io.File f = new java.io.File(backupsDir(), "sauv_sms_" + n + ".json");
            java.io.FileOutputStream os = new java.io.FileOutputStream(f);
            os.write(backupJson().getBytes("UTF-8")); os.close();
            Store.incBackupNum(this);
            java.io.File[] fs = backupsDir().listFiles();
            if (fs != null) for (java.io.File x : fs) { int xn = backupNumberOf(x.getName()); if (xn >= 0 && xn <= n - 2) x.delete(); }
            return n;
        } catch (Exception e) { return -1; }
    }
    private void autoBackupIfDue() {
        try {
            if (!Store.autoBackup(this)) return;
            long now = System.currentTimeMillis();
            if (now - Store.lastAutoBackup(this) < 20L * 60 * 60 * 1000) return; // ~ une fois par jour
            if (Store.appts(this).length() == 0 && Store.people(this).length() == 0) return; // rien à sauvegarder
            if (writeRollingBackup() >= 0) { Store.setLastAutoBackup(this, now); try { savePublicBackup(backupJson()); pruneDownloadBackups(3); } catch (Exception e) { /* ignore */ } }
        } catch (Exception e) { /* ignore */ }
    }
    private void exportJson() {
        int n = writeRollingBackup();
        if (n < 0) { Toast.makeText(this, "Échec de la sauvegarde.", Toast.LENGTH_LONG).show(); return; }
        Uri pub = null; try { pub = savePublicBackup(backupJson()); pruneDownloadBackups(3); } catch (Exception e) { /* ignore */ }
        Toast.makeText(this, "Sauvegarde n°" + n + " créée." + (pub != null ? " Une copie est aussi dans Téléchargements." : ""), Toast.LENGTH_LONG).show();
        showSettings();
    }
    private void importJson() {
        final ArrayList<String> labels = new ArrayList<>();
        final ArrayList<Runnable> acts = new ArrayList<>();
        final ArrayList<java.io.File> inApp = listBackups();
        final int maxN = inApp.isEmpty() ? -1 : backupNumberOf(inApp.get(0).getName());
        for (java.io.File f : inApp) {
            final java.io.File ff = f; final int bn = backupNumberOf(f.getName());
            labels.add("Dans l'appli — n°" + bn + (bn == maxN ? " (la plus récente)" : " (précédente)"));
            acts.add(() -> {
                if (bn < maxN) new AlertDialog.Builder(this).setTitle("⚠️ Sauvegarde plus récente disponible")
                        .setMessage("La sauvegarde n°" + maxN + " est plus récente que la n°" + bn + ".\n\nImporter quand même l'ancienne ?")
                        .setNegativeButton("Annuler", null).setPositiveButton("Importer l'ancienne", (dd, ww) -> importFromFile(ff)).show();
                else importFromFile(ff);
            });
        }
        for (Object[] it : findDownloadBackups()) { final Uri u = (Uri) it[0]; String nm = (String) it[1]; labels.add("Téléchargements — " + nm); acts.add(() -> importFromUri(u)); }
        labels.add("📂 Choisir un autre fichier…");
        acts.add(this::pickImportFile);
        if (labels.size() == 1) { pickImportFile(); return; }
        new AlertDialog.Builder(this).setTitle("Importer une sauvegarde")
                .setItems(labels.toArray(new String[0]), (d, which) -> acts.get(which).run()).show();
    }
    private java.util.ArrayList<Object[]> findDownloadBackups() {
        java.util.ArrayList<Object[]> out = new java.util.ArrayList<>();
        if (Build.VERSION.SDK_INT < 29) return out;
        try {
            Uri coll = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI;
            String[] proj = {android.provider.MediaStore.Downloads._ID, android.provider.MediaStore.Downloads.DISPLAY_NAME};
            String sel = android.provider.MediaStore.Downloads.DISPLAY_NAME + " LIKE ? OR " + android.provider.MediaStore.Downloads.DISPLAY_NAME + " LIKE ?";
            String[] args = {"OzEtre-sauvegarde-%", "%sauv%sms%"};
            android.database.Cursor cur = getContentResolver().query(coll, proj, sel, args, android.provider.MediaStore.Downloads.DATE_ADDED + " DESC");
            if (cur != null) {
                int ii = cur.getColumnIndexOrThrow(android.provider.MediaStore.Downloads._ID);
                int ni = cur.getColumnIndexOrThrow(android.provider.MediaStore.Downloads.DISPLAY_NAME);
                int count = 0;
                while (cur.moveToNext()) {
                    String nm = cur.getString(ni); if (nm == null || !nm.toLowerCase(Locale.ROOT).endsWith(".json")) continue;
                    out.add(new Object[]{android.content.ContentUris.withAppendedId(coll, cur.getLong(ii)), nm});
                    if (++count >= 6) break;
                }
                cur.close();
            }
        } catch (Exception e) { /* ignore */ }
        return out;
    }
    private void importFromUri(Uri u) {
        try {
            StringBuilder sb = new StringBuilder();
            java.io.InputStream in = getContentResolver().openInputStream(u);
            byte[] buf = new byte[4096]; int r; while ((r = in.read(buf)) > 0) sb.append(new String(buf, 0, r, "UTF-8")); in.close();
            applyBackupJson(sb.toString());
        } catch (Exception e) { Toast.makeText(this, "Lecture impossible ici. Utilisez « Choisir un autre fichier » pour l'ouvrir depuis Téléchargements.", Toast.LENGTH_LONG).show(); pickImportFile(); }
    }
    private Uri savePublicBackup(String json) {
        if (Build.VERSION.SDK_INT < 29) return null;
        try {
            String name = "OzEtre-sauvegarde-" + String.format(Locale.FRANCE, "%1$tY%1$tm%1$td-%1$tH%1$tM%1$tS", Calendar.getInstance()) + ".json";
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name);
            cv.put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/json");
            Uri uri = getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) return null;
            java.io.OutputStream os = getContentResolver().openOutputStream(uri); os.write(json.getBytes("UTF-8")); os.close();
            return uri;
        } catch (Exception e) { return null; }
    }
    private void pruneDownloadBackups(int keep) {
        try {
            java.util.ArrayList<Object[]> all = findDownloadBackups();
            for (int i = keep; i < all.size(); i++) { try { getContentResolver().delete((Uri) all.get(i)[0], null, null); } catch (Exception e) { /* ignore */ } }
        } catch (Exception e) { /* ignore */ }
    }
    private void pickImportFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("application/json"); i.addCategory(Intent.CATEGORY_OPENABLE);
        try { startActivityForResult(i, REQ_IMPORT); } catch (Exception e) { Toast.makeText(this, "Impossible d'ouvrir le sélecteur.", Toast.LENGTH_LONG).show(); }
    }
    private void importFromFile(java.io.File f) {
        try {
            byte[] by = readBytes(f);
            applyBackupJson(new String(by, "UTF-8"));
        } catch (Exception e) { Toast.makeText(this, "Fichier invalide : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }
    private void applyBackupJson(String json) throws Exception {
        JSONObject obj = new JSONObject(json);
        JSONArray np = obj.optJSONArray("people"); JSONArray na = obj.optJSONArray("appts");
        if (np != null) {
            for (int i = 0; i < np.length(); i++) { JSONObject pp = np.optJSONObject(i); if (pp != null && pp.optString("id").isEmpty()) pp.put("id", UUID.randomUUID().toString()); }
            Store.savePeople(this, np);
        }
        if (na != null) {
            for (int i = 0; i < na.length(); i++) { JSONObject a = na.optJSONObject(i); if (a == null) continue; if (a.optString("id").isEmpty()) a.put("id", UUID.randomUUID().toString()); if (!a.has("reminderSent")) a.put("reminderSent", a.optBoolean("reminder")); if (!a.has("status")) a.put("status", "active"); }
            Store.saveAppts(this, na);
        }
        JSONObject texts = obj.optJSONObject("texts");
        String cf = texts != null ? texts.optString("confirm", Store.confirmText(this)) : Store.confirmText(this);
        String rm = texts != null ? texts.optString("remind", Store.remindText(this)) : Store.remindText(this);
        if (texts != null && texts.has("move")) Store.setMoveText(this, texts.optString("move", Store.moveText(this)));
        if (texts != null && texts.has("cancel")) Store.setCancelText(this, texts.optString("cancel", Store.cancelText(this)));
        if (texts != null && texts.has("confirmPresta")) Store.setConfirmPrestaText(this, texts.optString("confirmPresta", Store.confirmPrestaText(this)));
        JSONArray pr = obj.optJSONArray("prestations"); if (pr != null) Store.savePrestations(this, pr);
        JSONObject s = obj.optJSONObject("settings");
        if (s != null) {
            Store.setSettings(this, cf, rm, s.optInt("reminderDays", Store.reminderDays(this)), s.optInt("reminderHour", Store.reminderHour(this)), s.optBoolean("autoReminder", true), s.optBoolean("autoConfirm", true));
            Store.setNotify(this, s.optBoolean("notifyEnabled", true), s.optInt("notifyMinutes", 60));
        } else if (texts != null) {
            Store.setSettings(this, cf, rm, Store.reminderDays(this), Store.reminderHour(this), Store.autoReminder(this), Store.autoConfirm(this));
        }
        JSONArray sl = obj.optJSONArray("sentLog"); if (sl != null) Store.setSentLog(this, sl);
        JSONObject affiches = obj.optJSONObject("affiches");
        if (affiches != null && affiches.length() > 0) {
            java.io.File dir = new java.io.File(getFilesDir(), "affiches"); dir.mkdirs();
            java.util.Iterator<String> it = affiches.keys();
            while (it.hasNext()) {
                String key = it.next();
                try { byte[] by = android.util.Base64.decode(affiches.optString(key), android.util.Base64.NO_WRAP); java.io.FileOutputStream fo = new java.io.FileOutputStream(new java.io.File(dir, key)); fo.write(by); fo.close(); } catch (Exception ex) { /* ignore */ }
            }
            JSONArray slr = Store.sentLog(this); boolean changed = false;
            for (int i = 0; i < slr.length(); i++) {
                JSONObject e = slr.optJSONObject(i); if (e == null) continue;
                String img = e.optString("image"); if (img.isEmpty()) continue;
                String base = new java.io.File(img).getName();
                if (affiches.has(base)) { try { e.put("image", new java.io.File(dir, base).getAbsolutePath()); changed = true; } catch (Exception ex) { /* ignore */ } }
            }
            if (changed) Store.setSentLog(this, slr);
        }
        if (obj.has("companyName")) Store.setCompanyName(this, obj.optString("companyName"));
        if (obj.has("themePreset")) Store.setThemePreset(this, obj.optInt("themePreset", Store.themePreset(this)));
        if (obj.has("logo")) { try { byte[] by = android.util.Base64.decode(obj.optString("logo"), android.util.Base64.NO_WRAP); java.io.FileOutputStream fo = new java.io.FileOutputStream(logoFile()); fo.write(by); fo.close(); } catch (Exception ex) { /* ignore */ } }
        Store.rescheduleAll(this);
        Toast.makeText(this, "Sauvegarde importée. L'application va se recharger.", Toast.LENGTH_LONG).show();
        recreate();
    }
    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PDF && res == RESULT_OK && data != null && data.getData() != null) { writeAgendaPdf(data.getData()); return; }
        if (req == REQ_IMPORT && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                StringBuilder sb = new StringBuilder();
                java.io.InputStream in = getContentResolver().openInputStream(data.getData());
                byte[] buf = new byte[4096]; int r; while ((r = in.read(buf)) > 0) sb.append(new String(buf, 0, r, "UTF-8")); in.close();
                applyBackupJson(sb.toString());
            } catch (Exception e) { Toast.makeText(this, "Fichier invalide : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
        }
        if (req == REQ_PICK_CONTACT && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                android.database.Cursor c = getContentResolver().query(data.getData(), new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER}, null, null, null);
                if (c != null && c.moveToFirst()) {
                    String name = c.getString(0); String num = c.getString(1);
                    String first = "", last = "";
                    if (name != null) { name = name.trim(); int sp = name.indexOf(' '); if (sp > 0) { first = name.substring(0, sp); last = name.substring(sp + 1); } else first = name; }
                    if (pickingForSms) {
                        if (smsFirst != null) smsFirst.setText(first);
                        if (smsLast != null) smsLast.setText(last);
                        if (smsPhone != null) smsPhone.setText(num == null ? "" : num);
                    } else {
                        if (addFirst != null) addFirst.setText(first);
                        if (addLast != null) addLast.setText(last);
                        if (addPhone != null) addPhone.setText(num == null ? "" : num);
                    }
                }
                if (c != null) c.close();
            } catch (Exception e) { Toast.makeText(this, "Contact illisible : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
        }
        if (req == REQ_PICK_GROUP && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                android.database.Cursor c = getContentResolver().query(data.getData(), new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER}, null, null, null);
                if (c != null && c.moveToFirst()) {
                    String name = c.getString(0); String num = c.getString(1);
                    String first = "";
                    if (name != null) { name = name.trim(); int sp = name.indexOf(' '); first = sp > 0 ? name.substring(0, sp) : name; }
                    if (num != null && !num.trim().isEmpty()) {
                        boolean dup = false; for (String[] rc : groupRecipients) if (normPhone(rc[1]).equals(normPhone(num))) { dup = true; break; }
                        if (!dup) groupRecipients.add(new String[]{first, num.trim()});
                    }
                }
                if (c != null) c.close();
            } catch (Exception e) { Toast.makeText(this, "Contact illisible : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
            showGroup();
        }
        if (req == REQ_PICK_PHOTO && res == RESULT_OK && data != null && data.getData() != null) {
            groupPhoto = data.getData();
            groupPhotoPath = saveAfficheCopy(groupPhoto);
            Toast.makeText(this, "Photo ajoutée.", Toast.LENGTH_SHORT).show();
            showGroup();
        }
        if (req == REQ_PICK_PHOTO_SINGLE && res == RESULT_OK && data != null && data.getData() != null) {
            singlePhoto = data.getData();
            singlePhotoPath = saveAfficheCopy(singlePhoto);
            Toast.makeText(this, "Affiche ajoutée.", Toast.LENGTH_SHORT).show();
            showSmsFree();
        }
        if (req == REQ_EXPORT && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                java.io.OutputStream os = getContentResolver().openOutputStream(data.getData());
                os.write(backupJson().getBytes("UTF-8")); os.close();
                Store.incBackupNum(this);
                Toast.makeText(this, "Sauvegarde enregistrée.", Toast.LENGTH_LONG).show();
            } catch (Exception e) { Toast.makeText(this, "Échec de la sauvegarde : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
        }
        if (req == REQ_PICK_LOGO && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeStream(getContentResolver().openInputStream(data.getData()));
                if (bmp != null) {
                    int max = 500, w = bmp.getWidth(), h = bmp.getHeight();
                    if (w > max || h > max) { float sc = Math.min((float) max / w, (float) max / h); bmp = android.graphics.Bitmap.createScaledBitmap(bmp, Math.max(1, Math.round(w * sc)), Math.max(1, Math.round(h * sc)), true); }
                    java.io.OutputStream out = new java.io.FileOutputStream(logoFile());
                    bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, out); out.close();
                    Toast.makeText(this, "Logo enregistré.", Toast.LENGTH_SHORT).show();
                } else Toast.makeText(this, "Image illisible.", Toast.LENGTH_LONG).show();
            } catch (Exception e) { Toast.makeText(this, "Image illisible : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
            showSettings();
        }
    }

    private java.io.File logoFile() { return new java.io.File(getFilesDir(), "logo.png"); }
    private void pickLogo() {
        try {
            Intent i;
            if (Build.VERSION.SDK_INT >= 33) { i = new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES); i.setType("image/*"); }
            else { i = new Intent(Intent.ACTION_GET_CONTENT); i.setType("image/*"); i.addCategory(Intent.CATEGORY_OPENABLE); }
            startActivityForResult(i, REQ_PICK_LOGO);
        } catch (Exception e) {
            try { Intent i2 = new Intent(Intent.ACTION_GET_CONTENT); i2.setType("image/*"); startActivityForResult(Intent.createChooser(i2, "Choisir une image"), REQ_PICK_LOGO); }
            catch (Exception e2) { Toast.makeText(this, "Impossible d'ouvrir les images.", Toast.LENGTH_LONG).show(); }
        }
    }
    private byte[] readBytes(java.io.File f) throws Exception {
        byte[] by = new byte[(int) f.length()];
        java.io.FileInputStream fis = new java.io.FileInputStream(f);
        int rd, off = 0; while (off < by.length && (rd = fis.read(by, off, by.length - off)) > 0) off += rd; fis.close();
        return by;
    }
    private String backupJson() throws Exception {
        JSONObject obj = new JSONObject();
        obj.put("people", Store.people(this));
        obj.put("appts", Store.appts(this));
        obj.put("prestations", Store.prestations(this));
        obj.put("sentLog", Store.sentLog(this));
        JSONObject affiches = new JSONObject();
        JSONArray slog = Store.sentLog(this);
        for (int i = 0; i < slog.length(); i++) {
            JSONObject e = slog.optJSONObject(i); if (e == null) continue;
            String img = e.optString("image"); if (img.isEmpty()) continue;
            java.io.File f = new java.io.File(img); if (!f.exists()) continue;
            String key = f.getName(); if (affiches.has(key)) continue;
            try { affiches.put(key, android.util.Base64.encodeToString(readBytes(f), android.util.Base64.NO_WRAP)); } catch (Exception ex) { /* ignore */ }
        }
        if (affiches.length() > 0) obj.put("affiches", affiches);
        JSONObject texts = new JSONObject(); texts.put("confirm", Store.confirmText(this)); texts.put("remind", Store.remindText(this)); texts.put("move", Store.moveText(this)); texts.put("cancel", Store.cancelText(this)); texts.put("confirmPresta", Store.confirmPrestaText(this)); obj.put("texts", texts);
        JSONObject s = new JSONObject();
        s.put("reminderDays", Store.reminderDays(this)); s.put("reminderHour", Store.reminderHour(this));
        s.put("autoReminder", Store.autoReminder(this)); s.put("autoConfirm", Store.autoConfirm(this));
        s.put("notifyEnabled", Store.notifyEnabled(this)); s.put("notifyMinutes", Store.notifyMinutes(this));
        obj.put("settings", s);
        obj.put("companyName", Store.companyName(this));
        obj.put("themePreset", Store.themePreset(this));
        try { java.io.File lf = logoFile(); if (lf.exists()) { byte[] by = new byte[(int) lf.length()]; java.io.FileInputStream fis = new java.io.FileInputStream(lf); int rd, off = 0; while (off < by.length && (rd = fis.read(by, off, by.length - off)) > 0) off += rd; fis.close(); obj.put("logo", android.util.Base64.encodeToString(by, android.util.Base64.NO_WRAP)); } } catch (Exception ex) { /* logo optionnel */ }
        obj.put("backupDate", String.format(Locale.FRANCE, "%1$tF %1$tT", Calendar.getInstance()));
        return obj.toString(2);
    }
    private void shareBackup() {
        try {
            if (Build.VERSION.SDK_INT < 29) { exportJson(); return; }
            Uri uri = savePublicBackup(backupJson());
            if (uri == null) { Toast.makeText(this, "Enregistrement impossible.", Toast.LENGTH_LONG).show(); return; }
            pruneDownloadBackups(3);
            Toast.makeText(this, "Copie enregistrée dans Téléchargements.", Toast.LENGTH_LONG).show();
            Intent i = new Intent(Intent.ACTION_SEND); i.setType("application/json");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.putExtra(Intent.EXTRA_SUBJECT, "Sauvegarde Oz-Être RDV");
            i.putExtra(Intent.EXTRA_TEXT, "Sauvegarde Oz-Être RDV (clients, rendez-vous, prestations, textes et réglages).");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Envoyer la sauvegarde"));
        } catch (Exception e) { Toast.makeText(this, "Partage impossible : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    // ---------------- Réglages ----------------
    private void showSettings() {
        setTab("Réglages");
        heading("Mon cabinet (page d'accueil)");
        paragraph("Ce nom et ce logo s'affichent en haut de la page d'accueil.");
        final EditText company = new EditText(this); company.setText(Store.companyName(this)); company.setHint("Nom du cabinet / de l'entreprise"); company.setSingleLine(true); company.setTextColor(0xFF24312F); company.setBackground(roundedBorder(0xFFFFFFFF, 0xFFD6DEE6, dp(12), dp(1))); company.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2); clp.setMargins(0, dp(4), 0, dp(4)); content.addView(company, clp);
        final java.io.File logoF = logoFile();
        if (logoF.exists()) {
            android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeFile(logoF.getAbsolutePath());
            if (bmp != null) { ImageView iv = new ImageView(this); iv.setImageBitmap(bmp); iv.setAdjustViewBounds(true); LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-2, dp(90)); ip.setMargins(0, dp(6), 0, dp(6)); content.addView(iv, ip); }
        }
        secondary("🖼️ Choisir un logo", this::pickLogo);
        if (logoF.exists()) secondary("Retirer le logo", () -> { logoFile().delete(); showSettings(); });
        secondary("💾 Enregistrer le nom du cabinet", () -> { Store.setCompanyName(this, company.getText().toString().trim()); Toast.makeText(this, "Enregistré.", Toast.LENGTH_SHORT).show(); });

        heading("Couleur de l'interface");
        content.addView(text("Choisissez votre thème : le changement s'applique aussitôt.", 13, 0xFF687673));
        final String[] themeNames = {"Bleu apaisant", "Vert Oz-Être", "Violet lavande", "Terracotta", "Gris ardoise", "Orange pêche", "Rose or", "Émeraude", "Indigo doux", "Turquoise & or"};
        final Spinner themeSpin = new Spinner(this); themeSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, themeNames));
        themeSpin.setSelection(Store.themePreset(this));
        themeSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> a, View v, int pos, long id) { if (pos != Store.themePreset(MainActivity.this)) { Store.setThemePreset(MainActivity.this, pos); recreate(); } }
            public void onNothingSelected(AdapterView<?> a) {}
        });
        content.addView(themeSpin, new LinearLayout.LayoutParams(-1, dp(48)));
        heading("Textes des SMS");
        paragraph("Variables : {prenom}, {nom}, {civilite}, {date}, {heure}, {prestation}, {duree}. Elles sont remplacées automatiquement à l'envoi. ⚠️ Les variables essentielles de chaque message sont OBLIGATOIRES : si vous en supprimez une, l'enregistrement est refusé (un message vous dit lesquelles remettre). Astuce : {prenom} s'adapte tout seul à la civilité — il affiche le PRÉNOM par défaut, et « Monsieur Nom » / « Madame Nom » si vous avez choisi Monsieur/Madame. ({civilite} = Monsieur/Madame seul, {nom} = nom de famille, {prestation} = nom de la prestation, {duree} = sa durée.)");
        content.addView(text("SMS de confirmation", 13, 0xFF687673));
        final EditText confirm = new EditText(this); confirm.setText(Store.confirmText(this)); confirm.setMinLines(3); content.addView(confirm, new LinearLayout.LayoutParams(-1, -2));
        content.addView(text("SMS de rappel", 13, 0xFF687673));
        final EditText remind = new EditText(this); remind.setText(Store.remindText(this)); remind.setMinLines(3); content.addView(remind, new LinearLayout.LayoutParams(-1, -2));
        content.addView(text("SMS de déplacement de rendez-vous", 13, 0xFF687673));
        final EditText move = new EditText(this); move.setText(Store.moveText(this)); move.setMinLines(3); content.addView(move, new LinearLayout.LayoutParams(-1, -2));
        content.addView(text("SMS d'annulation de rendez-vous", 13, 0xFF687673));
        final EditText cancelTxt = new EditText(this); cancelTxt.setText(Store.cancelText(this)); cancelTxt.setMinLines(3); content.addView(cancelTxt, new LinearLayout.LayoutParams(-1, -2));
        content.addView(text("SMS de confirmation AVEC prestation (utilisé seulement si une prestation est choisie — variables {prestation} et {duree})", 13, 0xFF687673));
        final EditText confirmPresta = new EditText(this); confirmPresta.setText(Store.confirmPrestaText(this)); confirmPresta.setMinLines(3); content.addView(confirmPresta, new LinearLayout.LayoutParams(-1, -2));

        heading("Prestations (nom + durée + tarif + couleur)");
        paragraph("Ces prestations alimentent le menu « Prestation » de l'onglet RDV. Choisir une prestation pré-remplit la durée du rendez-vous.");
        JSONArray prestas = Store.prestations(this);
        if (prestas.length() == 0) paragraph("Aucune prestation. Ajoutez-en une ci-dessous.");
        for (int i = 0; i < prestas.length(); i++) {
            final JSONObject p = prestas.optJSONObject(i); if (p == null) continue;
            LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setBackground(roundedBg(0xFFFFFFFF, dp(12))); row.setPadding(dp(12), dp(6), dp(8), dp(6)); row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2); rlp.setMargins(0, dp(3), 0, dp(3)); content.addView(row, rlp);
            View cdot = new View(this); GradientDrawable cg = new GradientDrawable(); cg.setShape(GradientDrawable.OVAL); cg.setColor(p.optInt("color", 0xFF2E7D6B)); cdot.setBackground(cg); LinearLayout.LayoutParams cdp = new LinearLayout.LayoutParams(dp(16), dp(16)); cdp.setMargins(0, 0, dp(10), 0); row.addView(cdot, cdp);
            String prx = Store.fmtPrix(p.optDouble("price", 0));
            TextView nm = text(p.optString("name") + "  ·  " + Store.fmtDuree(p.optInt("min")) + (prx.isEmpty() ? "" : "  ·  " + prx), 14, 0xFF24312F); row.addView(nm, new LinearLayout.LayoutParams(0, -2, 1f));
            row.addView(chip("Modifier", () -> editPrestation(p)));
            Button dp2 = chip("Suppr.", () -> deletePrestation(p.optString("id"))); dp2.setTextColor(0xFFC0564B); row.addView(dp2);
        }
        secondary("➕ Ajouter une prestation", () -> editPrestation(null));

        heading("Quand envoyer le rappel");
        final String[] dayLabels = {"Le jour même", "La veille (J-1)", "2 jours avant (J-2)", "3 jours avant (J-3)"};
        final Spinner daySpin = new Spinner(this); daySpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, dayLabels));
        int d = Store.reminderDays(this); if (d < 0 || d > 3) d = 1; daySpin.setSelection(d); content.addView(daySpin, new LinearLayout.LayoutParams(-1, dp(48)));
        final ArrayList<String> hourLabels = new ArrayList<>(); for (int h = 6; h <= 21; h++) hourLabels.add(h + " h");
        final Spinner hourSpin = new Spinner(this); hourSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, hourLabels));
        int hr = Store.reminderHour(this); if (hr < 6) hr = 6; if (hr > 21) hr = 21; hourSpin.setSelection(hr - 6); content.addView(hourSpin, new LinearLayout.LayoutParams(-1, dp(48)));

        final Switch swConfirm = new Switch(this); swConfirm.setText("Envoyer la confirmation automatiquement"); swConfirm.setChecked(Store.autoConfirm(this)); swConfirm.setPadding(dp(4), dp(10), dp(4), dp(4)); content.addView(swConfirm);
        final Switch swRemind = new Switch(this); swRemind.setText("Envoyer les rappels automatiquement"); swRemind.setChecked(Store.autoReminder(this)); swRemind.setPadding(dp(4), dp(6), dp(4), dp(10)); content.addView(swRemind);

        heading("Rappel personnel (notification pour moi)");
        paragraph("Une notification s'affiche sur VOTRE téléphone avant chaque rendez-vous (ce n'est pas un SMS au client).");
        final Switch swNotify = new Switch(this); swNotify.setText("Me notifier avant chaque rendez-vous"); swNotify.setChecked(Store.notifyEnabled(this)); swNotify.setPadding(dp(4), dp(6), dp(4), dp(6)); content.addView(swNotify);
        final String[] notifLabels = {"15 minutes avant", "30 minutes avant", "1 heure avant", "2 heures avant"};
        final int[] notifVals = {15, 30, 60, 120};
        final Spinner notifySpin = new Spinner(this); notifySpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, notifLabels));
        int nm = Store.notifyMinutes(this); int nsel = 2; for (int k = 0; k < notifVals.length; k++) if (notifVals[k] == nm) nsel = k; notifySpin.setSelection(nsel); content.addView(notifySpin, new LinearLayout.LayoutParams(-1, dp(48)));

        action("Enregistrer les réglages", () -> {
            String probs = varProblems(confirm.getText().toString(), confirmPresta.getText().toString(), remind.getText().toString(), move.getText().toString(), cancelTxt.getText().toString());
            if (!probs.isEmpty()) {
                new AlertDialog.Builder(this).setTitle("⚠️ Variables obligatoires manquantes")
                        .setMessage("Certaines variables sont indispensables et ne doivent pas être supprimées des messages :\n\n" + probs + "\nRemettez-les (entre accolades, ex. {prenom}) avant d'enregistrer. Les réglages n'ont PAS été enregistrés.")
                        .setPositiveButton("OK", null).show();
                return;
            }
            int days = daySpin.getSelectedItemPosition();
            int hour = hourSpin.getSelectedItemPosition() + 6;
            Store.setSettings(this, confirm.getText().toString(), remind.getText().toString(), days, hour, swRemind.isChecked(), swConfirm.isChecked());
            Store.setMoveText(this, move.getText().toString());
            Store.setCancelText(this, cancelTxt.getText().toString());
            Store.setConfirmPrestaText(this, confirmPresta.getText().toString());
            Store.setNotify(this, swNotify.isChecked(), notifVals[notifySpin.getSelectedItemPosition()]);
            JSONArray ap = Store.appts(this);
            for (int i = 0; i < ap.length(); i++) { JSONObject o = ap.optJSONObject(i); if (o != null) { Store.cancelReminder(this, o.optString("id")); Store.scheduleReminder(this, o); Store.cancelNotify(this, o.optString("id")); Store.scheduleNotify(this, o); } }
            Toast.makeText(this, "Réglages enregistrés. Rappels reprogrammés.", Toast.LENGTH_LONG).show();
        });

        heading("Sécurité & sauvegarde automatique");
        final Switch swAuto = new Switch(this); swAuto.setText("Sauvegarde automatique (environ une fois par jour)"); swAuto.setChecked(Store.autoBackup(this)); swAuto.setPadding(dp(4), dp(8), dp(4), dp(6)); content.addView(swAuto);
        swAuto.setOnCheckedChangeListener((bv, ck) -> Store.setAutoBackup(this, ck));
        final Switch swLock = new Switch(this); swLock.setText("Verrouiller l'application par un code PIN"); swLock.setChecked(Store.lockEnabled(this)); swLock.setPadding(dp(4), dp(6), dp(4), dp(6)); content.addView(swLock);
        swLock.setOnCheckedChangeListener((bv, ck) -> {
            if (ck) { if (Store.lockPin(this).isEmpty()) askNewPin(swLock); else Store.setLockEnabled(this, true); }
            else Store.setLockEnabled(this, false);
        });
        secondary("Définir / modifier le code PIN", () -> askNewPin(null));
        final Switch swBio = new Switch(this); swBio.setText("Déverrouillage par empreinte (si le téléphone la gère)"); swBio.setChecked(Store.lockBio(this)); swBio.setPadding(dp(4), dp(6), dp(4), dp(8)); content.addView(swBio);
        swBio.setOnCheckedChangeListener((bv, ck) -> Store.setLockBio(this, ck));
        paragraph("Le verrouillage est désactivé par défaut. Activez-le pour protéger les données de vos clients : un code PIN sera demandé à l'ouverture de l'application. L'empreinte n'est utilisée que si vous l'activez et que le téléphone la prend en charge.");

        heading("Abonnement");
        if (Store.licKey(this).equalsIgnoreCase(MASTER_KEY)) paragraph("Licence administrateur active.");
        else { String ex = Store.licExpiry(this); paragraph("Clé : " + (Store.licKey(this).isEmpty() ? "—" : Store.licKey(this)) + (ex.isEmpty() ? "" : " · valable jusqu'au " + Store.fmtDate(ex))); }
        secondary("Changer la clé de licence", () -> showLicenseScreen(null));

        heading("Fiabilité (important sur Xiaomi)");
        paragraph("Pour que les rappels partent bien même app fermée, autorisez ces réglages :");
        secondary("1. Autoriser l'envoi de SMS", this::requestPerms);
        secondary("2. Désactiver l'optimisation batterie", () -> {
            try { Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS); i.setData(Uri.parse("package:" + getPackageName())); startActivity(i); }
            catch (Exception e) { openAppSettings(); }
        });
        secondary("3. Réglages de l'app (démarrage auto)", this::openAppSettings);
        paragraph("Dans les réglages de l'app, cherchez « Démarrage automatique » / « Autostart » et activez-le, et mettez la batterie sur « Pas de restriction ».");
        if (Build.VERSION.SDK_INT >= 31) {
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (am != null && !am.canScheduleExactAlarms()) {
                secondary("4. Autoriser les alarmes exactes", () -> { try { startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)); } catch (Exception e) { openAppSettings(); } });
            }
        }

        heading("Sauvegarde de mes données");
        ArrayList<java.io.File> backs = listBackups();
        if (backs.isEmpty()) paragraph("Aucune sauvegarde pour l'instant. « Sauvegarder mes données » en crée une (numérotée). L'appli garde toujours les 2 plus récentes.");
        else { int bn = backupNumberOf(backs.get(0).getName()); paragraph("Dernière sauvegarde : n°" + bn + (backs.size() > 1 ? " (n°" + backupNumberOf(backs.get(1).getName()) + " aussi conservée)" : "") + ". L'appli garde toujours les 2 plus récentes et supprime les plus anciennes."); }
        secondary("Sauvegarder mes données (nouvelle version)", this::exportJson);
        Button sendBak = secondary("Envoyer / enregistrer ma sauvegarde (mail, Drive, WhatsApp…)", this::shareBackup);
        GradientDrawable sbg = new GradientDrawable(); sbg.setColor(0xFF4C5BA0); sbg.setCornerRadius(dp(16)); sendBak.setBackground(sbg); sendBak.setTextColor(0xFFFFFFFF);
        secondary("Importer ma sauvegarde", this::importJson);
    }
    private void syncContacts() {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) { requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, REQ_SYNC); return; }
        loadAllContacts();
        JSONArray people = Store.people(this);
        final ArrayList<String[]> cand = new ArrayList<>();
        for (String[] ct : allContacts) {
            String np = normPhone(ct[2]); if (np.isEmpty()) continue;
            boolean exists = false;
            for (int j = 0; j < people.length(); j++) { JSONObject p = people.optJSONObject(j); if (p != null && normPhone(p.optString("phone")).equals(np)) { exists = true; break; } }
            if (!exists) cand.add(ct);
        }
        if (cand.isEmpty()) { Toast.makeText(this, "Tous vos contacts avec numéro sont déjà dans votre répertoire.", Toast.LENGTH_LONG).show(); return; }
        final String[] labels = new String[cand.size()]; final boolean[] checked = new boolean[cand.size()];
        for (int i = 0; i < cand.size(); i++) { String[] f = cand.get(i); labels[i] = (f[0] + " " + f[1]).trim() + " · " + f[2]; }
        new AlertDialog.Builder(this).setTitle("Ajouter à mon répertoire (" + cand.size() + ")")
                .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setNegativeButton("Annuler", null)
                .setPositiveButton("Ajouter", (d, w) -> {
                    JSONArray pe = Store.people(this); int added = 0;
                    for (int i = 0; i < cand.size(); i++) {
                        if (!checked[i]) continue; String[] f = cand.get(i);
                        try { JSONObject p = new JSONObject(); p.put("id", UUID.randomUUID().toString()); p.put("first", f[0]); p.put("last", f[1]); p.put("phone", f[2]); pe.put(p); added++; } catch (Exception e) { /* ignore */ }
                    }
                    Store.savePeople(this, pe);
                    Toast.makeText(this, added + " contact(s) ajouté(s) à votre répertoire.", Toast.LENGTH_LONG).show();
                    showClients();
                }).show();
    }
    private void openAppSettings() {
        try { Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS); i.setData(Uri.parse("package:" + getPackageName())); startActivity(i); }
        catch (Exception e) { Toast.makeText(this, "Ouvrez les réglages Android de l'application manuellement.", Toast.LENGTH_LONG).show(); }
    }
    private void purgeAppts() {
        Calendar c = Calendar.getInstance();
        new DatePickerDialog(this, (dp, y, m, d) -> {
            final String cutoff = String.format(Locale.FRANCE, "%04d-%02d-%02d", y, m + 1, d);
            new AlertDialog.Builder(this).setTitle("Effacer des rendez-vous ?").setMessage("Supprimer définitivement tous les rendez-vous AVANT le " + Store.fmtDate(cutoff) + " ? (irréversible)").setNegativeButton("Annuler", null)
                .setPositiveButton("Supprimer", (dd, ww) -> {
                    JSONArray ap = Store.appts(this); JSONArray keep = new JSONArray(); int removed = 0;
                    for (int i = 0; i < ap.length(); i++) { JSONObject a = ap.optJSONObject(i); if (a == null) continue; if (a.optString("date").compareTo(cutoff) < 0) { Store.cancelReminder(this, a.optString("id")); Store.cancelNotify(this, a.optString("id")); removed++; } else keep.put(a); }
                    Store.saveAppts(this, keep);
                    Toast.makeText(this, removed + " rendez-vous supprimé(s).", Toast.LENGTH_LONG).show();
                    showAgenda();
                }).show();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }
    private void purgeLog() {
        Calendar c = Calendar.getInstance();
        new DatePickerDialog(this, (dp, y, m, d) -> {
            final String cutoff = String.format(Locale.FRANCE, "%04d%02d%02d", y, m + 1, d);
            new AlertDialog.Builder(this).setTitle("Effacer le journal ?").setMessage("Supprimer les entrées du journal AVANT le " + String.format(Locale.FRANCE, "%02d/%02d/%04d", d, m + 1, y) + " ?").setNegativeButton("Annuler", null)
                .setPositiveButton("Supprimer", (dd, ww) -> {
                    JSONArray log = Store.sentLog(this); JSONArray keep = new JSONArray(); int removed = 0;
                    for (int i = 0; i < log.length(); i++) { JSONObject e = log.optJSONObject(i); if (e == null) continue; String ymd = whenToYmd(e.optString("when")); if (!ymd.isEmpty() && ymd.compareTo(cutoff) < 0) removed++; else keep.put(e); }
                    Store.setSentLog(this, keep);
                    Toast.makeText(this, removed + " ligne(s) supprimée(s).", Toast.LENGTH_LONG).show();
                    showSentLog();
                }).show();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }
    private String whenToYmd(String when) {
        try { if (when == null || when.length() < 10) return ""; String[] p = when.substring(0, 10).split("/"); if (p.length < 3) return ""; return p[2] + p[1] + p[0]; } catch (Exception e) { return ""; }
    }
    private void exportAgendaPdf() {
        final JSONArray ap = Store.appts(this);
        new AlertDialog.Builder(this).setTitle("Exporter l'agenda en PDF").setItems(new String[]{"Aujourd'hui", "Cette semaine (7 jours)", "Tous les rendez-vous à venir"}, (d, which) -> {
            String today = String.format(Locale.FRANCE, "%1$tY-%1$tm-%1$td", Calendar.getInstance());
            Calendar c2 = Calendar.getInstance(); c2.add(Calendar.DAY_OF_MONTH, 7);
            String weekEnd = String.format(Locale.FRANCE, "%1$tY-%1$tm-%1$td", c2);
            ArrayList<JSONObject> list = new ArrayList<>();
            for (int i = 0; i < ap.length(); i++) {
                JSONObject a = ap.optJSONObject(i); if (a == null) continue;
                if (a.optString("status", "active").equals("cancelled")) continue;
                String dt = a.optString("date"); boolean keep;
                if (which == 0) keep = dt.equals(today);
                else if (which == 1) keep = dt.compareTo(today) >= 0 && dt.compareTo(weekEnd) <= 0;
                else keep = dt.compareTo(today) >= 0;
                if (keep) list.add(a);
            }
            list.sort((x, y) -> (x.optString("date") + x.optString("time")).compareTo(y.optString("date") + y.optString("time")));
            if (list.isEmpty()) { Toast.makeText(this, "Aucun rendez-vous pour cette période.", Toast.LENGTH_LONG).show(); return; }
            pdfAppts = list; pdfTitle = which == 0 ? "Agenda du jour" : which == 1 ? "Agenda de la semaine" : "Agenda à venir";
            try { Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT); i.setType("application/pdf"); i.addCategory(Intent.CATEGORY_OPENABLE); i.putExtra(Intent.EXTRA_TITLE, "agenda.pdf"); startActivityForResult(i, REQ_PDF); }
            catch (Exception e) { Toast.makeText(this, "Impossible d'ouvrir l'enregistrement.", Toast.LENGTH_LONG).show(); }
        }).setNegativeButton("Annuler", null).show();
    }
    private void writeAgendaPdf(Uri dest) {
        if (pdfAppts == null) return;
        try (java.io.OutputStream os = getContentResolver().openOutputStream(dest)) {
            android.graphics.pdf.PdfDocument doc = new android.graphics.pdf.PdfDocument();
            android.graphics.Paint tp = new android.graphics.Paint(); tp.setColor(0xFF000000); tp.setTextSize(16); tp.setFakeBoldText(true);
            android.graphics.Paint p = new android.graphics.Paint(); p.setColor(0xFF000000); p.setTextSize(12);
            int pageW = 595, pageH = 842, margin = 40, pageNum = 1, y = margin;
            android.graphics.pdf.PdfDocument.PageInfo pi = new android.graphics.pdf.PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create();
            android.graphics.pdf.PdfDocument.Page pg = doc.startPage(pi);
            android.graphics.Canvas cv = pg.getCanvas();
            String cn = Store.companyName(this); if (!cn.isEmpty()) { cv.drawText(cn, margin, y, tp); y += 24; }
            cv.drawText(pdfTitle, margin, y, tp); y += 22;
            cv.drawText("Édité le " + String.format(Locale.FRANCE, "%1$td/%1$tm/%1$tY", Calendar.getInstance()), margin, y, p); y += 22;
            String lastDate = "";
            for (JSONObject a : pdfAppts) {
                if (y > pageH - margin) { doc.finishPage(pg); pageNum++; pi = new android.graphics.pdf.PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create(); pg = doc.startPage(pi); cv = pg.getCanvas(); y = margin; }
                String dte = a.optString("date");
                if (!dte.equals(lastDate)) { lastDate = dte; y += 8; cv.drawText(Store.fmtDate(dte), margin, y, tp); y += 18; }
                String etd = a.optString("endTime");
                String timeStr = a.optString("time") + (etd.isEmpty() ? "" : "-" + etd);
                String nm = (a.optString("first") + " " + a.optString("last")).trim();
                String pres = a.optString("prestation");
                String extraStr = "";
                if (!pres.isEmpty()) {
                    JSONObject pr = prestaByName(pres);
                    String prix = pr != null ? Store.fmtPrix(pr.optDouble("price", 0)) : "";
                    extraStr = "  [" + pres + (a.optInt("durationMin", 0) > 0 ? " " + Store.fmtDuree(a.optInt("durationMin")) : "") + (prix.isEmpty() ? "" : " - " + prix) + "]";
                } else if (!etd.isEmpty() && a.optInt("durationMin", 0) > 0) {
                    extraStr = "  (" + Store.fmtDuree(a.optInt("durationMin")) + ")";
                }
                cv.drawText("   " + timeStr + "   " + nm + "   " + a.optString("phone") + extraStr, margin, y, p); y += 17;
            }
            doc.finishPage(pg); doc.writeTo(os); doc.close();
            Toast.makeText(this, "Agenda PDF enregistré.", Toast.LENGTH_LONG).show();
        } catch (Throwable t) { Toast.makeText(this, "Échec du PDF : " + t.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    private void refreshCurrent() {
        if ("Calendrier".equals(currentTab)) showCalendar();
        else if ("Clients".equals(currentTab) && currentClient != null) showClientDetail(currentClient);
        else showAgenda();
    }

    private void moveAppt(final JSONObject a) {
        final Calendar c = Calendar.getInstance();
        try { String[] d = a.optString("date").split("-"); c.set(Integer.parseInt(d[0]), Integer.parseInt(d[1]) - 1, Integer.parseInt(d[2])); } catch (Exception e) {}
        new DatePickerDialog(this, (dp0, y, m, day) -> {
            final String newDate = String.format(Locale.FRANCE, "%04d-%02d-%02d", y, m + 1, day);
            int hh = 10, mm = 0;
            try { String[] t = a.optString("time", "10:00").split(":"); hh = Integer.parseInt(t[0]); mm = Integer.parseInt(t[1]); } catch (Exception e) {}
            new TimePickerDialog(this, (tp, h, min) -> applyMove(a, newDate, String.format(Locale.FRANCE, "%02d:%02d", h, min)), hh, mm, true).show();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }
    private void applyMove(final JSONObject a, final String newDate, final String newTime) {
        int dur = a.optInt("durationMin", 0); if (dur <= 0) dur = 60;
        int ns = toMin(newTime); int ne = ns + dur;
        String conflict = findOverlap(newDate, ns, ne, a.optString("id"));
        if (conflict != null) {
            new AlertDialog.Builder(this).setTitle("⚠️ Chevauchement")
                    .setMessage("Ce nouveau créneau (" + newTime + " → " + addMinutes(newTime, dur) + ") chevauche :\n\n" + conflict + "\n\nDéplacer quand même ?")
                    .setNegativeButton("Annuler", null)
                    .setPositiveButton("Déplacer quand même", (d, w) -> doApplyMove(a, newDate, newTime)).show();
            return;
        }
        doApplyMove(a, newDate, newTime);
    }
    private void doApplyMove(JSONObject a, String newDate, String newTime) {
        try {
            boolean perso = a.optBoolean("perso");
            String phone = a.optString("phone");
            int dur = a.optInt("durationMin", 0); if (dur <= 0) dur = 60;
            a.put("date", newDate); a.put("time", newTime); a.put("endTime", addMinutes(newTime, dur)); a.put("endDate", newDate);
            a.put("reminder", false); a.put("moved", true);
            a.put("reminderSent", perso);
            Store.cancelReminder(this, a.optString("id")); Store.cancelNotify(this, a.optString("id"));
            if (!perso && !phone.isEmpty() && hasSms()) {
                if (sendSmsNow(phone, Store.buildMessage(Store.moveText(this), a), (a.optString("first") + " " + a.optString("last")).trim(), "Déplacement")) {
                    a.put("confirmed", true);
                    Toast.makeText(this, "Rendez-vous déplacé. SMS envoyé au client.", Toast.LENGTH_LONG).show();
                }
            } else {
                Toast.makeText(this, perso ? "Rendez-vous perso déplacé." : "Rendez-vous déplacé (sans SMS).", Toast.LENGTH_LONG).show();
            }
            Store.updateAppt(this, a);
            Store.scheduleReminder(this, a);
            Store.scheduleNotify(this, a);
            calSelectedDay = newDate;
            refreshCurrent();
        } catch (Exception e) { Toast.makeText(this, "Erreur : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    // ---------------- Calendrier ----------------
    private static final String[] MONTHS_FR = {"janvier", "février", "mars", "avril", "mai", "juin", "juillet", "août", "septembre", "octobre", "novembre", "décembre"};
    private String todayYmd() { return String.format(Locale.FRANCE, "%1$tY-%1$tm-%1$td", Calendar.getInstance()); }

    private void showCalendar() {
        setTab("Calendrier");
        renderCalToggle();
        if (calView.equals("week")) renderWeek(); else renderMonth();
    }
    private void renderCalToggle() {
        LinearLayout row = new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); row.setPadding(0, dp(4), 0, dp(2));
        Button mois = new Button(this); mois.setText("Mois"); mois.setAllCaps(false); mois.setTextSize(14);
        boolean m = !calView.equals("week");
        mois.setTextColor(m ? 0xFFFFFFFF : cPrimary); mois.setBackground(roundedBg(m ? cPrimary : cLight, dp(14)));
        mois.setOnClickListener(v -> { calView = "month"; showCalendar(); });
        Button sem = new Button(this); sem.setText("Semaine"); sem.setAllCaps(false); sem.setTextSize(14);
        sem.setTextColor(!m ? 0xFFFFFFFF : cPrimary); sem.setBackground(roundedBg(!m ? cPrimary : cLight, dp(14)));
        sem.setOnClickListener(v -> { calView = "week"; showCalendar(); });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(44), 1); lp1.setMargins(0, 0, dp(3), 0);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(44), 1); lp2.setMargins(dp(3), 0, 0, 0);
        row.addView(mois, lp1); row.addView(sem, lp2);
        content.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }
    private void renderMonth() {
        if (calCursor == null) { calCursor = Calendar.getInstance(); calCursor.set(Calendar.DAY_OF_MONTH, 1); }
        LinearLayout nav = new LinearLayout(this); nav.setOrientation(LinearLayout.HORIZONTAL); nav.setGravity(Gravity.CENTER_VERTICAL);
        Button prev = navBtn("◀"); prev.setOnClickListener(v -> { calCursor.add(Calendar.MONTH, -1); showCalendar(); });
        Button next = navBtn("▶"); next.setOnClickListener(v -> { calCursor.add(Calendar.MONTH, 1); showCalendar(); });
        TextView mlabel = text(cap(MONTHS_FR[calCursor.get(Calendar.MONTH)]) + " " + calCursor.get(Calendar.YEAR), 18, 0xFF24312F); mlabel.setGravity(Gravity.CENTER);
        nav.addView(prev); nav.addView(mlabel, new LinearLayout.LayoutParams(0, -2, 1)); nav.addView(next);
        content.addView(nav, new LinearLayout.LayoutParams(-1, -2));
        secondary("Aujourd'hui", () -> { calCursor = Calendar.getInstance(); calCursor.set(Calendar.DAY_OF_MONTH, 1); calSelectedDay = todayYmd(); showCalendar(); });

        LinearLayout wk = new LinearLayout(this); wk.setOrientation(LinearLayout.HORIZONTAL); wk.setPadding(0, dp(6), 0, dp(2));
        String[] wd = {"Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim"};
        for (String w : wd) { TextView t = text(w, 11, 0xFF687673); t.setGravity(Gravity.CENTER); wk.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); }
        content.addView(wk, new LinearLayout.LayoutParams(-1, -2));

        Calendar c = (Calendar) calCursor.clone(); c.set(Calendar.DAY_OF_MONTH, 1);
        int dow = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7; // lundi = 0
        int daysInMonth = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        int year = c.get(Calendar.YEAR), month = c.get(Calendar.MONTH);
        JSONArray ap = Store.appts(this);
        java.util.HashSet<String> work = new java.util.HashSet<>(), perso = new java.util.HashSet<>();
        for (int i = 0; i < ap.length(); i++) { JSONObject a = ap.optJSONObject(i); if (a == null) continue; if (a.optString("status", "active").equals("cancelled")) continue; String dt = a.optString("date"); if (a.optBoolean("perso")) perso.add(dt); else work.add(dt); }
        String today = todayYmd();
        int totalCells = dow + daysInMonth; int rows = (int) Math.ceil(totalCells / 7.0); int idx = 0;
        for (int r = 0; r < rows; r++) {
            LinearLayout rowL = new LinearLayout(this); rowL.setOrientation(LinearLayout.HORIZONTAL);
            for (int col = 0; col < 7; col++) {
                int dayNum = idx - dow + 1;
                LinearLayout cellBox = new LinearLayout(this); cellBox.setOrientation(LinearLayout.VERTICAL); cellBox.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(48), 1); clp.setMargins(dp(2), dp(2), dp(2), dp(2));
                if (dayNum >= 1 && dayNum <= daysInMonth) {
                    final String ymd = String.format(Locale.FRANCE, "%04d-%02d-%02d", year, month + 1, dayNum);
                    boolean sel = ymd.equals(calSelectedDay);
                    boolean isToday = ymd.equals(today);
                    cellBox.setBackground(sel ? roundedBg(cPrimary, dp(10)) : (isToday ? roundedBorder(cLight, 0xFFC2912F, dp(10), dp(2)) : roundedBg(0xFFFFFFFF, dp(10))));
                    TextView dn = text(String.valueOf(dayNum), 14, sel ? 0xFFFFFFFF : (isToday ? 0xFFB07A1E : 0xFF24312F)); dn.setGravity(Gravity.CENTER); if (isToday && !sel) dn.setTypeface(null, android.graphics.Typeface.BOLD); cellBox.addView(dn);
                    LinearLayout dots = new LinearLayout(this); dots.setOrientation(LinearLayout.HORIZONTAL); dots.setGravity(Gravity.CENTER);
                    if (work.contains(ymd)) dots.addView(dot(sel ? 0xFFFFFFFF : cPrimary));
                    if (perso.contains(ymd)) dots.addView(dot(sel ? 0xFFFFFFFF : 0xFFCE7E57));
                    cellBox.addView(dots);
                    cellBox.setOnClickListener(v -> { calSelectedDay = ymd; showCalendar(); });
                }
                rowL.addView(cellBox, clp);
                idx++;
            }
            content.addView(rowL, new LinearLayout.LayoutParams(-1, -2));
        }

        persoButton(() -> showAddPerso(calSelectedDay));
        if (!calSelectedDay.isEmpty()) {
            TextView h = text(dayHeader(calSelectedDay), 15, cPrimary); h.setPadding(dp(4), dp(14), dp(4), dp(6)); content.addView(h);
            ArrayList<JSONObject> dayList = new ArrayList<>();
            for (int i = 0; i < ap.length(); i++) { JSONObject a = ap.optJSONObject(i); if (a == null) continue; if (a.optString("status", "active").equals("cancelled")) continue; if (calSelectedDay.equals(a.optString("date"))) dayList.add(a); }
            dayList.sort((x, y) -> x.optString("time").compareTo(y.optString("time")));
            if (dayList.isEmpty()) paragraph("Aucun rendez-vous ce jour.");
            for (JSONObject a : dayList) addApptCard(a);
        }
        TextView tip = text("Appuyez sur un jour pour voir ses rendez-vous. Points bleus = rendez-vous clients, points orange = rendez-vous perso.", 12, 0xFF9AA8A3); tip.setPadding(dp(4), dp(14), dp(4), dp(4)); content.addView(tip);
    }
    private void renderWeek() {
        if (calWeekAnchor.isEmpty()) calWeekAnchor = calSelectedDay.isEmpty() ? todayYmd() : calSelectedDay;
        Calendar monday = parseYmd(calWeekAnchor);
        int dow = (monday.get(Calendar.DAY_OF_WEEK) + 5) % 7; // lundi = 0
        monday.add(Calendar.DAY_OF_MONTH, -dow);
        Calendar sunday = (Calendar) monday.clone(); sunday.add(Calendar.DAY_OF_MONTH, 6);
        LinearLayout nav = new LinearLayout(this); nav.setOrientation(LinearLayout.HORIZONTAL); nav.setGravity(Gravity.CENTER_VERTICAL);
        Button prev = navBtn("◀"); prev.setOnClickListener(v -> { Calendar c = parseYmd(calWeekAnchor); c.add(Calendar.DAY_OF_MONTH, -7); calWeekAnchor = ymdOf(c); showCalendar(); });
        Button next = navBtn("▶"); next.setOnClickListener(v -> { Calendar c = parseYmd(calWeekAnchor); c.add(Calendar.DAY_OF_MONTH, 7); calWeekAnchor = ymdOf(c); showCalendar(); });
        int dM = monday.get(Calendar.DAY_OF_MONTH), dS = sunday.get(Calendar.DAY_OF_MONTH);
        String lbl;
        if (monday.get(Calendar.MONTH) == sunday.get(Calendar.MONTH)) lbl = dM + " – " + dS + " " + MONTHS_FR[monday.get(Calendar.MONTH)] + " " + monday.get(Calendar.YEAR);
        else lbl = dM + " " + MONTHS_FR[monday.get(Calendar.MONTH)] + " – " + dS + " " + MONTHS_FR[sunday.get(Calendar.MONTH)] + " " + sunday.get(Calendar.YEAR);
        TextView mlabel = text(lbl, 17, 0xFF24312F); mlabel.setGravity(Gravity.CENTER);
        nav.addView(prev); nav.addView(mlabel, new LinearLayout.LayoutParams(0, -2, 1)); nav.addView(next);
        content.addView(nav, new LinearLayout.LayoutParams(-1, -2));
        secondary("Cette semaine", () -> { calWeekAnchor = todayYmd(); showCalendar(); });

        JSONArray ap = Store.appts(this);
        String today = todayYmd();
        Calendar day = (Calendar) monday.clone();
        for (int k = 0; k < 7; k++) {
            final String ymd = ymdOf(day);
            LinearLayout hrow = new LinearLayout(this); hrow.setOrientation(LinearLayout.HORIZONTAL); hrow.setGravity(Gravity.CENTER_VERTICAL);
            int hcolor = ymd.equals(today) ? cPrimary : 0xFF24312F;
            TextView h = text(dayHeader(ymd), 15, hcolor); h.setPadding(dp(4), dp(12), dp(4), dp(6));
            hrow.addView(h, new LinearLayout.LayoutParams(0, -2, 1));
            Button plus = chipBtn("➕ perso"); plus.setOnClickListener(v -> showAddPerso(ymd)); hrow.addView(plus);
            content.addView(hrow, new LinearLayout.LayoutParams(-1, -2));
            ArrayList<JSONObject> dayList = new ArrayList<>();
            for (int i = 0; i < ap.length(); i++) { JSONObject a = ap.optJSONObject(i); if (a == null) continue; if (a.optString("status", "active").equals("cancelled")) continue; if (ymd.equals(a.optString("date"))) dayList.add(a); }
            dayList.sort((x, y) -> x.optString("time").compareTo(y.optString("time")));
            if (dayList.isEmpty()) { TextView e = text("—", 13, 0xFFBFC9C5); e.setPadding(dp(6), 0, dp(4), dp(2)); content.addView(e); }
            for (JSONObject a : dayList) addApptCard(a);
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
    }
    private Calendar parseYmd(String ymd) {
        Calendar c = Calendar.getInstance();
        try { String[] s = ymd.split("-"); c.set(Integer.parseInt(s[0]), Integer.parseInt(s[1]) - 1, Integer.parseInt(s[2]), 0, 0, 0); c.set(Calendar.MILLISECOND, 0); } catch (Exception e) {}
        return c;
    }
    private String ymdOf(Calendar c) { return String.format(Locale.FRANCE, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)); }
    private String cap(String s) { return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.FRANCE) + s.substring(1); }
    private Button navBtn(String s) { Button b = new Button(this); b.setText(s); b.setAllCaps(false); b.setTextSize(16); b.setTextColor(cPrimary); b.setBackground(roundedBg(cLight, dp(12))); b.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(44))); return b; }
    private View dot(int color) { View v = new View(this); GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(color); v.setBackground(g); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(6), dp(6)); p.setMargins(dp(1), dp(2), dp(1), 0); v.setLayoutParams(p); return v; }

    private void showAddPerso(final String presetDay) { showAddPerso(presetDay, null); }
    private void showAddPerso(final String presetDay, final JSONObject existing) {
        setTab("Calendrier");
        heading(existing == null ? "Événement perso" : "Modifier l'événement perso");
        secondary("← Retour au calendrier", this::showCalendar);
        paragraph("Un événement personnel (sans SMS, juste pour vous) : il apparaît dans le calendrier pour éviter les doublons avec vos rendez-vous clients.");
        final EditText titleF = field("Titre (ex. Médecin, Déjeuner…)"); if (existing != null) titleF.setText(existing.optString("first"));
        final EditText noteF = field("Précision (facultatif)"); if (existing != null) noteF.setText(existing.optString("extra"));
        final String[] pd = { existing != null ? existing.optString("date") : (presetDay == null ? "" : presetDay) };
        final String[] ped = { existing != null && !existing.optString("endDate").isEmpty() ? existing.optString("endDate") : pd[0] };
        final String[] pt = { existing != null && !existing.optString("time").isEmpty() ? existing.optString("time") : "10:00" };
        final int[] pdur = { existing != null && existing.optInt("durationMin", 0) > 0 ? existing.optInt("durationMin") : 60 };
        final String[] pet = { existing != null && !existing.optString("endTime").isEmpty() ? existing.optString("endTime") : addMinutes(pt[0], pdur[0]) };
        final boolean[] sync = { false };
        final Button[] endTimeH = { null };
        content.addView(text("Date de début :", 13, cPrimary));
        final Button dateBtn = secondary(pd[0].isEmpty() ? "Choisir la date" : "Début : " + Store.fmtDate(pd[0]), null);
        content.addView(text("Date de fin (par défaut = début) :", 13, cPrimary));
        final Button endDateBtn = secondary(ped[0].isEmpty() ? "Choisir la date de fin" : "Fin : " + Store.fmtDate(ped[0]), null);
        dateBtn.setOnClickListener(v -> {
            Calendar cc = Calendar.getInstance();
            if (!pd[0].isEmpty()) { try { String[] s = pd[0].split("-"); cc.set(Integer.parseInt(s[0]), Integer.parseInt(s[1]) - 1, Integer.parseInt(s[2])); } catch (Exception e) {} }
            new DatePickerDialog(this, (d2, y, m, dd) -> { pd[0] = String.format(Locale.FRANCE, "%04d-%02d-%02d", y, m + 1, dd); dateBtn.setText("Début : " + Store.fmtDate(pd[0])); if (ped[0].isEmpty() || ped[0].compareTo(pd[0]) < 0) { ped[0] = pd[0]; endDateBtn.setText("Fin : " + Store.fmtDate(ped[0])); } }, cc.get(Calendar.YEAR), cc.get(Calendar.MONTH), cc.get(Calendar.DAY_OF_MONTH)).show();
        });
        endDateBtn.setOnClickListener(v -> {
            Calendar cc = Calendar.getInstance();
            String base = ped[0].isEmpty() ? pd[0] : ped[0];
            if (!base.isEmpty()) { try { String[] s = base.split("-"); cc.set(Integer.parseInt(s[0]), Integer.parseInt(s[1]) - 1, Integer.parseInt(s[2])); } catch (Exception e) {} }
            new DatePickerDialog(this, (d2, y, m, dd) -> { ped[0] = String.format(Locale.FRANCE, "%04d-%02d-%02d", y, m + 1, dd); endDateBtn.setText("Fin : " + Store.fmtDate(ped[0])); }, cc.get(Calendar.YEAR), cc.get(Calendar.MONTH), cc.get(Calendar.DAY_OF_MONTH)).show();
        });
        content.addView(text("Heure de début :", 13, cPrimary));
        final Button timeBtn = secondary("Heure de début : " + pt[0], null);
        timeBtn.setOnClickListener(v -> { String[] p = pt[0].split(":"); new TimePickerDialog(this, (t2, h, min) -> { pt[0] = String.format(Locale.FRANCE, "%02d:%02d", h, min); timeBtn.setText("Heure de début : " + pt[0]); pet[0] = addMinutes(pt[0], pdur[0]); if (endTimeH[0] != null) endTimeH[0].setText("Heure de fin : " + pet[0]); }, Integer.parseInt(p[0]), Integer.parseInt(p[1]), true).show(); });
        content.addView(text("Durée (ou choisissez l'heure de fin) :", 13, cPrimary));
        final Spinner durSpin = new Spinner(this); durSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, durLabels())); content.addView(durSpin, new LinearLayout.LayoutParams(-1, dp(48)));
        { int di = durIndexOf(pdur[0]); if (di >= 0) durSpin.setSelection(di); }
        final Button endTimeBtn = secondary("Heure de fin : " + pet[0], null); endTimeH[0] = endTimeBtn;
        durSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> a, View v, int pos, long id) { if (sync[0]) return; pdur[0] = DUR_MIN[pos]; pet[0] = addMinutes(pt[0], pdur[0]); endTimeBtn.setText("Heure de fin : " + pet[0]); }
            public void onNothingSelected(AdapterView<?> a) {}
        });
        endTimeBtn.setOnClickListener(v -> { String[] p = pet[0].split(":"); new TimePickerDialog(this, (t2, h, min) -> { pet[0] = String.format(Locale.FRANCE, "%02d:%02d", h, min); endTimeBtn.setText("Heure de fin : " + pet[0]); int diff = minutesDiff(pt[0], pet[0]); if (diff <= 0) diff = 15; pdur[0] = diff; int di = durIndexOf(pdur[0]); sync[0] = true; if (di >= 0) durSpin.setSelection(di); sync[0] = false; }, Integer.parseInt(p[0]), Integer.parseInt(p[1]), true).show(); });
        action(existing == null ? "Enregistrer l'événement perso" : "Enregistrer les modifications", () -> savePerso(titleF.getText().toString().trim(), noteF.getText().toString().trim(), pd[0], pt[0], ped[0].isEmpty() ? pd[0] : ped[0], pet[0], pdur[0], existing == null ? null : existing.optString("id")));
    }
    private void savePerso(String title, String note, String day, String time, String endDay, String endTime, int durMin, String editId) {
        if (title.isEmpty() || day.isEmpty()) { Toast.makeText(this, "Titre et date sont obligatoires.", Toast.LENGTH_LONG).show(); return; }
        int ns = toMin(time); int ne = ns + durMin; if (ne <= ns) ne = ns + 60;
        String conflict = findOverlap(day, ns, ne, editId);
        if (conflict != null) {
            new AlertDialog.Builder(this).setTitle("⚠️ Chevauchement")
                    .setMessage("Cet événement (" + time + " → " + endTime + ") chevauche :\n\n" + conflict + "\n\nL'enregistrer quand même ?")
                    .setNegativeButton("Annuler", null)
                    .setPositiveButton("Enregistrer quand même", (d, w) -> doSavePerso(title, note, day, time, endDay, endTime, durMin, editId)).show();
            return;
        }
        doSavePerso(title, note, day, time, endDay, endTime, durMin, editId);
    }
    private void doSavePerso(String title, String note, String day, String time, String endDay, String endTime, int durMin, String editId) {
        try {
            JSONArray appts = Store.appts(this);
            JSONObject a = null;
            if (editId != null) { for (int i = 0; i < appts.length(); i++) { JSONObject x = appts.optJSONObject(i); if (x != null && editId.equals(x.optString("id"))) { a = x; break; } } }
            boolean isNew = (a == null);
            if (isNew) { a = new JSONObject(); a.put("id", UUID.randomUUID().toString()); a.put("perso", true); a.put("phone", ""); a.put("last", ""); a.put("status", "active"); a.put("confirmed", false); a.put("reminder", false); a.put("reminderSent", true); }
            a.put("first", title); a.put("extra", note);
            a.put("date", day); a.put("time", time);
            a.put("endDate", endDay == null || endDay.isEmpty() ? day : endDay); a.put("endTime", endTime); a.put("durationMin", durMin);
            if (isNew) appts.put(a);
            Store.saveAppts(this, appts);
            Store.cancelNotify(this, a.optString("id")); Store.scheduleNotify(this, a);
            calSelectedDay = day;
            Toast.makeText(this, isNew ? "Événement perso ajouté." : "Événement perso modifié.", Toast.LENGTH_SHORT).show();
            showCalendar();
        } catch (Exception e) { Toast.makeText(this, "Erreur : " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }
}
