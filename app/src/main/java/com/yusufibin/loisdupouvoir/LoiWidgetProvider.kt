package com.yusufibin.loisdupouvoir

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews

/** Widget d'écran d'accueil qui affiche la loi du jour. */
class LoiWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) mettreAJour(context, appWidgetManager, id)
        MiseAJourQuotidienne.programmer(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle
    ) {
        mettreAJour(context, appWidgetManager, appWidgetId)
    }

    override fun onEnabled(context: Context) {
        MiseAJourQuotidienne.programmer(context)
    }

    override fun onDisabled(context: Context) {
        // Plus aucun widget : on laisse l'alarme, elle est sans effet notable et sera reprogrammée.
    }

    companion object {
        fun mettreAJour(context: Context, mgr: AppWidgetManager, id: Int) {
            val loi = LoiDuJour.loiDuJour()
            val vues = RemoteViews(context.packageName, R.layout.widget_loi)

            vues.setTextViewText(R.id.widget_numero, context.getString(R.string.loi_numero, loi.numero))
            vues.setTextViewText(R.id.widget_titre, loi.titre)
            vues.setTextViewText(R.id.widget_resume, loi.resume)

            // Adapte la taille du texte à la hauteur du widget (redimensionnable).
            val options = mgr.getAppWidgetOptions(id)
            val hauteur = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
            val largeur = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
            val titreSp: Float
            val resumeSp: Float
            val lignesResume: Int
            when {
                hauteur in 1..129 -> { titreSp = 14f; resumeSp = 11f; lignesResume = 2 }
                hauteur >= 230 -> { titreSp = 20f; resumeSp = 15f; lignesResume = 8 }
                else -> { titreSp = 16f; resumeSp = 13f; lignesResume = 4 }
            }
            val facteur = if (largeur in 1..199) 0.9f else 1f
            vues.setTextViewTextSize(R.id.widget_titre, TypedValue.COMPLEX_UNIT_SP, titreSp * facteur)
            vues.setTextViewTextSize(R.id.widget_resume, TypedValue.COMPLEX_UNIT_SP, resumeSp * facteur)
            vues.setInt(R.id.widget_resume, "setMaxLines", lignesResume)

            // Un appui ouvre l'application.
            val ouvrir = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(
                context, 0, ouvrir,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            vues.setOnClickPendingIntent(R.id.widget_racine, pi)

            mgr.updateAppWidget(id, vues)
        }
    }
}
