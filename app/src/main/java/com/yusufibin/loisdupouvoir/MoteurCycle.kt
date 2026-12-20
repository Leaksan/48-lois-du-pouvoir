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
        /**
         * v1.4 : séquence de lois en cours. null = comportement v1.3 (une loi est « vue » si elle est dans [vus]).
         * Sinon, ensemble des lois montrées depuis le début de la séquence (choisir une loi de départ
         * remet cet ensemble à zéro, sans toucher aux citations).
         */
        var loisSeq: MutableSet<String>? = null,
        /** Loi de départ de la séquence en cours (1 = ordre normal). */
        var departLoi: Int = 1,
        /** Lois montrées aujourd'hui pendant la séquence en cours (candidates à nouveau le même jour). */
        val loisSeqAujourdhui: MutableSet<String> = linkedSetOf(),
        /**
         * v1.4 : emplacements de lois déjà consommés dans l'ordre de base (mode Mélangé), pour garder
         * « 1 loi tous les 8 jours » même quand la loi affichée n'est pas celle de l'emplacement.
         */
        var slotsLois: MutableSet<String>? = null,
        /** Emplacements de lois consommés aujourd'hui. */
        val slotsAujourdhui: MutableSet<String> = linkedSetOf(),
        /** Emplacement consommé par l'entrée du jour si c'est une loi (pour le remplacer). */
        var slotJour: String? = null,
    ) {
        fun copie() = Etat(cycle, vus.toMutableSet(), jour, cleJour, montresAujourdhui.toMutableSet(), pauses.toMutableMap()).also {
            it.loisSeq = loisSeq?.toMutableSet()
            it.departLoi = departLoi
            it.loisSeqAujourdhui.addAll(loisSeqAujourdhui)
            it.slotsLois = slotsLois?.toMutableSet()
            it.slotsAujourdhui.addAll(slotsAujourdhui)
            it.slotJour = slotJour
        }
    }

    fun numeroLoi(cle: String): Int = cle.substring(1).toIntOrNull() ?: 0

    /** Ordre des lois à partir de [depart] : N, N+1 … 48, 1 … N-1. */
    fun loisDepuis(depart: Int): List<String> {
        val n = loisEnOrdre.size
        if (n == 0) return loisEnOrdre
        val d = Math.floorMod(depart - 1, n)
        return (0 until n).map { loisEnOrdre[(d + it) % n] }
    }

    private fun seqActive(etat: Etat) = etat.loisSeq != null

    /** Une loi a-t-elle déjà été montrée dans la séquence de lois en cours ? */
    private fun loiVue(etat: Etat, cle: String): Boolean {
        val seq = etat.loisSeq
        return if (seq != null) cle in seq && cle !in etat.loisSeqAujourdhui
        else cle in etat.vus && cle !in etat.montresAujourdhui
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
        if (categorieDe[cle] == CAT_LOIS) {
            if (loiVue(etat, cle)) return false
        } else if (cle in etat.vus && cle !in etat.montresAujourdhui) return false
        if (!ignorerPauses && enPause(etat, categorieDe.getValue(cle), maintenant)) return false
        return true
    }

    private fun premier(etat: Etat, liste: List<String>, ignorerPauses: Boolean, maintenant: Long): String? =
        liste.firstOrNull { admissible(etat, it, ignorerPauses, maintenant) }

    /** Emplacement de l'ordre de base encore disponible (les emplacements de lois suivent [Etat.slotsLois] si actif). */
    private fun slotDisponible(etat: Etat, cle: String, ignorerPauses: Boolean, maintenant: Long): Boolean {
        val slots = etat.slotsLois
        if (slots != null && categorieDe[cle] == CAT_LOIS) {
            if (cle in slots && cle !in etat.slotsAujourdhui) return false
        } else if (cle in etat.vus && cle !in etat.montresAujourdhui) return false
        if (!ignorerPauses && enPause(etat, categorieDe.getValue(cle), maintenant)) return false
        return true
    }

    private fun choisirDansListes(etat: Etat, mode: String, ignorerPauses: Boolean, maintenant: Long, ordonnees: Boolean): String? {
        val lois = when {
            seqActive(etat) -> loisDepuis(etat.departLoi)
            ordonnees -> loisEnOrdre
            else -> loisAleatoires
        }
        return when (mode) {
            LOIS_DABORD -> premier(etat, lois, ignorerPauses, maintenant)
                ?: premier(etat, citationsEnOrdre, ignorerPauses, maintenant)
            CITATIONS_DABORD -> premier(etat, citationsEnOrdre, ignorerPauses, maintenant)
                ?: premier(etat, lois, ignorerPauses, maintenant)
            else -> {
                // Mélangé : on garde les emplacements (1 loi tous les 8 jours) ; si l'emplacement
                // suivant est une loi, on prend la prochaine loi selon l'option d'ordre.
                val suivant = ordreBase.firstOrNull { slotDisponible(etat, it, ignorerPauses, maintenant) } ?: return null
                if (categorieDe[suivant] == CAT_LOIS) {
                    if (etat.slotsLois != null) slotChoisi = suivant
                    premier(etat, lois, ignorerPauses, maintenant) ?: suivant
                } else suivant
            }
        }
    }

    private fun choisir(etat: Etat, mode: String, maintenant: Long, ordonnees: Boolean): String? {
        choisirDansListes(etat, mode, false, maintenant, ordonnees)?.let { return it }
        // Toutes les entrées restantes sont en pause : on ignore les pauses.
        return choisirDansListes(etat, mode, true, maintenant, ordonnees)
    }

    /** Emplacement de loi de l'ordre de base consommé par la dernière sélection (mode Mélangé). */
    private var slotChoisi: String? = null

    private fun enregistrer(etat: Etat, cle: String) {
        etat.cleJour = cle
        etat.montresAujourdhui.add(cle)
        etat.vus.add(cle)
        val slots = etat.slotsLois
        if (slots != null && categorieDe[cle] == CAT_LOIS) {
            val slot = slotChoisi
            if (slot != null) {
                slots.add(slot)
                etat.slotsAujourdhui.add(slot)
                etat.vus.add(slot)
            }
            etat.slotJour = slot
        } else etat.slotJour = null
        slotChoisi = null
        if (categorieDe[cle] == CAT_LOIS) {
            etat.loisSeq?.add(cle)
            if (etat.loisSeq != null) etat.loisSeqAujourdhui.add(cle)
        }
    }

    /** Démarre une nouvelle séquence de lois à partir de la loi 1 (après une séquence complète). */
    private fun nouvelleSequenceLois(etat: Etat) {
        etat.loisSeq = linkedSetOf()
        etat.departLoi = 1
        etat.loisSeqAujourdhui.clear()
    }

    private fun toutesCitationsVues(etat: Etat) = citationsEnOrdre.all { it in etat.vus }

    private fun toutesLoisSequenceVues(etat: Etat): Boolean {
        val seq = etat.loisSeq
        return if (seq != null) loisEnOrdre.all { it in seq } else loisEnOrdre.all { it in etat.vus }
    }

    private fun nouveauJour(etat: Etat, mode: String, jour: Long, maintenant: Long, ordonnees: Boolean) {
        etat.jour = jour
        etat.montresAujourdhui.clear()
        etat.loisSeqAujourdhui.clear()
        etat.slotsAujourdhui.clear()
        etat.cleJour = null
        if (etat.loisSeq == null) {
            var choix = choisir(etat, mode, maintenant, ordonnees)
            if (choix == null) {
                // Cycle terminé : toutes les entrées ont été montrées.
                etat.cycle += 1
                etat.vus.clear()
                etat.slotsLois?.clear()
                choix = choisir(etat, mode, maintenant, ordonnees) ?: ordreBase.first()
            }
            enregistrer(etat, choix)
            return
        }
        // Séquence de lois séparée (v1.4) : les citations gardent leur propre progression.
        if (toutesCitationsVues(etat) && toutesLoisSequenceVues(etat)) {
            etat.cycle += 1
            etat.vus.clear()
            etat.slotsLois?.clear()
            nouvelleSequenceLois(etat)
        } else if (toutesLoisSequenceVues(etat) &&
            !(mode == LOIS_DABORD && !toutesCitationsVues(etat) && !enPause(etat, CAT_LOIS, maintenant))) {
            // Les 48 lois de la séquence sont passées : nouvelle séquence de lois à partir de la loi 1.
            // En « Lois d'abord », on laisse d'abord passer les citations restantes avant de repartir.
            nouvelleSequenceLois(etat)
            // Les citations déjà toutes vues repartent pour un nouveau tour.
            if (toutesCitationsVues(etat)) etat.vus.removeAll(citationsEnOrdre.toSet())
        }
        // Mélangé : si tous les emplacements de lois du cycle de base sont consommés alors que la
        // séquence de lois n'est pas finie, on rouvre les emplacements (1 loi tous les 8 jours).
        etat.slotsLois?.let { sl ->
            if (mode == MELANGE && loisEnOrdre.all { it in sl } && !toutesLoisSequenceVues(etat) &&
                citationsEnOrdre.all { it in etat.vus && it !in etat.montresAujourdhui }) {
                sl.clear()
                etat.slotsAujourdhui.clear()
            }
        }
        // Citations épuisées alors que la séquence de lois continue : en Mélangé / Lois d'abord, les
        // citations repartent pour un nouveau tour (en Citations d'abord, on passe aux lois restantes).
        if (toutesCitationsVues(etat) && !toutesLoisSequenceVues(etat) && mode != CITATIONS_DABORD) {
            etat.vus.removeAll(citationsEnOrdre.toSet())
        }
        var choix = choisir(etat, mode, maintenant, ordonnees)
        if (choix == null && mode == LOIS_DABORD && toutesCitationsVues(etat)) {
            etat.vus.removeAll(citationsEnOrdre.toSet())
            choix = choisir(etat, mode, maintenant, ordonnees)
        }
        enregistrer(etat, choix ?: ordreBase.first())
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
     * v1.4 : « Commencer à la loi N ». Redémarre la séquence des lois à N (N, N+1 … 48, 1 … N-1),
     * sans toucher à la progression des citations. Si l'entrée du jour est une loi, ou en mode
     * « Lois d'abord », l'entrée du jour devient la loi N (sauf si les lois sont en pause).
     */
    fun commencerALoi(etat: Etat, n: Int, mode: String, jour: Long, maintenant: Long) {
        if (etat.jour != jour || etat.cleJour == null) nouveauJour(etat, mode, jour, maintenant, true)
        nettoyerPauses(etat, maintenant)
        if (etat.loisSeq == null) {
            etat.loisSeq = loisEnOrdre.filter { it in etat.vus }.toMutableSet()
        }
        etat.loisSeq = linkedSetOf()
        if (etat.slotsLois == null) etat.slotsLois = loisEnOrdre.filter { it in etat.vus }.toMutableSet()
        etat.departLoi = n.coerceIn(1, loisEnOrdre.size.coerceAtLeast(1))
        etat.loisSeqAujourdhui.clear()
        val actuelle = etat.cleJour
        val actuelleEstLoi = actuelle != null && categorieDe[actuelle] == CAT_LOIS
        if (actuelleEstLoi || mode == LOIS_DABORD) {
            val loisEnPause = enPause(etat, CAT_LOIS, maintenant)
            if (!loisEnPause) {
                val cible = "L" + etat.departLoi
                if (actuelleEstLoi && etat.slotsLois != null) slotChoisi = etat.slotJour
                if (cible != actuelle) enregistrer(etat, cible) else etat.loisSeqAujourdhui.add(cible).also { etat.loisSeq?.add(cible) }
            }
        }
    }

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
