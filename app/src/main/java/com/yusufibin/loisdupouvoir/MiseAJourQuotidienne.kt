package com.yusufibin.loisdupouvoir

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log

/** Programme et exécute la mise à jour quotidienne du widget juste après minuit. */
object MiseAJourQuotidienne {
    private const val TAG = "LoisDuPouvoir"
    const val ACTION_MINUIT = "com.yusufibin.loisdupouvoir.MISE_A_JOUR_MINUIT"
    private const val CODE = 4801

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, RecepteurQuotidien::class.java).setAction(ACTION_MINUIT)
        return PendingIntent.getBroadcast(
            context, CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** (Re)programme une alarme inexacte pour le prochain minuit local + 1 minute. */
    fun programmer(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val quand = LoiDuJour.prochainMinuitPlusUneMinute()
        val pi = pendingIntent(context)
        try {
            // Inexacte, mais bornée à une fenêtre de 10 minutes après 00:01 (pas besoin de permission d'alarme exacte).
            am.setWindow(AlarmManager.RTC_WAKEUP, quand, 10 * 60_000L, pi)
        } catch (e: Exception) {
            am.set(AlarmManager.RTC_WAKEUP, quand, pi)
        }
    }

    /** Rafraîchit tous les widgets posés sur l'écran d'accueil. */
    fun rafraichirWidgets(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val ids = mgr.getAppWidgetIds(ComponentName(context, LoiWidgetProvider::class.java))
        for (id in ids) {
            LoiWidgetProvider.mettreAJour(context, mgr, id)
        }
    }
}

/**
 * Reçoit l'alarme de minuit, le démarrage du téléphone, les changements d'heure,
 * de date, de fuseau horaire et la mise à jour de l'application.
 */
class RecepteurQuotidien : BroadcastReceiver() {
    private companion object {
        val ACTIONS_CONNUES = setOf(
            MiseAJourQuotidienne.ACTION_MINUIT,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
        )
    }


    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in ACTIONS_CONNUES) return
        MiseAJourQuotidienne.rafraichirWidgets(context)
        MiseAJourQuotidienne.programmer(context)
    }
}
