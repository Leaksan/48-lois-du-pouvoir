package com.yusufibin.loisdupouvoir

import java.util.Calendar
import java.util.TimeZone

/**
 * Choix déterministe de la loi du jour : tout le monde voit la même loi à la même date
 * (date locale). Index = (nombre de jours depuis le 1er janvier 1970) modulo 48.
 */
object LoiDuJour {

    /** Numéro du jour local (jours depuis l'époque Unix, dans le fuseau de l'appareil). */
    fun jourLocal(millis: Long = System.currentTimeMillis(), tz: TimeZone = TimeZone.getDefault()): Long {
        val decalage = tz.getOffset(millis).toLong()
        return Math.floorDiv(millis + decalage, 86_400_000L)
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
