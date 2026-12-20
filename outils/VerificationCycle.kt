import com.yusufibin.loisdupouvoir.MoteurCycle
import java.io.File
import kotlin.random.Random

// Vérification JVM de la garantie anti-répétition (voir outils/verifier_cycle.sh).

val JOUR_MS = 86_400_000L

data class Donnees(val moteur: MoteurCycle, val citationsTheme: Map<String, String>)

fun charger(): Donnees {
    val json = File("app/src/main/assets/citations.json").readText()
    // Extraction simple : objets avec "id" et "theme" (même ordre que le fichier).
    val objets = json.split("{").drop(1).map { it.substringBefore("}") }
    val ids = ArrayList<String>(); val themes = ArrayList<String>()
    for (o in objets) {
        val id = o.substringAfter("\"id\":").trim().takeWhile { it.isDigit() }
        val th = o.substringAfter("\"theme\":").substringAfter('"').substringBefore('"')
        ids.add("C" + id); themes.add(th)
    }
    val ordreThemes = listOf("business", "philosophie", "seduction", "pouvoir", "discipline")
    val files = ordreThemes.map { t -> ArrayDeque(ids.indices.filter { themes[it] == t }.map { ids[it] }) }
    val entrelacees = ArrayList<String>()
    while (files.any { it.isNotEmpty() }) for (f in files) if (f.isNotEmpty()) entrelacees.add(f.removeFirst())
    val lois = (1..48).map { "L" + it }
    val ordre = MoteurCycle.ordreV11(lois, entrelacees)
    val cats = HashMap<String, String>()
    lois.forEach { cats[it] = "lois" }
    ids.forEachIndexed { i, c -> cats[c] = themes[i] }
    return Donnees(MoteurCycle(ordre, cats), cats)
}

var erreurs = 0
fun verifier(cond: Boolean, msg: String) { if (!cond) { erreurs++; println("   ÉCHEC : " + msg) } }

var journal: Suivi? = null

class Simulateur(val m: MoteurCycle, depart: Long) {
    var jour = depart
    var etat = m.migrerDepuisV11(depart)
    var mode = MoteurCycle.MELANGE
    val maintenant get() = jour * JOUR_MS + 10 * 3_600_000L
    val aujourdhui get() = etat.cleJour!!
    fun jourSuivant(): String { jour++; m.assurerAujourdhui(etat, mode, jour, maintenant); return aujourdhui }
    fun changerMode(nouveau: String): String { mode = nouveau; m.changerMode(etat, mode, jour, maintenant); journal?.noter(aujourdhui); return aujourdhui }
    fun pause(cat: String, dureeJours: Long?) {
        val avant = aujourdhui
        m.mettreEnPause(etat, cat, if (dureeJours == null) Long.MAX_VALUE else maintenant + dureeJours * JOUR_MS, mode, jour, maintenant)
        if (aujourdhui != avant) journal?.noter(aujourdhui)
    }
    fun reactiver(cat: String) = m.reactiver(etat, cat)
}

/** Suit les jours en vérifiant qu'aucune entrée ne revient avant la fin du cycle. Renvoie la séquence. */
class Suivi(val m: MoteurCycle, val s: Simulateur) {
    var jourNote = s.jour
    val montresJour = LinkedHashSet<String>(s.etat.montresAujourdhui)
    var cycle = s.etat.cycle
    val vusCycle = LinkedHashSet<String>(s.etat.vus)
    var repetitions = 0
    var cyclesTermines = 0
    val sequence = ArrayList<String>()
    fun noter(cle: String) {
        if (s.etat.cycle != cycle) {
            verifier(vusCycle.size == m.total, "nouveau cycle alors que " + vusCycle.size + "/" + m.total + " vues ; manquantes : " + m.ordreBase.filter { it !in vusCycle } + " ; montrées aujourd'hui avant : " + montresJour + " ; jour " + s.jour)
            cycle = s.etat.cycle; vusCycle.clear(); cyclesTermines++
        }
        if (s.jour != jourNote) { jourNote = s.jour; montresJour.clear() }
        if (cle != sequence.lastOrNull()) {
            if (cle in vusCycle && cle !in montresJour) { repetitions++; println("   ÉCHEC répétition de " + cle) }
            vusCycle.add(cle)
        }
        montresJour.add(cle)
        sequence.add(cle)
    }
    fun bilan(nom: String) {
        verifier(repetitions == 0, nom + " : " + repetitions + " répétitions")
        verifier(vusCycle == s.etat.vus || s.etat.cycle != cycle, nom + " : état persisté incohérent")
    }
}

fun main() {
    val d = charger(); val m = d.moteur
    println("Entrées : " + m.total + " (lois " + m.ordreBase.count { it.startsWith("L") } + ", citations " + m.ordreBase.count { it.startsWith("C") } + ")")
    val depart = 20800L // jour local quelconque

    // 0. Migration : la v1.2 en mode Mélangé reproduit exactement la v1.1
    run {
        val s = Simulateur(m, depart)
        var ok = s.aujourdhui == m.ordreBase[Math.floorMod(depart, m.total.toLong()).toInt()]
        for (j in 1..(m.total + 20)) {
            val c = s.jourSuivant()
            if (c != m.ordreBase[Math.floorMod(depart + j, m.total.toLong()).toInt()]) ok = false
        }
        verifier(ok, "Mélangé != v1.1")
        println("[0] Migration v1.1 -> v1.2 : mode Mélangé identique à la v1.1 sur " + (m.total + 21) + " jours : " + if (ok) "OK" else "ÉCHEC")
    }

    // 1-3. Chaque mode seul, sur plus de 2 cycles
    for (mode in MoteurCycle.MODES) {
        val s = Simulateur(m, depart)
        val suivi = Suivi(m, s); journal = suivi
        s.changerMode(mode)
        repeat(2 * m.total + 30) { suivi.noter(s.jourSuivant()) }
        suivi.bilan(mode)
        val seq = suivi.sequence
        val extrait = seq.take(12).joinToString(" ")
        var detail = ""
        if (mode == MoteurCycle.LOIS_DABORD) {
            // Après le passage en mode, les lois restantes du cycle passent avant les citations.
            val loisRestantesAvant = m.ordreBase.count { it.startsWith("L") && it !in Simulateur(m, depart).etat.vus } +
                (if (Simulateur(m, depart).aujourdhui.startsWith("L")) 1 else 0)
            detail = " ; premières entrées après bascule : " + seq.take(6).joinToString(" ")
        }
        println("[" + mode + "] " + suivi.sequence.size + " jours, " + suivi.cyclesTermines + " fin(s) de cycle, répétitions = " + suivi.repetitions + " ; début : " + extrait + detail)
    }

    // 4. Changements de mode fréquents (tous les 1 à 5 jours, parfois plusieurs fois par jour)
    run {
        val rnd = Random(48)
        val s = Simulateur(m, depart)
        val suivi = Suivi(m, s); journal = suivi
        suivi.noter(s.aujourdhui)
        var changements = 0
        repeat(3 * m.total) {
            if (rnd.nextInt(3) == 0) { repeat(rnd.nextInt(1, 4)) { suivi.noter(s.changerMode(MoteurCycle.MODES[rnd.nextInt(3)])); changements++ } }
            suivi.noter(s.jourSuivant())
        }
        suivi.bilan("changements de mode")
        println("[modes changeants] " + changements + " changements de mode, " + suivi.cyclesTermines + " fin(s) de cycle, répétitions = " + suivi.repetitions)
    }

    // 5. Scénario de pauses : thèmes et lois mis en pause pour des durées variées, puis réactivés
    run {
        val s = Simulateur(m, depart)
        val suivi = Suivi(m, s); journal = suivi
        suivi.noter(s.aujourdhui)
        s.changerMode(MoteurCycle.LOIS_DABORD)
        val cats = listOf("lois", "business", "philosophie", "seduction", "pouvoir", "discipline")
        val evenements = ArrayList<String>()
        var montresPendantPause = 0
        val pausesVerifiees = HashMap<String, Long>() // cat -> jour de fin
        for (j in 1..(2 * m.total + 40)) {
            if (j == 3) { s.pause("business", 7); evenements.add("j3 pause Business 1 semaine"); }
            if (j == 12) { s.pause("lois", 30); evenements.add("j12 pause Lois 1 mois") }
            if (j == 50) { s.pause("philosophie", null); evenements.add("j50 pause Philosophie jusqu'à réactivation") }
            if (j == 70) { s.reactiver("philosophie"); evenements.add("j70 réactivation Philosophie") }
            if (j == 90) { s.pause("seduction", 1); s.pause("pouvoir", 7); evenements.add("j90 pause Désir & Séduction 1 jour + Pouvoir 1 semaine") }
            if (j == 140) { s.changerMode(MoteurCycle.CITATIONS_DABORD); evenements.add("j140 mode Citations d'abord") }
            if (j == 200) { s.pause("discipline", 30); evenements.add("j200 pause Discipline 1 mois") }
            if (j == 260) { s.changerMode(MoteurCycle.MELANGE); evenements.add("j260 mode Mélangé") }
            if (j % 97 == 0) { s.pause(cats[j % cats.size], 7) }
            val c = s.jourSuivant()
            suivi.noter(c)
            // Une entrée en pause ne doit être montrée que si toutes les autres restantes sont aussi en pause.
            val cat = m.categorieDe.getValue(c)
            if (m.enPause(s.etat, cat, s.maintenant)) montresPendantPause++
        }
        suivi.bilan("pauses")
        println("[pauses] " + evenements.joinToString(" | "))
        println("[pauses] " + suivi.sequence.size + " jours, " + suivi.cyclesTermines + " fin(s) de cycle, répétitions = " + suivi.repetitions + ", entrées montrées alors que leur catégorie était en pause = " + montresPendantPause)
    }

    // 6. Les entrées sautées pendant une pause reviennent après la pause, et les lois reprennent la priorité
    run {
        val s = Simulateur(m, depart)
        journal = null
        s.changerMode(MoteurCycle.LOIS_DABORD)
        val loisAvant = s.etat.vus.count { it.startsWith("L") }
        s.pause("lois", 7)
        val pendant = ArrayList<String>()
        repeat(6) { pendant.add(s.jourSuivant()) }
        val aucuneLoiPendant = pendant.none { it.startsWith("L") }
        // Fin de la pause (7 jours) : la loi suivante doit revenir
        val apres = ArrayList<String>()
        repeat(3) { apres.add(s.jourSuivant()) }
        val loisReviennent = apres.all { it.startsWith("L") }
        verifier(aucuneLoiPendant, "une loi montrée pendant la pause Lois")
        verifier(loisReviennent, "les lois ne reviennent pas après la pause")
        println("[retour après pause] mode Lois d'abord (" + loisAvant + " lois déjà vues) ; pause Lois 1 semaine -> pendant : " + pendant.joinToString(" ") +
            " ; après : " + apres.joinToString(" ") + " : " + if (aucuneLoiPendant && loisReviennent) "OK" else "ÉCHEC")
        // Finir le cycle : toutes les lois restantes doivent passer avant la première citation
        val suite = ArrayList<String>()
        val cycle = s.etat.cycle
        while (true) { val c = s.jourSuivant(); if (s.etat.cycle != cycle) break; suite.add(c) }
        val premiereCitation = suite.indexOfFirst { it.startsWith("C") }
        val loiApresCitation = premiereCitation >= 0 && suite.drop(premiereCitation).any { it.startsWith("L") }
        val tout = (s.etat.vus).size
        verifier(!loiApresCitation, "loi après citation en mode Lois d'abord")
        println("[lois d'abord] suite du cycle : " + suite.count { it.startsWith("L") } + " lois puis " + suite.count { it.startsWith("C") } +
            " citations ; loi après la première citation : " + (if (loiApresCitation) "oui" else "non") + " ; cycle terminé avec " + tout + " entrées")
    }

    // 7. Tout mettre en pause : l'application continue d'afficher sans répétition
    run {
        val s = Simulateur(m, depart)
        val suivi = Suivi(m, s); journal = suivi; suivi.noter(s.aujourdhui)
        for (c in listOf("lois", "business", "philosophie", "seduction", "pouvoir", "discipline")) s.pause(c, null)
        suivi.noter(s.aujourdhui)
        repeat(m.total + 10) { suivi.noter(s.jourSuivant()) }
        suivi.bilan("tout en pause")
        println("[tout en pause] " + (m.total + 10) + " jours, " + suivi.cyclesTermines + " fin(s) de cycle, répétitions = " + suivi.repetitions)
    }

    // 8. Persistance : sérialisation simulée de l'état (aller-retour) sans changer la suite
    run {
        val s = Simulateur(m, depart)
        journal = null
        s.changerMode(MoteurCycle.LOIS_DABORD)
        s.pause("business", 7)
        repeat(40) { s.jourSuivant() }
        val copie = s.etat.copie()
        val a = ArrayList<String>(); val b = ArrayList<String>()
        val e2 = copie
        repeat(400) { s.jourSuivant(); a.add(s.aujourdhui) }
        val s2jour = s.jour - 400
        var jour = s2jour
        repeat(400) { jour++; m.assurerAujourdhui(e2, MoteurCycle.LOIS_DABORD, jour, jour * JOUR_MS); b.add(e2.cleJour!!) }
        verifier(a == b, "état restauré différent")
        println("[persistance] état copié puis restauré : suite identique sur 400 jours : " + if (a == b) "OK" else "ÉCHEC")
    }

    println(if (erreurs == 0) "RÉSULTAT : TOUT EST OK" else "RÉSULTAT : " + erreurs + " ÉCHEC(S)")
    if (erreurs != 0) kotlin.system.exitProcess(1)
}
