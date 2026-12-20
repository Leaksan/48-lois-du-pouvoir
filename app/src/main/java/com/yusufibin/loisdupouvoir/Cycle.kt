package com.yusufibin.loisdupouvoir

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Catégories que l'on peut mettre en pause : les 48 lois, puis chaque thème de citations. */
enum class CategoriePause(val cle: String, val labelRes: Int) {
    LOIS("lois", R.string.categorie_lois),
    BUSINESS("business", R.string.theme_business),
    PHILOSOPHIE("philosophie", R.string.theme_philosophie),
    SEDUCTION("seduction", R.string.theme_seduction),
    POUVOIR("pouvoir", R.string.theme_pouvoir),
    DISCIPLINE("discipline", R.string.theme_discipline),
}

/**
 * Accès persistant au cycle quotidien : mode d'ordre, pauses et entrées vues.
 * Utilisé par l'écran Aujourd'hui, le widget et l'alarme de minuit, qui voient donc tous la même entrée.
 */
object Cycle {
    private const val PREFS = "cycle_v12"
    private const val K_ETAT = "etat"
    private const val K_MODE = "mode"
    private val verrou = Any()

    @Volatile
    private var moteurCache: MoteurCycle? = null

    fun moteur(context: Context): MoteurCycle {
        moteurCache?.let { return it }
        synchronized(verrou) {
            moteurCache?.let { return it }
            val lois = Lois.toutes.map { "L" + it.numero }
            val citations = Citations.entrelacees(context)
            val ordre = MoteurCycle.ordreV11(lois, citations.map { "C" + it.id })
            val cats = HashMap<String, String>()
            lois.forEach { cats[it] = MoteurCycle.CAT_LOIS }
            citations.forEach { cats["C" + it.id] = it.theme.cle }
            return MoteurCycle(ordre, cats).also { moteurCache = it }
        }
    }

    private const val K_ORDRE = "lois_ordonnees"

    /** Option « Lois dans l'ordre (1 → 48) », activée par défaut. */
    fun loisOrdonnees(context: Context): Boolean = prefs(context).getBoolean(K_ORDRE, true)

    fun definirLoisOrdonnees(context: Context, valeur: Boolean) {
        synchronized(verrou) { prefs(context).edit().putBoolean(K_ORDRE, valeur).commit() }
        modifier(context) { m, e, mode, now ->
            m.changerMode(e, mode, LoiDuJour.jourLocal(), now, valeur)
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun mode(context: Context): String {
        val m = prefs(context).getString(K_MODE, MoteurCycle.MELANGE) ?: MoteurCycle.MELANGE
        return if (m in MoteurCycle.MODES) m else MoteurCycle.MELANGE
    }

    private fun charger(context: Context, jour: Long): MoteurCycle.Etat {
        val brut = prefs(context).getString(K_ETAT, null)
            ?: return moteur(context).migrerDepuisV11(jour)
        return try {
            val o = JSONObject(brut)
            val e = MoteurCycle.Etat(
                cycle = o.optInt("cycle", 0),
                jour = o.optLong("jour", -1),
                cleJour = if (o.isNull("cleJour")) null else o.optString("cleJour"),
            )
            val vus = o.optJSONArray("vus") ?: JSONArray()
            for (i in 0 until vus.length()) e.vus.add(vus.getString(i))
            val ma = o.optJSONArray("jour_montres") ?: JSONArray()
            for (i in 0 until ma.length()) e.montresAujourdhui.add(ma.getString(i))
            val p = o.optJSONObject("pauses") ?: JSONObject()
            for (k in p.keys()) e.pauses[k] = p.getLong(k)
            if (o.has("lois_seq") && !o.isNull("lois_seq")) {
                val ls = o.getJSONArray("lois_seq")
                val set = linkedSetOf<String>()
                for (i in 0 until ls.length()) set.add(ls.getString(i))
                e.loisSeq = set
                e.departLoi = o.optInt("depart_loi", 1)
                val la = o.optJSONArray("lois_seq_jour") ?: JSONArray()
                for (i in 0 until la.length()) e.loisSeqAujourdhui.add(la.getString(i))
            }
            if (o.has("slots_lois") && !o.isNull("slots_lois")) {
                val sl = o.getJSONArray("slots_lois")
                val set = linkedSetOf<String>()
                for (i in 0 until sl.length()) set.add(sl.getString(i))
                e.slotsLois = set
                val sj = o.optJSONArray("slots_jour") ?: JSONArray()
                for (i in 0 until sj.length()) e.slotsAujourdhui.add(sj.getString(i))
                e.slotJour = if (o.isNull("slot_jour")) null else o.optString("slot_jour", null)
            }
            e
        } catch (ex: Exception) {
            moteur(context).migrerDepuisV11(jour)
        }
    }

    private fun sauver(context: Context, e: MoteurCycle.Etat) {
        val o = JSONObject()
        o.put("cycle", e.cycle)
        o.put("jour", e.jour)
        o.put("cleJour", e.cleJour ?: JSONObject.NULL)
        o.put("vus", JSONArray(e.vus.toList()))
        o.put("jour_montres", JSONArray(e.montresAujourdhui.toList()))
        val p = JSONObject()
        e.pauses.forEach { (k, v) -> p.put(k, v) }
        o.put("pauses", p)
        e.loisSeq?.let { seq ->
            o.put("lois_seq", JSONArray(seq.toList()))
            o.put("depart_loi", e.departLoi)
            o.put("lois_seq_jour", JSONArray(e.loisSeqAujourdhui.toList()))
        }
        e.slotsLois?.let { sl ->
            o.put("slots_lois", JSONArray(sl.toList()))
            o.put("slots_jour", JSONArray(e.slotsAujourdhui.toList()))
            o.put("slot_jour", e.slotJour ?: JSONObject.NULL)
        }
        prefs(context).edit().putString(K_ETAT, o.toString()).commit()
    }

    private fun <T> modifier(context: Context, bloc: (MoteurCycle, MoteurCycle.Etat, String, Long) -> T): T =
        synchronized(verrou) {
            val m = moteur(context)
            val jour = LoiDuJour.jourLocal()
            val e = charger(context, jour)
            val avant = serial(e)
            val mode = mode(context)
            m.loisOrdonnees = loisOrdonnees(context)
            val r = bloc(m, e, mode, System.currentTimeMillis())
            if (serial(e) != avant || prefs(context).getString(K_ETAT, null) == null) sauver(context, e)
            r
        }

    private fun serial(e: MoteurCycle.Etat) =
        listOf(e.cycle, e.jour, e.cleJour, e.vus.sorted(), e.montresAujourdhui.sorted(), e.pauses.toSortedMap(),
            e.loisSeq?.sorted(), e.departLoi, e.loisSeqAujourdhui.sorted()).toString()

    /** Clé de l'entrée du jour (la calcule et la mémorise si besoin). */
    fun cleDuJour(context: Context): String = modifier(context) { m, e, mode, now ->
        m.assurerAujourdhui(e, mode, LoiDuJour.jourLocal(), now, m.loisOrdonnees)
        e.cleJour ?: m.ordreBase.first()
    }

    fun etat(context: Context): MoteurCycle.Etat = modifier(context) { m, e, mode, now ->
        m.assurerAujourdhui(e, mode, LoiDuJour.jourLocal(), now, m.loisOrdonnees)
        e.copie()
    }

    fun definirMode(context: Context, mode: String) {
        if (mode !in MoteurCycle.MODES) return
        synchronized(verrou) {
            prefs(context).edit().putString(K_MODE, mode).commit()
        }
        modifier(context) { m, e, _, now ->
            m.changerMode(e, mode, LoiDuJour.jourLocal(), now, m.loisOrdonnees)
        }
    }

    /** Met une catégorie en pause jusqu'à [fin] (Long.MAX_VALUE = jusqu'à réactivation). */
    fun mettreEnPause(context: Context, categorie: String, fin: Long) = modifier(context) { m, e, mode, now ->
        m.mettreEnPause(e, categorie, fin, mode, LoiDuJour.jourLocal(), now, m.loisOrdonnees)
    }

    fun reactiver(context: Context, categorie: String) = modifier(context) { m, e, _, _ ->
        m.reactiver(e, categorie)
    }

    /**
     * v1.4 : commence la séquence des lois à la loi [n]. Si l'option d'ordre était désactivée, elle est réactivée.
     * Renvoie true si l'option d'ordre a été réactivée.
     */
    fun commencerALoi(context: Context, n: Int): Boolean {
        val etaitAleatoire = !loisOrdonnees(context)
        if (etaitAleatoire) synchronized(verrou) { prefs(context).edit().putBoolean(K_ORDRE, true).commit() }
        modifier(context) { m, e, mode, now ->
            m.commencerALoi(e, n, mode, LoiDuJour.jourLocal(), now)
        }
        return etaitAleatoire
    }

    /** Loi de départ de la séquence en cours (1 si aucune n'a été choisie). */
    fun departLoi(context: Context): Int = etat(context).departLoi

    /** Nombre d'entrées de la catégorie pas encore vues dans le cycle courant. */
    fun restantesParCategorie(context: Context, etat: MoteurCycle.Etat, categorie: String): Int {
        val m = moteur(context)
        return m.ordreBase.count { m.categorieDe[it] == categorie && it !in etat.vus }
    }

    fun totalParCategorie(context: Context, categorie: String): Int {
        val m = moteur(context)
        return m.ordreBase.count { m.categorieDe[it] == categorie }
    }
}
