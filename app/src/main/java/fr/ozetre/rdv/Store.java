package fr.ozetre.rdv;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.telephony.SmsManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;

/** Données partagées (clients, rendez-vous, réglages) + envoi SMS + planification des rappels. */
public class Store {
    static final String PREF = "ozetre_rdv";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREF, Context.MODE_PRIVATE); }

    static JSONArray arr(Context c, String key) {
        try { return new JSONArray(prefs(c).getString(key, "[]")); } catch (Exception e) { return new JSONArray(); }
    }
    static void putArr(Context c, String key, JSONArray a) { prefs(c).edit().putString(key, a.toString()).apply(); }

    static JSONArray people(Context c) { return arr(c, "people"); }
    static JSONArray appts(Context c) { return arr(c, "appts"); }
    static void savePeople(Context c, JSONArray a) { putArr(c, "people", a); }
    static void saveAppts(Context c, JSONArray a) { putArr(c, "appts", a); }

    // --- Réglages ---
    static String confirmText(Context c) { return prefs(c).getString("confirmText", "Bonjour {prenom}, je vous confirme votre rendez-vous au cabinet Oz-Être le {date} à {heure}. À bientôt."); }
    static String remindText(Context c) { return prefs(c).getString("remindText", "Bonjour {prenom}, petit rappel pour votre rendez-vous le {date} à {heure} au cabinet Oz-Être. Au plaisir de vous accueillir."); }
    static String moveText(Context c) { return prefs(c).getString("moveText", "Bonjour {prenom}, suite à votre demande, votre rendez-vous est décalé au {date} à {heure} au cabinet Oz-Être. À bientôt."); }
    static void setMoveText(Context c, String s) { prefs(c).edit().putString("moveText", s == null ? "" : s).apply(); }
    static String cancelText(Context c) { return prefs(c).getString("cancelText", "Bonjour {prenom}, votre rendez-vous du {date} à {heure} au cabinet Oz-Être est annulé. Pour reprendre rendez-vous, contactez-moi. À bientôt."); }
    static void setCancelText(Context c, String s) { prefs(c).edit().putString("cancelText", s == null ? "" : s).apply(); }
    // Texte de confirmation utilisé QUAND une prestation est choisie (sinon on utilise confirmText).
    static String confirmPrestaText(Context c) { return prefs(c).getString("confirmPrestaText", "Bonjour {prenom}, je vous confirme votre rendez-vous pour une {prestation} (durée : {duree}) au cabinet Oz-Être le {date} à {heure}, au cabinet OZ-ÊTRE, situé au : 17 Rue de la Rochette\n67590 SCHWEIGHOUSE-SUR-MODER\n( C'est dans une impasse , maison de droite\nJe vous invite à visiter mon site internet (www.oz-etre.fr) pour découvrir mes prestations et en savoir plus sur mon approche, ainsi que les tarifs.\nAu plaisir de vous accueillir,\nBien cordialement,\nÉric Grathwohl\nPraticien en thérapie appliquée du comportement, TCC, hypnose\nwww.oz-etre.fr"); }
    static void setConfirmPrestaText(Context c, String s) { prefs(c).edit().putString("confirmPrestaText", s == null ? "" : s).apply(); }
    // --- Prestations (nom + durée en minutes) ---
    static JSONArray prestations(Context c) {
        JSONArray a = arr(c, "prestations");
        if (a.length() == 0 && !prefs(c).getBoolean("prestInit", false)) {
            try { a.put(presta("Séance de TCC", 60)); a.put(presta("Massage bien-être", 60)); } catch (Exception e) { /* ignore */ }
            prefs(c).edit().putBoolean("prestInit", true).apply();
            putArr(c, "prestations", a);
        }
        return a;
    }
    static JSONObject presta(String name, int min) throws org.json.JSONException { return presta(name, min, 0xFF2E7D6B, 0); }
    static JSONObject presta(String name, int min, int color, double price) throws org.json.JSONException {
        JSONObject o = new JSONObject(); o.put("id", java.util.UUID.randomUUID().toString()); o.put("name", name); o.put("min", min); o.put("color", color); o.put("price", price); return o;
    }
    static String fmtPrix(double euros) {
        if (euros <= 0) return "";
        if (euros == Math.floor(euros)) return ((int) euros) + " €";
        return String.format(java.util.Locale.FRANCE, "%.2f €", euros);
    }
    static void savePrestations(Context c, JSONArray a) { putArr(c, "prestations", a); }
    static String fmtDuree(int min) {
        if (min <= 0) return "";
        int h = min / 60, m = min % 60;
        if (h == 0) return m + " min";
        if (m == 0) return h + " h";
        return h + " h " + (m < 10 ? "0" + m : "" + m);
    }
    static boolean autoCancel(Context c) { return prefs(c).getBoolean("autoCancel", true); }
    static void setAutoCancel(Context c, boolean b) { prefs(c).edit().putBoolean("autoCancel", b).apply(); }
    static int reminderDays(Context c) { return prefs(c).getInt("reminderDays", 1); }
    static int reminderHour(Context c) { return prefs(c).getInt("reminderHour", 18); }
    static boolean autoReminder(Context c) { return prefs(c).getBoolean("autoReminder", true); }
    static boolean autoConfirm(Context c) { return prefs(c).getBoolean("autoConfirm", true); }
    static void setSettings(Context c, String confirm, String remind, int days, int hour, boolean autoRem, boolean autoConf) {
        prefs(c).edit().putString("confirmText", confirm).putString("remindText", remind)
                .putInt("reminderDays", days).putInt("reminderHour", hour)
                .putBoolean("autoReminder", autoRem).putBoolean("autoConfirm", autoConf).apply();
    }
    static String companyName(Context c) { return prefs(c).getString("companyName", ""); }
    static void setCompanyName(Context c, String s) { prefs(c).edit().putString("companyName", s == null ? "" : s.trim()).apply(); }
    static int themePreset(Context c) { return prefs(c).getInt("themePreset", 9); }
    static void setThemePreset(Context c, int i) { prefs(c).edit().putInt("themePreset", i).apply(); }
    static boolean notifyEnabled(Context c) { return prefs(c).getBoolean("notifyEnabled", false); }
    static int notifyMinutes(Context c) { return prefs(c).getInt("notifyMinutes", 60); }
    static void setNotify(Context c, boolean enabled, int minutes) { prefs(c).edit().putBoolean("notifyEnabled", enabled).putInt("notifyMinutes", minutes).apply(); }
    static int backupNum(Context c) { return prefs(c).getInt("backupNum", 0); }
    static void incBackupNum(Context c) { prefs(c).edit().putInt("backupNum", backupNum(c) + 1).apply(); }
    static boolean autoBackup(Context c) { return prefs(c).getBoolean("autoBackup", true); }
    static void setAutoBackup(Context c, boolean b) { prefs(c).edit().putBoolean("autoBackup", b).apply(); }
    static long lastAutoBackup(Context c) { return prefs(c).getLong("lastAutoBackup", 0); }
    static void setLastAutoBackup(Context c, long t) { prefs(c).edit().putLong("lastAutoBackup", t).apply(); }
    static boolean lockEnabled(Context c) { return prefs(c).getBoolean("lockEnabled", false); }
    static void setLockEnabled(Context c, boolean b) { prefs(c).edit().putBoolean("lockEnabled", b).apply(); }
    static String lockPin(Context c) { return prefs(c).getString("lockPin", ""); }
    static void setLockPin(Context c, String s) { prefs(c).edit().putString("lockPin", s == null ? "" : s).apply(); }
    static boolean lockBio(Context c) { return prefs(c).getBoolean("lockBio", false); }
    static void setLockBio(Context c, boolean b) { prefs(c).edit().putBoolean("lockBio", b).apply(); }
    // --- Licence / abonnement ---
    static String licKey(Context c) { return prefs(c).getString("licKey", ""); }
    static void setLicKey(Context c, String s) { prefs(c).edit().putString("licKey", s == null ? "" : s.trim()).apply(); }
    static void setLic(Context c, boolean active, String expiry, String name, long t) { prefs(c).edit().putBoolean("licActive", active).putString("licExpiry", expiry == null ? "" : expiry).putString("licName", name == null ? "" : name).putLong("licCheck", t).apply(); }
    static boolean licActive(Context c) { return prefs(c).getBoolean("licActive", false); }
    static String licExpiry(Context c) { return prefs(c).getString("licExpiry", ""); }
    static String licName(Context c) { return prefs(c).getString("licName", ""); }
    static long licCheck(Context c) { return prefs(c).getLong("licCheck", 0); }
    // --- Mise à jour de l'app ---
    static void setUpdate(Context c, int ver, String vname, String url, String note) { prefs(c).edit().putInt("updVer", ver).putString("updName", vname == null ? "" : vname).putString("updUrl", url == null ? "" : url).putString("updNote", note == null ? "" : note).apply(); }
    static int updVer(Context c) { return prefs(c).getInt("updVer", 0); }
    static String updName(Context c) { return prefs(c).getString("updName", ""); }
    static String updUrl(Context c) { return prefs(c).getString("updUrl", ""); }
    static String updNote(Context c) { return prefs(c).getString("updNote", ""); }

    // --- Utilitaires ---
    static String fmtDate(String d) {
        if (d == null || d.length() < 10) return d == null ? "" : d;
        return d.substring(8, 10) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4);
    }
    static String buildMessage(String tpl, JSONObject a) {
        String first = a.optString("first");
        String last = a.optString("last");
        String civ = a.optString("civ"); // "", "M.", "Mme"
        String civFull = civ.equals("M.") ? "Monsieur" : civ.equals("Mme") ? "Madame" : "";
        // Formule d'appel : par défaut le prénom ; si une civilité est choisie, « Monsieur/Madame + Nom ».
        String greeting;
        if (!civFull.isEmpty()) greeting = civFull + (last.isEmpty() ? (first.isEmpty() ? "" : " " + first) : " " + last);
        else greeting = first;
        String presta = a.optString("prestation");
        String duree = fmtDuree(a.optInt("durationMin", 0));
        return tpl.replace("{salutation}", greeting)
                .replace("{prenom}", greeting)
                .replace("{nom}", last)
                .replace("{civilite}", civFull)
                .replace("{prestation}", presta)
                .replace("{duree}", duree)
                .replace("{date}", fmtDate(a.optString("date")))
                .replace("{heure}", a.optString("time"));
    }

    static boolean hasSmsPermission(Context c) {
        return c.checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED;
    }
    static void sendSms(Context c, String phone, String body) { sendSms(c, phone, body, "", "SMS"); }
    static void sendSms(Context c, String phone, String body, String name, String type) {
        String logId = System.currentTimeMillis() + "-" + Integer.toHexString((phone + "|" + body + "|" + Math.random()).hashCode());
        logPending(c, logId, name, phone, type, body);
        if (!hasSmsPermission(c)) { markSent(c, logId, false); throw new SecurityException("Autorisation SMS non accordée"); }
        SmsManager sm = (Build.VERSION.SDK_INT >= 31) ? c.getSystemService(SmsManager.class) : SmsManager.getDefault();
        ArrayList<String> parts = sm.divideMessage(body);
        ArrayList<PendingIntent> sents = new ArrayList<>();
        PendingIntent pi = sentPI(c, logId);
        for (int i = 0; i < parts.size(); i++) sents.add(pi);
        sm.sendMultipartTextMessage(phone, null, parts, sents, null);
    }
    static PendingIntent sentPI(Context c, String logId) {
        Intent i = new Intent(c, SmsSentReceiver.class);
        i.setAction("SMS_SENT"); i.putExtra("logId", logId); i.setData(Uri.parse("ozrdv://sent/" + logId));
        return PendingIntent.getBroadcast(c, logId.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    static void logSent(Context c, String name, String phone, String type) {
        try {
            JSONArray log = arr(c, "sentLog");
            JSONObject e = new JSONObject();
            e.put("name", name == null ? "" : name.trim()); e.put("phone", phone == null ? "" : phone); e.put("type", type == null ? "" : type);
            e.put("when", String.format(java.util.Locale.FRANCE, "%1$td/%1$tm/%1$tY %1$tH:%1$tM", java.util.Calendar.getInstance()));
            log.put(e);
            while (log.length() > 500) log.remove(0);
            putArr(c, "sentLog", log);
        } catch (Exception ex) { /* ignore */ }
    }
    static JSONArray sentLog(Context c) { return arr(c, "sentLog"); }
    static void setSentLog(Context c, JSONArray a) { putArr(c, "sentLog", a); }
    static void logPending(Context c, String logId, String name, String phone, String type, String body) {
        try {
            JSONArray log = arr(c, "sentLog");
            JSONObject e = new JSONObject();
            e.put("id", logId); e.put("name", name == null ? "" : name.trim()); e.put("phone", phone == null ? "" : phone); e.put("type", type == null ? "" : type); e.put("body", body == null ? "" : body);
            e.put("when", String.format(java.util.Locale.FRANCE, "%1$td/%1$tm/%1$tY %1$tH:%1$tM", java.util.Calendar.getInstance()));
            e.put("status", "pending");
            log.put(e);
            while (log.length() > 500) log.remove(0);
            putArr(c, "sentLog", log);
        } catch (Exception ex) { /* ignore */ }
    }
    static void logAffiche(Context c, String name, String phone, String type, String body, String image) {
        try {
            JSONArray log = arr(c, "sentLog");
            JSONObject e = new JSONObject();
            e.put("id", System.currentTimeMillis() + "-" + Integer.toHexString((phone + "|" + body + "|" + Math.random()).hashCode()));
            e.put("name", name == null ? "" : name.trim()); e.put("phone", phone == null ? "" : phone); e.put("type", type == null ? "" : type); e.put("body", body == null ? "" : body);
            e.put("when", String.format(java.util.Locale.FRANCE, "%1$td/%1$tm/%1$tY %1$tH:%1$tM", java.util.Calendar.getInstance()));
            e.put("status", "mms"); e.put("image", image == null ? "" : image);
            log.put(e);
            while (log.length() > 500) log.remove(0);
            putArr(c, "sentLog", log);
        } catch (Exception ex) { /* ignore */ }
    }
    static void markSent(Context c, String logId, boolean ok) {
        try {
            JSONArray log = arr(c, "sentLog");
            for (int i = log.length() - 1; i >= 0; i--) {
                JSONObject e = log.optJSONObject(i);
                if (e != null && logId.equals(e.optString("id"))) {
                    if (!ok) e.put("status", "fail");
                    else if (!"fail".equals(e.optString("status"))) e.put("status", "sent");
                    break;
                }
            }
            putArr(c, "sentLog", log);
        } catch (Exception ex) { /* ignore */ }
    }

    static long apptTime(JSONObject a) {
        try {
            String[] d = a.optString("date").split("-");
            String[] t = a.optString("time", "10:00").split(":");
            Calendar cal = Calendar.getInstance();
            cal.set(Integer.parseInt(d[0]), Integer.parseInt(d[1]) - 1, Integer.parseInt(d[2]),
                    Integer.parseInt(t[0]), Integer.parseInt(t[1]), 0);
            cal.set(Calendar.MILLISECOND, 0);
            return cal.getTimeInMillis();
        } catch (Exception e) { return 0; }
    }

    static long reminderTime(Context c, JSONObject a) {
        if (a.optLong("reminderAt", 0) > 0) return a.optLong("reminderAt");
        try {
            String[] d = a.optString("date").split("-");
            Calendar cal = Calendar.getInstance();
            cal.set(Integer.parseInt(d[0]), Integer.parseInt(d[1]) - 1, Integer.parseInt(d[2]), 0, 0, 0);
            cal.set(Calendar.MILLISECOND, 0);
            int days = a.has("reminderDays") ? a.optInt("reminderDays") : reminderDays(c);
            int hour = a.has("reminderHour") ? a.optInt("reminderHour") : reminderHour(c);
            cal.add(Calendar.DAY_OF_MONTH, -days);
            cal.set(Calendar.HOUR_OF_DAY, hour);
            cal.set(Calendar.MINUTE, 0);
            return cal.getTimeInMillis();
        } catch (Exception e) { return 0; }
    }

    static PendingIntent reminderPI(Context c, String id) {
        Intent i = new Intent(c, ReminderReceiver.class);
        i.setAction("SEND_REMINDER");
        i.putExtra("id", id);
        i.setData(Uri.parse("ozrdv://reminder/" + id));
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, id.hashCode(), i, flags);
    }

    static void scheduleReminder(Context c, JSONObject a) {
        if (!autoReminder(c)) return;
        if (a.optBoolean("reminderSent")) return;
        String status = a.optString("status", "active");
        if (status.equals("cancelled") || status.equals("completed")) return;
        long now = System.currentTimeMillis();
        if (apptTime(a) <= now) return; // rendez-vous déjà passé
        long when = reminderTime(c, a);
        if (when < now) when = now + 60_000; // heure de rappel déjà dépassée mais RDV à venir : bientôt
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = reminderPI(c, a.optString("id"));
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
        } catch (SecurityException e) {
            am.set(AlarmManager.RTC_WAKEUP, when, pi);
        }
    }

    static void cancelReminder(Context c, String id) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(reminderPI(c, id));
    }

    static PendingIntent notifyPI(Context c, String id) {
        Intent i = new Intent(c, ReminderReceiver.class);
        i.setAction("NOTIFY_RDV");
        i.putExtra("id", id);
        i.putExtra("kind", "notify");
        i.setData(Uri.parse("ozrdv://notify/" + id));
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, ("notify_" + id).hashCode(), i, flags);
    }
    static void scheduleNotify(Context c, JSONObject a) {
        if (!notifyEnabled(c)) return;
        String status = a.optString("status", "active");
        if (status.equals("cancelled") || status.equals("completed")) return;
        long now = System.currentTimeMillis();
        long appt = apptTime(a);
        if (appt <= now) return;
        long when = appt - notifyMinutes(c) * 60000L;
        if (when < now) when = now + 5000;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = notifyPI(c, a.optString("id"));
        try { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi); }
        catch (SecurityException e) { am.set(AlarmManager.RTC_WAKEUP, when, pi); }
    }
    static void cancelNotify(Context c, String id) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(notifyPI(c, id));
    }

    static void rescheduleAll(Context c) {
        JSONArray a = appts(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) { scheduleReminder(c, o); scheduleNotify(c, o); }
        }
    }

    static JSONObject findAppt(Context c, String id) {
        JSONArray a = appts(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && id.equals(o.optString("id"))) return o;
        }
        return null;
    }

    static void updateAppt(Context c, JSONObject appt) {
        JSONArray a = appts(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && appt.optString("id").equals(o.optString("id"))) {
                try { a.put(i, appt); } catch (Exception e) { /* ignore */ }
                break;
            }
        }
        saveAppts(c, a);
    }
}
