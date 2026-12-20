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


    // ===================== v1.3 =====================
    fun numeroLoi(c: String) = c.substring(1).toInt()

    // 9. Option « Lois dans l'ordre » activée : numéros de lois strictement croissants dans chaque mode
    for (mode in MoteurCycle.MODES) {
        val s = Simulateur(m, depart)
        journal = null
        var ord = true
        s.mode = mode
        m.changerMode(s.etat, mode, s.jour, s.maintenant, true)
        val suivi = Suivi(m, s); journal = suivi
        suivi.noter(s.aujourdhui)
        val loisVues = ArrayList<Int>()
        var cycle = s.etat.cycle
        var ordreOk = true
        var cyclesControles = 0
        repeat(2 * m.total + 30) {
            val c = s.jourSuivant(); suivi.noter(c)
            if (s.etat.cycle != cycle) { cycle = s.etat.cycle; loisVues.clear(); cyclesControles++ ; if (c.startsWith("L")) loisVues.add(numeroLoi(c)); return@repeat }
            if (c.startsWith("L") && c != suivi.sequence.dropLast(1).lastOrNull()) {
                val n = numeroLoi(c)
                if (loisVues.isNotEmpty() && n <= loisVues.last()) ordreOk = false
                if (n !in loisVues) loisVues.add(n)
            }
        }
        suivi.bilan("ordre " + mode)
        verifier(ordreOk, "lois pas en ordre croissant en mode " + mode)
        val loisSeq = suivi.sequence.filter { it.startsWith("L") }.distinct()
        println("[v1.3 ordre ON · " + mode + "] lois dans l'ordre d'apparition : " + loisSeq.take(14).joinToString(" ") +
            " … ; strictement croissant : " + (if (ordreOk) "OK" else "ÉCHEC") + " ; répétitions = " + suivi.repetitions)
        ord = ord
    }

    // 10. Option désactivée : ordre aléatoire des lois (différent de 1 → 48), toujours sans répétition
    for (mode in listOf(MoteurCycle.MELANGE, MoteurCycle.LOIS_DABORD)) {
        val s = Simulateur(m, depart)
        journal = null
        s.mode = mode
        m.changerMode(s.etat, mode, s.jour, s.maintenant, false)
        val suivi = Suivi(m, s); journal = suivi
        suivi.noter(s.aujourdhui)
        var cycle = s.etat.cycle
        val loisCycle = ArrayList<Int>()
        val parCycle = ArrayList<List<Int>>()
        repeat(2 * m.total + 10) {
            s.jour++
            m.assurerAujourdhui(s.etat, s.mode, s.jour, s.maintenant, false)
            val c = s.aujourdhui; suivi.noter(c)
            if (s.etat.cycle != cycle) { cycle = s.etat.cycle; parCycle.add(ArrayList(loisCycle)); loisCycle.clear() }
            if (c.startsWith("L") && numeroLoi(c) !in loisCycle) loisCycle.add(numeroLoi(c))
        }
        suivi.bilan("aléatoire " + mode)
        val complet = parCycle.firstOrNull { it.size >= 40 } ?: emptyList()
        val croissant = complet.zipWithNext().all { it.first < it.second }
        verifier(!croissant && complet.isNotEmpty(), "ordre aléatoire identique à l'ordre croissant en mode " + mode)
        println("[v1.3 ordre OFF · " + mode + "] lois dans l'ordre d'apparition : " + complet.take(16).joinToString(" ") { "L" + it } +
            " … (" + complet.size + " lois) ; ordre aléatoire : " + (if (!croissant) "OK" else "ÉCHEC") + " ; répétitions = " + suivi.repetitions)
    }

    // 11. Basculer l'option en cours de cycle (et changer de mode, et pauses) : jamais de répétition
    run {
        val rnd = Random(1348)
        val s = Simulateur(m, depart)
        journal = null
        var ordonnees = true
        val suivi = Suivi(m, s); journal = suivi
        suivi.noter(s.aujourdhui)
        var bascules = 0
        repeat(3 * m.total) {
            if (rnd.nextInt(4) == 0) {
                ordonnees = !ordonnees; bascules++
                val avant = s.aujourdhui
                m.changerMode(s.etat, s.mode, s.jour, s.maintenant, ordonnees)
                if (s.aujourdhui != avant) suivi.noter(s.aujourdhui)
            }
            if (rnd.nextInt(6) == 0) { s.mode = MoteurCycle.MODES[rnd.nextInt(3)]; m.changerMode(s.etat, s.mode, s.jour, s.maintenant, ordonnees); suivi.noter(s.aujourdhui) }
            if (rnd.nextInt(25) == 0) { s.pause("lois", 5) ; suivi.noter(s.aujourdhui) }
            s.jour++
            m.assurerAujourdhui(s.etat, s.mode, s.jour, s.maintenant, ordonnees)
            suivi.noter(s.aujourdhui)
        }
        suivi.bilan("bascule ordre")
        println("[v1.3 bascule ordre] " + bascules + " bascules de l'option en cours de cycle (+ changements de mode et pauses), " +
            suivi.cyclesTermines + " fin(s) de cycle, répétitions = " + suivi.repetitions)
    }

    // 12. Migration depuis la v1.2 : l'état sauvegardé est conservé, la prochaine loi est la plus petite non vue
    run {
        // Utilisateur v1.2 en mode Mélangé, puis lois mises en pause un moment (certaines lois sautées), etc.
        val s = Simulateur(m, depart)
        journal = null
        s.changerMode(MoteurCycle.LOIS_DABORD)
        repeat(5) { s.jourSuivant() }
        s.pause("lois", 10)
        repeat(10) { s.jourSuivant() }
        s.jourSuivant()
        // État « v1.2 » = copie de l'état persisté ; en v1.3 l'option est activée par défaut.
        val etatV12 = s.etat.copie()
        val loisVues = m.loisEnOrdre.filter { it in etatV12.vus }
        val plusPetiteNonVue = m.loisEnOrdre.first { it !in etatV12.vus }
        val e = etatV12.copie()
        var jour = s.jour
        val suite = ArrayList<String>()
        val loisApres = ArrayList<Int>()
        val cycle = e.cycle
        while (true) {
            jour++
            m.assurerAujourdhui(e, MoteurCycle.LOIS_DABORD, jour, jour * JOUR_MS, true)
            if (e.cycle != cycle) break
            suite.add(e.cleJour!!)
            if (e.cleJour!!.startsWith("L") && numeroLoi(e.cleJour!!) !in loisApres) loisApres.add(numeroLoi(e.cleJour!!))
        }
        val croissant = loisApres.zipWithNext().all { it.first < it.second }
        val commence = loisApres.firstOrNull() == numeroLoi(plusPetiteNonVue)
        val toutesVues = e.let { true } && (suite.toSet() + etatV12.vus).size == m.total
        val pasDeRepet = suite.size == suite.toSet().size && suite.none { it in etatV12.vus }
        verifier(croissant && commence && toutesVues && pasDeRepet, "migration v1.2 -> v1.3")
        println("[v1.3 migration v1.2] état v1.2 : " + etatV12.vus.size + " entrées vues dont " + loisVues.size + " lois (" +
            loisVues.joinToString(" ") + ") ; plus petite loi non vue : " + plusPetiteNonVue +
            " ; lois ensuite : " + loisApres.joinToString(" ") { "L" + it } + " ; commence par la plus petite non vue : " + (if (commence) "OK" else "ÉCHEC") +
            " ; croissant : " + (if (croissant) "OK" else "ÉCHEC") + " ; aucune répétition et cycle complet (" + (suite.toSet() + etatV12.vus).size + "/" + m.total + ") : " + (if (pasDeRepet && toutesVues) "OK" else "ÉCHEC"))
    }

    // 13. Contenu Business : 75 conseils pratiques, ids inchangés
    run {
        val json = File("app/src/main/assets/citations.json").readText()
        val objets = json.split("{").drop(1).map { it.substringBefore("}") }
        val business = objets.filter { it.contains("\"theme\": \"business\"") }
        val conseils = business.count { it.contains("\"conseil\": true") }
        val exemple = business.any { it.contains("Économise toujours 60 % de ce que tu gagnes. Les 40 % restants servent aux besoins du quotidien et aux distractions.") }
        verifier(business.size >= 75 && conseils == business.size && exemple, "contenu Business")
        println("[v1.3 Business] " + business.size + " entrées Business, dont " + conseils + " conseils pratiques ; exemple de l'utilisateur présent mot pour mot : " + (if (exemple) "OK" else "ÉCHEC") + " ; total " + m.total + " entrées")
    }


    // ===================== v1.4 : commencer à la loi N =====================
    for (mode in MoteurCycle.MODES) {
        for (n in listOf(1, 17, 48)) {
            for (departAujourdhuiLoi in listOf(false, true)) {
                val s = Simulateur(m, depart)
                journal = null
                s.mode = mode
                m.changerMode(s.etat, mode, s.jour, s.maintenant, true)
                // Avance jusqu'à un jour où l'entrée est une loi / une citation selon le cas.
                var garde = 0
                while ((s.aujourdhui.startsWith("L") != departAujourdhuiLoi) && garde < 400) { s.jourSuivant(); garde++ }
                if (s.aujourdhui.startsWith("L") != departAujourdhuiLoi) continue
                val ref = s.etat.copie()
                val aujourdHuiEtaitLoi = s.aujourdhui.startsWith("L")
                m.commencerALoi(s.etat, n, mode, s.jour, s.maintenant)
                val attenduImmediat = aujourdHuiEtaitLoi || mode == MoteurCycle.LOIS_DABORD
                val immediatOk = !attenduImmediat || s.aujourdhui == "L" + n
                val aujourdHuiInchange = attenduImmediat || s.aujourdhui == ref.cleJour

                val lois = ArrayList<Int>()
                val citationsSeq = ArrayList<String>()
                if (s.aujourdhui.startsWith("L")) lois.add(numeroLoi(s.aujourdhui)) else citationsSeq.add(s.aujourdhui)
                val citationsRef = ArrayList<String>()
                if (!ref.cleJour!!.startsWith("L")) citationsRef.add(ref.cleJour!!)
                var refJour = s.jour
                val refEtat = ref
                var jours = 0
                while (lois.size < 48 && jours < 6 * m.total) {
                    val c = s.jourSuivant(); jours++
                    if (c.startsWith("L")) lois.add(numeroLoi(c)) else citationsSeq.add(c)
                    refJour++
                    m.assurerAujourdhui(refEtat, mode, refJour, refJour * JOUR_MS, true)
                    if (!refEtat.cleJour!!.startsWith("L")) citationsRef.add(refEtat.cleJour!!)
                }
                val attendu = (0 until 48).map { (n - 1 + it) % 48 + 1 }
                val sequenceOk = lois == attendu
                val sansRepet = lois.size == lois.toSet().size
                // Citations : on prolonge les deux simulations sur un horizon fixe assez long pour
                // contenir des citations dans tous les modes, puis on compare les suites de citations.
                val horizon = 3 * m.total
                while (jours < horizon) {
                    val c = s.jourSuivant(); jours++
                    if (!c.startsWith("L")) citationsSeq.add(c)
                    refJour++
                    m.assurerAujourdhui(refEtat, mode, refJour, refJour * JOUR_MS, true)
                    if (!refEtat.cleJour!!.startsWith("L")) citationsRef.add(refEtat.cleJour!!)
                }
                // Si la citation du jour a été remplacée par la loi N (Lois d'abord), elle a déjà été
                // affichée aujourd'hui : on la retire de la référence.
                val citationRemplacee = attenduImmediat && !aujourdHuiEtaitLoi
                if (citationRemplacee && citationsRef.isNotEmpty() && citationsRef[0] == ref.cleJour) citationsRef.removeAt(0)
                val k = minOf(citationsSeq.size, citationsRef.size)
                // Meme suite de citations ; seule sa position dans le calendrier peut etre decalee
                // (jour du choix devenu loi, ou bloc de lois plus long apres redemarrage de la sequence).
                var citationsOk = k > 0
                for (i in 0 until k) if (citationsSeq[i] != citationsRef[i]) citationsOk = false
                verifier(sequenceOk, "départ " + n + " mode " + mode + " : séquence " + lois.take(8))
                verifier(sansRepet, "départ " + n + " mode " + mode + " : répétition de loi")
                verifier(immediatOk && aujourdHuiInchange, "départ " + n + " mode " + mode + " : entrée du jour")
                verifier(citationsOk, "départ " + n + " mode " + mode + " : citations modifiées")
                println("[v1.4 départ loi " + n + " · " + mode + " · aujourd'hui = " + (if (aujourdHuiEtaitLoi) "loi" else "citation") + "] lois : " +
                    lois.take(5).joinToString(" ") { "L" + it } + " … " + lois.takeLast(3).joinToString(" ") { "L" + it } + " (" + lois.size + ")" +
                    " ; N…48,1…N-1 : " + (if (sequenceOk) "OK" else "ÉCHEC") + " ; sans répétition : " + (if (sansRepet) "OK" else "ÉCHEC") +
                    " ; entrée du jour : " + (if (immediatOk && aujourdHuiInchange) "OK" else "ÉCHEC") +
                    " ; citations identiques à la référence (même suite, éventuellement décalée) sur " + horizon + " jours (" + k + ") : " + (if (citationsOk) "OK" else "ÉCHEC"))
            }
        }
    }

    // Persistance : l'état avec séquence de lois est copié/restauré sans changer la suite
    run {
        val s = Simulateur(m, depart)
        journal = null
        repeat(10) { s.jourSuivant() }
        m.commencerALoi(s.etat, 17, s.mode, s.jour, s.maintenant)
        repeat(25) { s.jourSuivant() }
        val copie = s.etat.copie()
        val a = ArrayList<String>(); val b = ArrayList<String>()
        var jour = s.jour
        repeat(500) { s.jourSuivant(); a.add(s.aujourdhui) }
        repeat(500) { jour++; m.assurerAujourdhui(copie, MoteurCycle.MELANGE, jour, jour * JOUR_MS, true); b.add(copie.cleJour!!) }
        verifier(a == b && s.etat.loisSeq != null, "persistance séquence de lois")
        println("[v1.4 persistance] séquence démarrée à la loi 17, état copié puis restauré : suite identique sur 500 jours : " + (if (a == b) "OK" else "ÉCHEC"))
    }

    // Après la séquence complète démarrée à N, la suivante repart de la loi 1, sans répétition dans chaque séquence
    run {
        val s = Simulateur(m, depart)
        journal = null
        s.mode = MoteurCycle.LOIS_DABORD
        m.changerMode(s.etat, s.mode, s.jour, s.maintenant, true)
        m.commencerALoi(s.etat, 30, s.mode, s.jour, s.maintenant)
        val lois = ArrayList<Int>()
        if (s.aujourdhui.startsWith("L")) lois.add(numeroLoi(s.aujourdhui))
        repeat(3 * m.total) { val c = s.jourSuivant(); if (c.startsWith("L")) lois.add(numeroLoi(c)) }
        var ok = true
        var i = 0
        var nb = 0
        while (i + 48 <= lois.size) {
            val bloc = lois.subList(i, i + 48)
            if (bloc.toSet().size != 48) ok = false
            if (nb == 0 && bloc.first() != 30) ok = false
            if (nb > 0 && bloc.first() != 1) ok = false
            nb++; i += 48
        }
        verifier(ok && nb >= 2, "après séquence démarrée à 30")
        println("[v1.4 suite après séquence] départ 30, mode lois d'abord : " + nb + " séquences complètes de 48 lois, chacune sans répétition, les suivantes repartent de la loi 1 : " + (if (ok) "OK" else "ÉCHEC") +
            " ; début : " + lois.take(4).joinToString(" ") { "L" + it } + " ; passage à la séquence suivante : " + lois.subList(46, 50).joinToString(" ") { "L" + it })
    }

    println(if (erreurs == 0) "RÉSULTAT : TOUT EST OK" else "RÉSULTAT : " + erreurs + " ÉCHEC(S)")
    if (erreurs != 0) kotlin.system.exitProcess(1)
}

