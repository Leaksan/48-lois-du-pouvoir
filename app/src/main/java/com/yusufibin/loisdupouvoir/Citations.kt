package com.yusufibin.loisdupouvoir

import android.content.Context
import org.json.JSONArray

enum class ThemeCitation(
    val cle: String,
    val labelRes: Int,
    val pastilleRes: Int,
    val couleurTexteRes: Int,
) {
    BUSINESS("business", R.string.theme_business, R.drawable.pastille_business, R.color.theme_business_texte),
    PHILOSOPHIE("philosophie", R.string.theme_philosophie, R.drawable.pastille_philosophie, R.color.theme_philosophie_texte),
    SEDUCTION("seduction", R.string.theme_seduction, R.drawable.pastille_seduction, R.color.theme_seduction_texte),
    POUVOIR("pouvoir", R.string.theme_pouvoir, R.drawable.pastille_pouvoir, R.color.theme_pouvoir_texte),
    DISCIPLINE("discipline", R.string.theme_discipline, R.drawable.pastille_discipline, R.color.theme_discipline_texte);

    companion object {
        fun depuisCle(cle: String): ThemeCitation =
            entries.firstOrNull { it.cle.equals(cle, ignoreCase = true) } ?: PHILOSOPHIE
    }
}

data class Citation(
    val id: Int,
    val texte: String,
    val auteur: String,
    val oeuvre: String,
    val theme: ThemeCitation,
    val astuce: String,
    /** v1.3 : conseil pratique (thème Business) au lieu d'une citation. */
    val conseil: Boolean = false,
) {
    fun signatureAuteur(): String = when {
        conseil && auteur.isBlank() -> "Conseil"
        conseil && oeuvre.isNotBlank() -> "Conseil · $auteur, $oeuvre"
        conseil -> "Conseil · $auteur"
        oeuvre.isNotBlank() -> "— $auteur · $oeuvre"
        else -> "— $auteur"
    }

    /** Texte affiché : entre guillemets pour une citation, tel quel pour un conseil. */
    fun texteAffiche(): String = if (conseil) texte else "« $texte »"
}

object Citations {
    @Volatile
    private var cache: List<Citation>? = null

    @Volatile
    private var cacheEntrelacee: List<Citation>? = null

    fun toutes(context: Context): List<Citation> {
        cache?.let { return it }
        synchronized(this) {
            cache?.let { return it }
            val json = context.assets.open("citations.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val arr = JSONArray(json)
            val liste = ArrayList<Citation>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                liste.add(
                    Citation(
                        id = obj.optInt("id", i + 1),
                        texte = obj.getString("texte"),
                        auteur = obj.getString("auteur"),
                        oeuvre = obj.optString("oeuvre", ""),
                        theme = ThemeCitation.depuisCle(obj.optString("theme", "philosophie")),
                        astuce = obj.optString("astuce", ""),
                        conseil = obj.optBoolean("conseil", false),
                    )
                )
            }
            cache = liste
            return liste
        }
    }

    /**
     * Liste déterministe entrelacée par thème pour varier les sujets d'un jour à l'autre
     * tout en parcourant 100 % des citations sans aucune répétition.
     */
    fun entrelacees(context: Context): List<Citation> {
        cacheEntrelacee?.let { return it }
        val brutes = toutes(context)
        val parTheme = ThemeCitation.entries.map { t ->
            ArrayDeque(brutes.filter { it.theme == t })
        }
        val resultat = ArrayList<Citation>(brutes.size)
        var reste = true
        while (reste) {
            reste = false
            for (file in parTheme) {
                if (file.isNotEmpty()) {
                    resultat.add(file.removeFirst())
                    reste = true
                }
            }
        }
        cacheEntrelacee = resultat
        return resultat
    }
}
