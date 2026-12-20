package com.yusufibin.loisdupouvoir

/**
 * Moteur de rotation quotidienne (logique pure, sans dépendance Android, testable en JVM).
 *
 * Garantie anti-répétition : l'état mémorise l'ensemble des entrées VUES pendant le cycle courant.
 * Une entrée n'est candidate que si elle n'a pas encore été vue (ou si elle a été montrée
 * aujourd'hui même). L'ensemble des vues ne fait que grandir pendant un cycle et n'est vidé
 * que lorsque toutes les entrées ont été montrées : aucune entrée ne peut donc réapparaître
 * avant la fin du cycle, quel que soit le mode ou les pauses.
 *
 * Ordres de parcours :
 * - Mélangé : l'ordre de base, identique à la v1.1 (1 loi tous les 8 jours).
 * - Lois d'abord : toutes les lois (dans l'ordre), puis les citations.
 * - Citations d'abord : toutes les citations, puis les lois.
 * On affiche la première entrée candidate et non en pause dans l'ordre du mode.
 * - Pause : les entrées en pause sont sautées sans être marquées vues, donc elles reviennent
 *   ensuite. Si plus aucune entrée non vue n'est disponible hors pause (tout le reste est en
 *   pause), on ignore les pauses pour ne jamais laisser de jour vide.
 */
class MoteurCycle(
    /** Clés des entrées dans l'ordre de base (Mélangé). */
    val ordreBase: List<String>,
    /** Catégorie de chaque clé : "lois" ou la clé du thème. */
    val categorieDe: Map<String, String>,
) {
    companion object {
        const val MELANGE = "melange"
        const val LOIS_DABORD = "lois_dabord"
        const val CITATIONS_DABORD = "citations_dabord"
        const val CAT_LOIS = "lois"
        val MODES = listOf(MELANGE, LOIS_DABORD, CITATIONS_DABORD)

        /** Reproduit exactement l'ordre de la v1.1 (1 loi tous les 8 jours). */
        fun ordreV11(lois: List<String>, citations: List<String>): List<String> {
            if (citations.isEmpty()) return lois
            val total = lois.size + citations.size
            val intervalle = (total / lois.size).coerceAtLeast(1)
            val res = ArrayList<String>(total)
            for (pos in 0 until total) {
                if (pos % intervalle == 0 && (pos / intervalle) < lois.size) {
                    res.add(lois[pos / intervalle])
                } else {
                    val loisAvant = minOf((pos / intervalle) + 1, lois.size)
                    res.add(citations[(pos - loisAvant).coerceIn(0, citations.lastIndex)])
                }
            }
            return res
        }
    }

    /** Lois triées par numéro (1 → 48). */
    val loisEnOrdre: List<String> = ordreBase.filter { categorieDe[it] == CAT_LOIS }
        .sortedBy { it.substring(1).toIntOrNull() ?: 0 }

    /**
     * « Ordre aléatoire » (option désactivée) : les lois sont réparties dans un ordre fixe
     * pseudo-aléatoire (même ordre pour tout le monde, stable d'un cycle à l'autre).
     */
    val loisAleatoires: List<String> = loisEnOrdre.shuffled(kotlin.random.Random(4802))

    /** Option « Lois dans l'ordre (1 → 48) ». */
    var loisOrdonnees: Boolean = true

    private val citationsEnOrdre: List<String> = ordreBase.filter { categorieDe[it] != CAT_LOIS }

    data class Etat(
        var cycle: Int = 0,
        /** Entrées déjà montrées dans le cycle courant. */
        val vus: MutableSet<String> = linkedSetOf(),
        /** Jour local pour lequel « aujourd'hui » a été choisi (-1 = jamais). */
        var jour: Long = -1,
        /** Clé affichée pour [jour]. */
        var cleJour: String? = null,
        /** Clés montrées pendant le jour [jour]. */
        val montresAujourdhui: MutableSet<String> = linkedSetOf(),
        /** Pauses : catégorie -> fin en millisecondes (Long.MAX_VALUE = jusqu'à réactivation). */
        val pauses: MutableMap<String, Long> = linkedMapOf(),
    ) {
        fun copie() = Etat(cycle, vus.toMutableSet(), jour, cleJour, montresAujourdhui.toMutableSet(), pauses.toMutableMap())
    }

    val total: Int get() = ordreBase.size

    fun enPause(etat: Etat, categorie: String, maintenant: Long): Boolean {
        val fin = etat.pauses[categorie] ?: return false
        return fin > maintenant
    }

    /** Retire les pauses expirées. */
    fun nettoyerPauses(etat: Etat, maintenant: Long) {
        etat.pauses.entries.removeAll { it.value <= maintenant }
    }

    private fun admissible(etat: Etat, cle: String, ignorerPauses: Boolean, maintenant: Long): Boolean {
        if (cle in etat.vus && cle !in etat.montresAujourdhui) return false
        if (!ignorerPauses && enPause(etat, categorieDe.getValue(cle), maintenant)) return false
        return true
    }

    private fun premier(etat: Etat, liste: List<String>, ignorerPauses: Boolean, maintenant: Long): String? =
        liste.firstOrNull { admissible(etat, it, ignorerPauses, maintenant) }

    private fun choisirDansListes(etat: Etat, mode: String, ignorerPauses: Boolean, maintenant: Long, ordonnees: Boolean): String? {
        val lois = if (ordonnees) loisEnOrdre else loisAleatoires
        return when (mode) {
            LOIS_DABORD -> premier(etat, lois, ignorerPauses, maintenant)
                ?: premier(etat, citationsEnOrdre, ignorerPauses, maintenant)
            CITATIONS_DABORD -> premier(etat, citationsEnOrdre, ignorerPauses, maintenant)
                ?: premier(etat, lois, ignorerPauses, maintenant)
            else -> {
                // Mélangé : on garde les emplacements (1 loi tous les 8 jours) ; si l'emplacement
                // suivant est une loi, on prend la prochaine loi selon l'option d'ordre.
                val suivant = premier(etat, ordreBase, ignorerPauses, maintenant) ?: return null
                if (categorieDe[suivant] == CAT_LOIS) premier(etat, lois, ignorerPauses, maintenant) ?: suivant
                else suivant
            }
        }
    }

    private fun choisir(etat: Etat, mode: String, maintenant: Long, ordonnees: Boolean): String? {
        choisirDansListes(etat, mode, false, maintenant, ordonnees)?.let { return it }
        // Toutes les entrées restantes sont en pause : on ignore les pauses.
        return choisirDansListes(etat, mode, true, maintenant, ordonnees)
    }

    private fun enregistrer(etat: Etat, cle: String) {
        etat.cleJour = cle
        etat.montresAujourdhui.add(cle)
        etat.vus.add(cle)
    }

    private fun nouveauJour(etat: Etat, mode: String, jour: Long, maintenant: Long, ordonnees: Boolean) {
        etat.jour = jour
        etat.montresAujourdhui.clear()
        etat.cleJour = null
        var choix = choisir(etat, mode, maintenant, ordonnees)
        if (choix == null) {
            // Cycle terminé : toutes les entrées ont été montrées.
            etat.cycle += 1
            etat.vus.clear()
            choix = choisir(etat, mode, maintenant, ordonnees) ?: ordreBase.first()
        }
        enregistrer(etat, choix)
    }

    /** Recalcule l'entrée du jour si nécessaire (nouveau jour, pause de l'entrée affichée…). */
    fun assurerAujourdhui(etat: Etat, mode: String, jour: Long, maintenant: Long, ordonnees: Boolean = true) {
        nettoyerPauses(etat, maintenant)
        val actuelle = etat.cleJour
        if (etat.jour != jour || actuelle == null || actuelle !in categorieDe) {
            nouveauJour(etat, mode, jour, maintenant, ordonnees)
            return
        }
        // L'entrée du jour vient d'être mise en pause : on la remplace si une autre est disponible.
        if (enPause(etat, categorieDe.getValue(actuelle), maintenant)) {
            val autre = choisirDansListes(etat, mode, false, maintenant, ordonnees)
            if (autre != null && autre != actuelle) enregistrer(etat, autre)
        }
    }

    /** Changement de mode : l'entrée du jour est rechoisie selon le nouveau mode. */
    fun changerMode(etat: Etat, nouveauMode: String, jour: Long, maintenant: Long, ordonnees: Boolean = true) {
        if (etat.jour != jour || etat.cleJour == null) {
            nouveauJour(etat, nouveauMode, jour, maintenant, ordonnees)
            return
        }
        nettoyerPauses(etat, maintenant)
        val choix = choisir(etat, nouveauMode, maintenant, ordonnees)
        if (choix != null) enregistrer(etat, choix)
    }

    fun mettreEnPause(etat: Etat, categorie: String, fin: Long, mode: String, jour: Long, maintenant: Long, ordonnees: Boolean = true) {
        etat.pauses[categorie] = fin
        assurerAujourdhui(etat, mode, jour, maintenant, ordonnees)
        // Si l'entrée du jour est dans la catégorie mise en pause, la remplacer si possible.
        val actuelle = etat.cleJour
        if (actuelle != null && categorieDe[actuelle] == categorie) {
            val autre = choisirDansListes(etat, mode, false, maintenant, ordonnees)
            if (autre != null && autre != actuelle) enregistrer(etat, autre)
        }
    }

    fun reactiver(etat: Etat, categorie: String) {
        etat.pauses.remove(categorie)
    }

    /** Entrées déjà montrées dans le cycle courant. */
    fun vues(etat: Etat): Set<String> = etat.vus.toSet()

    /** Entrées restantes dans le cycle courant. */
    fun restantes(etat: Etat): Int = total - vues(etat).size

    /**
     * Migration depuis la v1.1 : l'ordre Mélangé est l'ordre v1.1, indexé par (jour mod total).
     * On reprend donc l'état implicite de la v1.1 : tout ce qui précède la position du jour est vu,
     * et l'entrée du jour reste celle de la v1.1.
     */
    fun migrerDepuisV11(jourLocal: Long): Etat {
        val pos = Math.floorMod(jourLocal, total.toLong()).toInt()
        val e = Etat(cycle = Math.floorDiv(jourLocal, total.toLong()).toInt(), jour = jourLocal)
        for (i in 0..pos) e.vus.add(ordreBase[i])
        e.cleJour = ordreBase[pos]
        e.montresAujourdhui.add(ordreBase[pos])
        return e
    }
}
