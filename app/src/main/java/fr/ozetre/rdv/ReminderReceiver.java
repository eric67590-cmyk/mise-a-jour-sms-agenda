package fr.ozetre.rdv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONObject;

/** Déclenché par l'alarme : envoie automatiquement le SMS de rappel, puis prévient par une notification. */
public class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        String id = intent.getStringExtra("id");
        if (id == null) return;
        JSONObject a = Store.findAppt(c, id);
        if (a == null) return;
        String status = a.optString("status", "active");
        if (status.equals("cancelled") || status.equals("completed")) return;
        if ("notify".equals(intent.getStringExtra("kind"))) {
            notify(c, "Rendez-vous bientôt", a.optString("first") + " " + a.optString("last") + " à " + a.optString("time"));
            return;
        }
        if (a.optBoolean("reminderSent")) return;
        String phone = a.optString("phone");
        if (phone.isEmpty()) return;
        if (!Store.hasSmsPermission(c)) { notify(c, "Rappel non envoyé", a.optString("first") + " " + a.optString("last") + " : autorisation SMS désactivée (voir Réglages)."); return; }
        String body = Store.buildMessage(Store.remindText(c), a);
        try {
            Store.sendSms(c, phone, body, a.optString("first") + " " + a.optString("last"), "Rappel");
        } catch (Exception e) {
            notify(c, "Échec du rappel", a.optString("first") + " " + a.optString("last") + " : " + e.getMessage());
            return;
        }
        try { a.put("reminderSent", true); a.put("reminder", true); Store.updateAppt(c, a); } catch (Exception e) { /* ignore */ }
        notify(c, "Rappel envoyé", a.optString("first") + " " + a.optString("last") + " — " + phone);
    }

    static void notify(Context c, String title, String text) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            String ch = "ozrdv";
            NotificationChannel channel = new NotificationChannel(ch, "Oz-Être RDV", NotificationManager.IMPORTANCE_DEFAULT);
            nm.createNotificationChannel(channel);
            Notification n = new Notification.Builder(c, ch)
                    .setSmallIcon(android.R.drawable.ic_dialog_email)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setAutoCancel(true)
                    .build();
            nm.notify((int) (System.currentTimeMillis() % Integer.MAX_VALUE), n);
        } catch (Exception e) { /* ignore */ }
    }
}
