package com.yusufibin.loisdupouvoir

import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/** Réglages : ordre d'affichage (priorité) et mise en pause des catégories. */
class ReglagesActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private val modes = LinkedHashMap<String, View>()
    private val categories = LinkedHashMap<String, View>()
    private var categorieOuverte: String? = null

    private val tic = object : Runnable {
        override fun run() {
            rafraichirCategories(false)
            handler.postDelayed(this, 30_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_reglages)

        val racine = findViewById<View>(R.id.racine_reglages)
        val entete = findViewById<View>(R.id.entete_reglages)
        val topBase = entete.paddingTop
        val defilement = findViewById<View>(R.id.defilement_reglages)
        val basBase = defilement.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(racine) { _, insets ->
            val barres = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            entete.setPadding(entete.paddingLeft, topBase + barres.top, entete.paddingRight, entete.paddingBottom)
            defilement.setPadding(defilement.paddingLeft, defilement.paddingTop, defilement.paddingRight, basBase + barres.bottom)
            insets
        }

        val retour = findViewById<View>(R.id.bouton_retour)
        retour.setOnClickListener { finish() }
        Animations.retourAppui(retour)

        construireModes()
        construireOptionOrdreLois()
        val depart = findViewById<View>(R.id.option_depart_loi)
        depart.setOnClickListener {
            DepartLoi.choisirDansListe(this) {
                rafraichirDepartLoi()
                rafraichirOptionOrdreLois(true)
                rafraichirCycle()
            }
        }
        Animations.retourAppui(depart, 0.975f)
        rafraichirDepartLoi()
        construireCategories()
        rafraichirModes(false)
        rafraichirCategories(false)
        rafraichirCycle()

        // Entrée en cascade des blocs
        val contenu = findViewById<ViewGroup>(R.id.contenu_reglages)
        if (Animations.actives(this)) {
            for (i in 0 until contenu.childCount) {
                val v = contenu.getChildAt(i)
                v.alpha = 0f
                v.translationY = 28f * resources.displayMetrics.density
                v.animate().alpha(1f).translationY(0f).setDuration(480).setStartDelay(80L + i * 90L)
                    .setInterpolator(Animations.doux).start()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        handler.postDelayed(tic, 30_000L)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tic)
        MiseAJourQuotidienne.rafraichirWidgets(this)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        super.onBackPressed()
    }

    override fun finish() {
        super.finish()
        if (Animations.actives(this)) {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.fondu_entree, R.anim.glisse_sortie_droite)
        }
    }

    // ---------- Modes ----------

    private fun construireModes() {
        val liste = findViewById<LinearLayout>(R.id.liste_modes)
        val defs = listOf(
            Triple(MoteurCycle.MELANGE, R.string.mode_melange, R.string.mode_melange_desc),
            Triple(MoteurCycle.LOIS_DABORD, R.string.mode_lois_dabord, R.string.mode_lois_dabord_desc),
            Triple(MoteurCycle.CITATIONS_DABORD, R.string.mode_citations_dabord, R.string.mode_citations_dabord_desc),
        )
        for ((cle, titre, desc) in defs) {
            val v = LayoutInflater.from(this).inflate(R.layout.item_mode, liste, false)
            v.findViewById<TextView>(R.id.mode_titre).text = getString(titre)
            v.findViewById<TextView>(R.id.mode_desc).text = getString(desc)
            v.setOnClickListener {
                if (Cycle.mode(this) != cle) {
                    Cycle.definirMode(this, cle)
                    MiseAJourQuotidienne.rafraichirWidgets(this)
                }
                rafraichirModes(true)
                rafraichirCategories(false)
                rafraichirCycle()
            }
            Animations.retourAppui(v, 0.975f)
            liste.addView(v)
            modes[cle] = v
        }
    }

    private fun rafraichirModes(animer: Boolean) {
        val actuel = Cycle.mode(this)
        for ((cle, v) in modes) {
            val choisi = cle == actuel
            v.findViewById<InterrupteurAnime>(R.id.mode_interrupteur).definir(choisi, animer)
            v.setBackgroundResource(if (choisi) R.drawable.fond_verre_carte_active else R.drawable.fond_verre_carte)
            v.findViewById<TextView>(R.id.mode_titre).setTextColor(
                ContextCompat.getColor(this, if (choisi) R.color.or_doux else R.color.texte_principal)
            )
            if (animer && choisi && Animations.actives(this)) {
                v.animate().scaleX(1.015f).scaleY(1.015f).setDuration(140).withEndAction {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(220).start()
                }.start()
            }
        }
    }

    private fun construireOptionOrdreLois() {
        val ligne = findViewById<View>(R.id.option_ordre_lois)
        val basculer = View.OnClickListener {
            Cycle.definirLoisOrdonnees(this, !Cycle.loisOrdonnees(this))
            MiseAJourQuotidienne.rafraichirWidgets(this)
            rafraichirOptionOrdreLois(true)
            rafraichirCycle()
        }
        ligne.setOnClickListener(basculer)
        Animations.retourAppui(ligne, 0.975f)
        rafraichirOptionOrdreLois(false)
    }

    private fun rafraichirDepartLoi() {
        findViewById<TextView>(R.id.option_depart_loi_desc).text =
            getString(R.string.depart_loi_desc, Cycle.departLoi(this))
    }

    private fun rafraichirOptionOrdreLois(animer: Boolean) {
        val actif = Cycle.loisOrdonnees(this)
        findViewById<InterrupteurAnime>(R.id.option_ordre_lois_interrupteur).definir(actif, animer)
        findViewById<TextView>(R.id.option_ordre_lois_desc).text =
            getString(if (actif) R.string.option_ordre_lois_desc_on else R.string.option_ordre_lois_desc_off)
    }

    // ---------- Catégories ----------

    private fun construireCategories() {
        val liste = findViewById<LinearLayout>(R.id.liste_categories)
        for (cat in CategoriePause.entries) {
            val v = LayoutInflater.from(this).inflate(R.layout.item_categorie_pause, liste, false)
            val pastille = v.findViewById<TextView>(R.id.cat_pastille)
            if (cat == CategoriePause.LOIS) {
                pastille.text = getString(R.string.pastille_lois)
                pastille.setBackgroundResource(R.drawable.pastille_lois)
                pastille.setTextColor(ContextCompat.getColor(this, R.color.or_doux))
            } else {
                val theme = ThemeCitation.depuisCle(cat.cle)
                pastille.text = getString(theme.labelRes)
                pastille.setBackgroundResource(theme.pastilleRes)
                pastille.setTextColor(ContextCompat.getColor(this, theme.couleurTexteRes))
            }
            construireDurees(v, cat)
            val interrupteur = v.findViewById<InterrupteurAnime>(R.id.cat_interrupteur)
            val basculer = View.OnClickListener {
                val etat = Cycle.etat(this)
                val enPause = (etat.pauses[cat.cle] ?: 0L) > System.currentTimeMillis()
                if (enPause) {
                    Cycle.reactiver(this, cat.cle)
                    if (categorieOuverte == cat.cle) fermerDurees()
                    MiseAJourQuotidienne.rafraichirWidgets(this)
                    rafraichirCategories(true)
                    rafraichirCycle()
                } else {
                    if (categorieOuverte == cat.cle) fermerDurees() else ouvrirDurees(cat.cle)
                }
            }
            v.findViewById<View>(R.id.cat_racine).setOnClickListener(basculer)
            interrupteur.setOnClickListener(basculer)
            interrupteur.isClickable = true
            Animations.retourAppui(v, 0.98f)
            liste.addView(v)
            categories[cat.cle] = v
        }
    }

    private fun construireDurees(v: View, cat: CategoriePause) {
        v.findViewById<TextView>(R.id.cat_durees_titre).text = getString(R.string.duree_titre, getString(cat.labelRes))
        val ligne = v.findViewById<LinearLayout>(R.id.cat_durees_ligne1)
        ligne.orientation = LinearLayout.VERTICAL
        val densite = resources.displayMetrics.density
        val jour = 86_400_000L
        val options = listOf(
            getString(R.string.duree_1j) to jour,
            getString(R.string.duree_1s) to 7 * jour,
            getString(R.string.duree_1m) to 30 * jour,
            getString(R.string.duree_indefinie) to null,
        )
        var rangee: LinearLayout? = null
        options.forEachIndexed { i, (label, duree) ->
            if (i % 2 == 0) {
                rangee = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    ).also { it.topMargin = (6 * densite).toInt() }
                }
                ligne.addView(rangee)
            }
            val tv = TextView(this).apply {
                text = label
                textSize = 12.5f
                gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
                setBackgroundResource(if (duree == null) R.drawable.pastille_lois else R.drawable.fond_bouton_glass)
                setTextColor(ContextCompat.getColor(this@ReglagesActivity, if (duree == null) R.color.or_doux else R.color.texte_principal))
                setPadding(0, (9 * densite).toInt(), 0, (9 * densite).toInt())
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).also {
                    if (i % 2 == 0) it.marginEnd = (6 * densite).toInt()
                }
                isClickable = true
                setOnClickListener {
                    val fin = if (duree == null) Long.MAX_VALUE else System.currentTimeMillis() + duree
                    Cycle.mettreEnPause(this@ReglagesActivity, cat.cle, fin)
                    MiseAJourQuotidienne.rafraichirWidgets(this@ReglagesActivity)
                    fermerDurees()
                    rafraichirCategories(true)
                    rafraichirCycle()
                }
            }
            Animations.retourAppui(tv, 0.94f)
            rangee!!.addView(tv)
        }
    }

    private fun ouvrirDurees(cle: String) {
        categorieOuverte?.let { ancienne ->
            categories[ancienne]?.findViewById<View>(R.id.cat_durees)?.let { Animations.deplier(it, false) }
        }
        categorieOuverte = cle
        categories[cle]?.findViewById<View>(R.id.cat_durees)?.let { Animations.deplier(it, true) }
    }

    private fun fermerDurees() {
        categorieOuverte?.let { c -> categories[c]?.findViewById<View>(R.id.cat_durees)?.let { Animations.deplier(it, false) } }
        categorieOuverte = null
    }

    private fun rafraichirCategories(animer: Boolean) {
        val etat = Cycle.etat(this)
        val maintenant = System.currentTimeMillis()
        for (cat in CategoriePause.entries) {
            val v = categories[cat.cle] ?: continue
            val fin = etat.pauses[cat.cle]
            val enPause = fin != null && fin > maintenant
            val statut = v.findViewById<TextView>(R.id.cat_statut)
            val nouveau = when {
                !enPause -> getString(R.string.statut_active)
                fin == Long.MAX_VALUE -> getString(R.string.statut_pause_jusqua)
                else -> getString(R.string.statut_pause_restant, formaterRestant(fin!! - maintenant))
            }
            if (statut.text.toString() != nouveau) {
                if (animer && Animations.actives(this) && statut.text.isNotEmpty()) {
                    statut.animate().alpha(0f).setDuration(120).withEndAction {
                        statut.text = nouveau
                        statut.animate().alpha(1f).setDuration(220).start()
                    }.start()
                } else statut.text = nouveau
            }
            statut.setTextColor(ContextCompat.getColor(this, if (enPause) R.color.or_doux else R.color.theme_business_texte))
            v.findViewById<TextView>(R.id.cat_restantes).text = getString(
                R.string.restantes_categorie,
                Cycle.restantesParCategorie(this, etat, cat.cle),
                Cycle.totalParCategorie(this, cat.cle)
            )
            // Interrupteur « actif » = catégorie affichée ; désactivé = en pause.
            v.findViewById<InterrupteurAnime>(R.id.cat_interrupteur).definir(!enPause, animer)
            v.setBackgroundResource(if (enPause) R.drawable.fond_verre_carte_active else R.drawable.fond_verre_carte)
        }
    }

    private fun formaterRestant(ms: Long): String {
        val minutes = ((ms + 59_999L) / 60_000L).coerceAtLeast(1)
        val jours = minutes / (24 * 60)
        val heures = (minutes % (24 * 60)) / 60
        val mins = minutes % 60
        return when {
            jours > 0 -> getString(R.string.restant_jours, jours.toInt(), heures.toInt())
            heures > 0 -> getString(R.string.restant_heures, heures.toInt(), mins.toInt())
            else -> getString(R.string.restant_minutes, mins.toInt())
        }
    }

    private fun rafraichirCycle() {
        val etat = Cycle.etat(this)
        val total = LoiDuJour.totalEntrees(this)
        findViewById<TextView>(R.id.cycle_progression).text =
            getString(R.string.cycle_progression, etat.vus.size, total, etat.cycle + 1)
        val barre = findViewById<ProgressBar>(R.id.cycle_barre)
        barre.max = total
        if (Animations.actives(this)) {
            android.animation.ObjectAnimator.ofInt(barre, "progress", barre.progress, etat.vus.size)
                .setDuration(600).start()
        } else barre.progress = etat.vus.size
    }
}
