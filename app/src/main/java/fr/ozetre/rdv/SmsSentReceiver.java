package fr.ozetre.rdv;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Reçoit le résultat réel de l'envoi d'un SMS (parti ou échec) et met à jour le journal + alerte en cas d'échec. */
public class SmsSentReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        String logId = intent.getStringExtra("logId");
        if (logId == null) return;
        boolean ok = (getResultCode() == Activity.RESULT_OK);
        Store.markSent(c, logId, ok);
        if (!ok) {
            ReminderReceiver.notify(c, "⚠️ SMS non envoyé", "Un SMS n'a pas pu partir (réseau ou numéro). Vérifiez le journal des SMS.");
        }
    }
}
