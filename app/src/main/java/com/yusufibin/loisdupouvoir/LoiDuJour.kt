package com.yusufibin.loisdupouvoir

import android.content.Context
import java.util.Calendar
import java.util.TimeZone

sealed class EntreeDuJour {
    data class EntreeLoi(val loi: Loi) : EntreeDuJour()
    data class EntreeCitation(val citation: Citation) : EntreeDuJour()
}

/**
 * Rotation quotidienne déterministe sur l'ensemble Lois + Citations :
 * 1 loi tous les 8 jours (environ 1 par semaine), le reste en citations variées par thème,
 * aucune répétition avant d'avoir parcouru les 384 entrées (plus d'un an complet).
 */
object LoiDuJour {

    /** Numéro du jour local (jours depuis l'époque Unix, dans le fuseau de l'appareil). */
    fun jourLocal(millis: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Long {
        val decalage = tz.getOffset(millis).toLong()
        return Math.floorDiv(millis + decalage, 86_400_000L)
    }

    fun totalEntrees(context: Context): Int =
        Lois.toutes.size + Citations.entrelacees(context).size

    fun positionDansCycle(context: Context, millis: Long = System.currentTimeMillis()): Int {
        val total = totalEntrees(context).coerceAtLeast(1)
        return Math.floorMod(jourLocal(millis), total.toLong()).toInt()
    }

    fun entreeDuJour(context: Context, millis: Long = System.currentTimeMillis()): EntreeDuJour {
        val lois = Lois.toutes
        val citations = Citations.entrelacees(context)
        if (citations.isEmpty()) return EntreeDuJour.EntreeLoi(loiDuJour(millis))

        val total = lois.size + citations.size
        val intervalle = (total / lois.size).coerceAtLeast(1) // 384 / 48 = 8
        val pos = Math.floorMod(jourLocal(millis), total.toLong()).toInt()

        return if (pos % intervalle == 0 && (pos / intervalle) < lois.size) {
            EntreeDuJour.EntreeLoi(lois[pos / intervalle])
        } else {
            val loisAvant = minOf((pos / intervalle) + 1, lois.size)
            val idxCitation = (pos - loisAvant).coerceIn(0, citations.lastIndex)
            EntreeDuJour.EntreeCitation(citations[idxCitation])
        }
    }

    fun indexDuJour(millis: Long = System.currentTimeMillis()): Int {
        val j = jourLocal(millis)
        return Math.floorMod(j, Lois.toutes.size.toLong()).toInt()
    }

    fun loiDuJour(millis: Long = System.currentTimeMillis()): Loi = Lois.toutes[indexDuJour(millis)]

    /** Instant (ms) du prochain minuit local + 1 minute. */
    fun prochainMinuitPlusUneMinute(maintenant: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = maintenant
        cal.add(Calendar.DAY_OF_YEAR, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 1)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
