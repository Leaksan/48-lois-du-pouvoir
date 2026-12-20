package com.yusufibin.loisdupouvoir

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

/** Programme et exécute la mise à jour quotidienne du widget juste après minuit. */
object MiseAJourQuotidienne {
    private const val TAG = "LoisDuPouvoir"
    const val ACTION_MINUIT = "com.yusufibin.loisdupouvoir.MISE_A_JOUR_MINUIT"
    /** v1.5 : rafraîchissement périodique de secours (toutes les 30 minutes environ). */
    const val ACTION_PERIODIQUE = "com.yusufibin.loisdupouvoir.RAFRAICHIR_PERIODIQUE"
    private const val CODE = 4801
    private const val CODE_PERIODIQUE = 4802
    private const val PERIODE_MS = 30 * 60_000L

    private fun pendingIntent(context: Context, action: String, code: Int): PendingIntent {
        val intent = Intent(context, RecepteurQuotidien::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            context, code, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * (Re)programme l'alarme du prochain minuit local + 1 minute, et le rafraîchissement périodique.
     * Exacte seulement si l'autorisation d'alarme exacte est accordée (Android 12+), sinon inexacte
     * mais autorisée même en veille (setAndAllowWhileIdle), sans permission spéciale.
     */
    fun programmer(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val quand = LoiDuJour.prochainMinuitPlusUneMinute()
        val pi = pendingIntent(context, ACTION_MINUIT, CODE)
        val exactAutorise = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            try { am.canScheduleExactAlarms() } catch (e: Exception) { false }
        var ok = false
        if (exactAutorise) {
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quand, pi)
                ok = true
            } catch (e: SecurityException) {
                ok = false
            }
        }
        if (!ok) {
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quand, pi)
            } catch (e: Exception) {
                try { am.set(AlarmManager.RTC_WAKEUP, quand, pi) } catch (e2: Exception) { Log.w(TAG, "alarme minuit", e2) }
            }
        }
        programmerPeriodique(context)
    }

    /** Secours : réveille l'application environ toutes les 30 minutes pour rafraîchir le widget si besoin. */
    fun programmerPeriodique(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(context, ACTION_PERIODIQUE, CODE_PERIODIQUE)
        val quand = System.currentTimeMillis() + PERIODE_MS
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quand, pi)
        } catch (e: Exception) {
            try { am.set(AlarmManager.RTC_WAKEUP, quand, pi) } catch (e2: Exception) { Log.w(TAG, "alarme périodique", e2) }
        }
    }

    /** Rafraîchit tous les widgets posés sur l'écran d'accueil. */
    fun rafraichirWidgets(context: Context) {
        try {
            val mgr = AppWidgetManager.getInstance(context)
            val composant = ComponentName(context, LoiWidgetProvider::class.java)
            val ids = mgr.getAppWidgetIds(composant)
            for (id in ids) {
                try {
                    LoiWidgetProvider.mettreAJour(context, mgr, id)
                } catch (e: Exception) {
                    Log.w(TAG, "widget " + id, e)
                }
            }
            if (ids.isNotEmpty()) {
                // Demande aussi au fournisseur de se redessiner (certains lanceurs gardent l'ancienne vue).
                val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                    .setComponent(composant)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                context.sendBroadcast(intent)
            }
        } catch (e: Exception) {
            Log.w(TAG, "rafraîchissement widgets", e)
        }
    }
}

/**
 * Reçoit l'alarme de minuit, le rafraîchissement périodique, le démarrage du téléphone,
 * les changements d'heure, de date, de fuseau horaire et la mise à jour de l'application.
 */
class RecepteurQuotidien : BroadcastReceiver() {
    private companion object {
        val ACTIONS_CONNUES = setOf(
            MiseAJourQuotidienne.ACTION_MINUIT,
            MiseAJourQuotidienne.ACTION_PERIODIQUE,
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
