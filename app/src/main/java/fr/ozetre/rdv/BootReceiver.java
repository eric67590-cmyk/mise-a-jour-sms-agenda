package fr.ozetre.rdv;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Replanifie tous les rappels après un redémarrage du téléphone. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        if (intent != null && Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            Store.rescheduleAll(c);
        }
    }
}
