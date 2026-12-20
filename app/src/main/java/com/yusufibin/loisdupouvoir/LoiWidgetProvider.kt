package com.yusufibin.loisdupouvoir

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat

/** Widget d'écran d'accueil Liquid Glass affichant l'entrée du jour (Loi ou Citation). */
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
        // L'alarme reste inoffensive et sera reprogrammée au prochain widget.
    }

    companion object {
        fun mettreAJour(context: Context, mgr: AppWidgetManager, id: Int) {
            val entree = LoiDuJour.entreeDuJour(context)
            val vues = RemoteViews(context.packageName, R.layout.widget_loi)

            when (entree) {
                is EntreeDuJour.EntreeLoi -> {
                    val loi = entree.loi
                    vues.setTextViewText(R.id.widget_pastille_source, context.getString(R.string.pastille_lois))
                    vues.setInt(R.id.widget_pastille_source, "setBackgroundResource", R.drawable.pastille_lois)
                    vues.setTextColor(R.id.widget_pastille_source, ContextCompat.getColor(context, R.color.or_doux))

                    vues.setTextViewText(R.id.widget_pastille_secondaire, context.getString(R.string.loi_numero, loi.numero))
                    vues.setInt(R.id.widget_pastille_secondaire, "setBackgroundResource", R.drawable.pastille_neutre)
                    vues.setTextColor(R.id.widget_pastille_secondaire, ContextCompat.getColor(context, R.color.texte_principal))

                    vues.setTextViewText(R.id.widget_titre, loi.titre)
                    vues.setViewVisibility(R.id.widget_auteur, View.GONE)
                    vues.setTextViewText(R.id.widget_resume, loi.resume)
                    vues.setViewVisibility(R.id.widget_resume, View.VISIBLE)
                }
                is EntreeDuJour.EntreeCitation -> {
                    val c = entree.citation
                    vues.setTextViewText(
                        R.id.widget_pastille_source,
                        context.getString(if (c.conseil) R.string.pastille_conseil else R.string.pastille_citation)
                    )
                    vues.setInt(R.id.widget_pastille_source, "setBackgroundResource", R.drawable.pastille_citation)
                    vues.setTextColor(R.id.widget_pastille_source, ContextCompat.getColor(context, R.color.violet_citation))

                    vues.setTextViewText(R.id.widget_pastille_secondaire, context.getString(c.theme.labelRes))
                    vues.setInt(R.id.widget_pastille_secondaire, "setBackgroundResource", c.theme.pastilleRes)
                    vues.setTextColor(R.id.widget_pastille_secondaire, ContextCompat.getColor(context, c.theme.couleurTexteRes))

                    vues.setTextViewText(R.id.widget_titre, c.texteAffiche())
                    vues.setViewVisibility(R.id.widget_auteur, View.VISIBLE)
                    vues.setTextViewText(R.id.widget_auteur, c.signatureAuteur())
                    vues.setTextViewText(R.id.widget_resume, c.astuce)
                    vues.setViewVisibility(R.id.widget_resume, if (c.conseil) View.GONE else View.VISIBLE)
                }
            }

            // Adapte la taille du texte à la hauteur du widget (redimensionnable).
            val options = mgr.getAppWidgetOptions(id)
            val hauteur = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
            val largeur = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
            val titreSp: Float
            val resumeSp: Float
            val lignesTitre: Int
            val lignesResume: Int
            when {
                hauteur in 1..129 -> { titreSp = 13.5f; resumeSp = 11f; lignesTitre = 2; lignesResume = 2 }
                hauteur >= 230 -> { titreSp = 18.5f; resumeSp = 14f; lignesTitre = 5; lignesResume = 6 }
                else -> { titreSp = 15.5f; resumeSp = 12.5f; lignesTitre = 3; lignesResume = 3 }
            }
            val facteur = if (largeur in 1..199) 0.9f else 1f
            vues.setTextViewTextSize(R.id.widget_titre, TypedValue.COMPLEX_UNIT_SP, titreSp * facteur)
            vues.setTextViewTextSize(R.id.widget_resume, TypedValue.COMPLEX_UNIT_SP, resumeSp * facteur)
            vues.setInt(R.id.widget_titre, "setMaxLines", lignesTitre)
            vues.setInt(R.id.widget_resume, "setMaxLines", lignesResume)

            // Un appui ouvre l'application.
            val ouvrir = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pi = PendingIntent.getActivity(
                context, 0, ouvrir,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            vues.setOnClickPendingIntent(R.id.widget_racine, pi)

            // v1.5 : marqueur qui change à chaque rafraîchissement, pour que le lanceur réapplique la vue.
            vues.setContentDescription(
                R.id.widget_racine,
                (Cycle.cleDuJour(context)) + " · " + LoiDuJour.jourLocal() + " · " + System.currentTimeMillis()
            )
            mgr.updateAppWidget(id, vues)
        }
    }
}
