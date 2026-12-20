package com.yusufibin.loisdupouvoir

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private enum class Onglet { AUJOURDHUI, LOIS, CITATIONS }

    private var ongletActuel = Onglet.AUJOURDHUI
    private var filtreTheme: ThemeCitation? = null

    private lateinit var titreEcran: TextView
    private lateinit var sousTitreEcran: TextView
    private lateinit var badgeTotal: TextView

    private lateinit var vueAujourdhui: View
    private lateinit var listeLois: RecyclerView
    private lateinit var vueCitations: View
    private lateinit var listeCitations: RecyclerView
    private lateinit var barreFiltres: LinearLayout

    private lateinit var tabAujourdhui: TextView
    private lateinit var tabLois: TextView
    private lateinit var tabCitations: TextView

    private lateinit var loisAdapter: LoisAdapter
    private lateinit var citationsAdapter: CitationsAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)

        appliquerInsets()

        titreEcran = findViewById(R.id.titre_ecran)
        sousTitreEcran = findViewById(R.id.sous_titre_ecran)
        badgeTotal = findViewById(R.id.badge_total)

        vueAujourdhui = findViewById(R.id.vue_aujourdhui)
        listeLois = findViewById(R.id.liste_lois)
        vueCitations = findViewById(R.id.vue_citations)
        listeCitations = findViewById(R.id.liste_citations)
        barreFiltres = findViewById(R.id.barre_filtres)

        tabAujourdhui = findViewById(R.id.tab_aujourdhui)
        tabLois = findViewById(R.id.tab_lois)
        tabCitations = findViewById(R.id.tab_citations)

        loisAdapter = LoisAdapter()
        listeLois.layoutManager = LinearLayoutManager(this)
        listeLois.adapter = loisAdapter

        citationsAdapter = CitationsAdapter()
        listeCitations.layoutManager = LinearLayoutManager(this)
        listeCitations.adapter = citationsAdapter

        tabAujourdhui.setOnClickListener { selectionnerOnglet(Onglet.AUJOURDHUI) }
        tabLois.setOnClickListener { selectionnerOnglet(Onglet.LOIS) }
        tabCitations.setOnClickListener { selectionnerOnglet(Onglet.CITATIONS) }

        construireFiltres()
        rafraichirDonnees()
        selectionnerOnglet(Onglet.AUJOURDHUI)

        MiseAJourQuotidienne.programmer(this)
    }

    override fun onResume() {
        super.onResume()
        rafraichirDonnees()
        MiseAJourQuotidienne.rafraichirWidgets(this)
    }

    private fun appliquerInsets() {
        val entete = findViewById<View>(R.id.entete_app)
        val navBas = findViewById<View>(R.id.nav_bas)
        val topBase = entete.paddingTop
        val lpNav = navBas.layoutParams as ViewGroup.MarginLayoutParams
        val bottomBase = lpNav.bottomMargin

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.racine_app)) { _, insets ->
            val barres = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            entete.setPadding(
                entete.paddingLeft,
                topBase + barres.top,
                entete.paddingRight,
                entete.paddingBottom
            )
            val lp = navBas.layoutParams as ViewGroup.MarginLayoutParams
            lp.bottomMargin = bottomBase + barres.bottom
            navBas.layoutParams = lp
            insets
        }
    }

    private fun selectionnerOnglet(onglet: Onglet) {
        ongletActuel = onglet
        vueAujourdhui.visibility = if (onglet == Onglet.AUJOURDHUI) View.VISIBLE else View.GONE
        listeLois.visibility = if (onglet == Onglet.LOIS) View.VISIBLE else View.GONE
        vueCitations.visibility = if (onglet == Onglet.CITATIONS) View.VISIBLE else View.GONE

        mettreAJourStyleOnglet(tabAujourdhui, onglet == Onglet.AUJOURDHUI)
        mettreAJourStyleOnglet(tabLois, onglet == Onglet.LOIS)
        mettreAJourStyleOnglet(tabCitations, onglet == Onglet.CITATIONS)

        val dateFormatee = SimpleDateFormat("EEEE d MMMM yyyy", Locale.FRENCH)
            .format(Date())
            .replaceFirstChar { it.titlecase(Locale.FRENCH) }

        when (onglet) {
            Onglet.AUJOURDHUI -> {
                titreEcran.text = getString(R.string.app_name)
                sousTitreEcran.text = dateFormatee
                badgeTotal.text = "${LoiDuJour.totalEntrees(this)} jours"
            }
            Onglet.LOIS -> {
                titreEcran.text = getString(R.string.onglet_lois)
                sousTitreEcran.text = getString(R.string.toutes_les_lois)
                badgeTotal.text = "${Lois.toutes.size} lois"
            }
            Onglet.CITATIONS -> {
                titreEcran.text = getString(R.string.onglet_citations)
                val theme = filtreTheme
                sousTitreEcran.text = if (theme == null) {
                    "Stratégie, business, philosophie & désir"
                } else {
                    "Filtre : ${getString(theme.labelRes)}"
                }
                badgeTotal.text = "${citationsAdapter.itemCount} entrées"
            }
        }
    }

    private fun mettreAJourStyleOnglet(tab: TextView, actif: Boolean) {
        if (actif) {
            tab.setBackgroundResource(R.drawable.fond_verre_nav_actif)
            tab.setTextColor(ContextCompat.getColor(this, R.color.texte_principal))
        } else {
            tab.background = null
            tab.setTextColor(ContextCompat.getColor(this, R.color.texte_secondaire))
        }
    }

    private fun rafraichirDonnees() {
        val entree = LoiDuJour.entreeDuJour(this)
        val total = LoiDuJour.totalEntrees(this)
        val jour = LoiDuJour.positionDansCycle(this) + 1

        remplirHeroEtApercuWidget(entree, jour, total)

        loisAdapter.loiDuJourNumero = (entree as? EntreeDuJour.EntreeLoi)?.loi?.numero
        citationsAdapter.citationDuJourId = (entree as? EntreeDuJour.EntreeCitation)?.citation?.id
        appliquerFiltreCitations()
    }

    private fun remplirHeroEtApercuWidget(entree: EntreeDuJour, jour: Int, total: Int) {
        val heroSource = findViewById<TextView>(R.id.hero_pastille_source)
        val heroSecondaire = findViewById<TextView>(R.id.hero_pastille_secondaire)
        val heroCompteur = findViewById<TextView>(R.id.hero_compteur)
        val heroTitre = findViewById<TextView>(R.id.hero_titre)
        val heroAuteur = findViewById<TextView>(R.id.hero_auteur)
        val heroAstuceLabel = findViewById<TextView>(R.id.hero_astuce_label)
        val heroAstuce = findViewById<TextView>(R.id.hero_astuce)
        val boutonPartager = findViewById<View>(R.id.bouton_partager)

        // Live widget preview views
        val wSource = findViewById<TextView>(R.id.widget_pastille_source)
        val wSecondaire = findViewById<TextView>(R.id.widget_pastille_secondaire)
        val wTitre = findViewById<TextView>(R.id.widget_titre)
        val wAuteur = findViewById<TextView>(R.id.widget_auteur)
        val wResume = findViewById<TextView>(R.id.widget_resume)

        heroCompteur.text = getString(R.string.jour_compteur, jour, total)

        when (entree) {
            is EntreeDuJour.EntreeLoi -> {
                val loi = entree.loi
                heroSource.text = getString(R.string.pastille_lois)
                heroSource.setBackgroundResource(R.drawable.pastille_lois)
                heroSource.setTextColor(ContextCompat.getColor(this, R.color.or_doux))

                heroSecondaire.text = getString(R.string.loi_numero, loi.numero)
                heroSecondaire.setBackgroundResource(R.drawable.pastille_neutre)
                heroSecondaire.setTextColor(ContextCompat.getColor(this, R.color.texte_principal))

                heroTitre.text = loi.titre
                heroAuteur.visibility = View.GONE
                heroAstuceLabel.text = "PRINCIPE & APPLICATION"
                heroAstuce.text = loi.resume
                boutonPartager.setOnClickListener { partagerLoi(loi) }

                wSource.text = getString(R.string.pastille_lois)
                wSource.setBackgroundResource(R.drawable.pastille_lois)
                wSource.setTextColor(ContextCompat.getColor(this, R.color.or_doux))
                wSecondaire.text = getString(R.string.loi_numero, loi.numero)
                wSecondaire.setBackgroundResource(R.drawable.pastille_neutre)
                wSecondaire.setTextColor(ContextCompat.getColor(this, R.color.texte_principal))
                wTitre.text = loi.titre
                wAuteur.visibility = View.GONE
                wResume.text = loi.resume
            }
            is EntreeDuJour.EntreeCitation -> {
                val c = entree.citation
                heroSource.text = getString(R.string.pastille_citation)
                heroSource.setBackgroundResource(R.drawable.pastille_citation)
                heroSource.setTextColor(ContextCompat.getColor(this, R.color.violet_citation))

                heroSecondaire.text = getString(c.theme.labelRes)
                heroSecondaire.setBackgroundResource(c.theme.pastilleRes)
                heroSecondaire.setTextColor(ContextCompat.getColor(this, c.theme.couleurTexteRes))

                heroTitre.text = "«\u00A0${c.texte}\u00A0»"
                heroAuteur.visibility = View.VISIBLE
                heroAuteur.text = c.signatureAuteur()
                heroAstuceLabel.text = getString(R.string.astuce_label)
                heroAstuce.text = c.astuce
                boutonPartager.setOnClickListener { partagerCitation(c) }

                wSource.text = getString(R.string.pastille_citation)
                wSource.setBackgroundResource(R.drawable.pastille_citation)
                wSource.setTextColor(ContextCompat.getColor(this, R.color.violet_citation))
                wSecondaire.text = getString(c.theme.labelRes)
                wSecondaire.setBackgroundResource(c.theme.pastilleRes)
                wSecondaire.setTextColor(ContextCompat.getColor(this, c.theme.couleurTexteRes))
                wTitre.text = "«\u00A0${c.texte}\u00A0»"
                wAuteur.visibility = View.VISIBLE
                wAuteur.text = c.signatureAuteur()
                wResume.text = c.astuce
            }
        }
    }

    private fun construireFiltres() {
        barreFiltres.removeAllViews()
        val toutes = Citations.toutes(this)
        val densite = resources.displayMetrics.density

        fun ajouterPastille(label: String, theme: ThemeCitation?, drawableActif: Int, couleurActive: Int) {
            val tv = TextView(this).apply {
                text = label
                textSize = 12f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                val padH = (13 * densite).toInt()
                val padV = (7 * densite).toInt()
                setPadding(padH, padV, padH, padV)
                val lp = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                lp.marginEnd = (8 * densite).toInt()
                layoutParams = lp
                tag = Triple(theme, drawableActif, couleurActive)
                setOnClickListener {
                    filtreTheme = theme
                    appliquerFiltreCitations()
                    mettreAJourStyleFiltres()
                    if (ongletActuel == Onglet.CITATIONS) selectionnerOnglet(Onglet.CITATIONS)
                }
            }
            barreFiltres.addView(tv)
        }

        ajouterPastille(
            "${getString(R.string.filtre_toutes)} (${toutes.size})",
            null,
            R.drawable.pastille_neutre_active,
            R.color.texte_principal
        )
        for (theme in ThemeCitation.entries) {
            val compte = toutes.count { it.theme == theme }
            ajouterPastille(
                "${getString(theme.labelRes)} ($compte)",
                theme,
                theme.pastilleRes,
                theme.couleurTexteRes
            )
        }
        mettreAJourStyleFiltres()
    }

    @Suppress("UNCHECKED_CAST")
    private fun mettreAJourStyleFiltres() {
        for (i in 0 until barreFiltres.childCount) {
            val tv = barreFiltres.getChildAt(i) as TextView
            val (theme, drawableActif, couleurActive) = tv.tag as Triple<ThemeCitation?, Int, Int>
            val actif = theme == filtreTheme
            if (actif) {
                tv.setBackgroundResource(drawableActif)
                tv.setTextColor(ContextCompat.getColor(this, couleurActive))
            } else {
                tv.setBackgroundResource(R.drawable.pastille_neutre)
                tv.setTextColor(ContextCompat.getColor(this, R.color.texte_secondaire))
            }
        }
    }

    private fun appliquerFiltreCitations() {
        val toutes = Citations.entrelacees(this)
        val filtrees = if (filtreTheme == null) toutes else toutes.filter { it.theme == filtreTheme }
        citationsAdapter.soumettre(filtrees)
    }

    private fun partagerLoi(loi: Loi) {
        val texte = getString(R.string.partage_loi, loi.numero, loi.titre, loi.resume)
        envoyerPartage(texte)
    }

    private fun partagerCitation(c: Citation) {
        val themeLabel = getString(c.theme.labelRes)
        val source = if (c.oeuvre.isNotBlank()) "${c.auteur} (${c.oeuvre})" else c.auteur
        val texte = getString(R.string.partage_citation, themeLabel, c.texte, source, c.astuce)
        envoyerPartage(texte)
    }

    private fun envoyerPartage(texte: String) {
        val envoi = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texte)
        }
        startActivity(Intent.createChooser(envoi, getString(R.string.partager_via)))
    }

    private inner class LoisAdapter : RecyclerView.Adapter<LoiVH>() {
        var loiDuJourNumero: Int? = null
            set(value) {
                field = value
                notifyDataSetChanged()
            }

        override fun getItemCount() = Lois.toutes.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LoiVH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_loi, parent, false)
            return LoiVH(v)
        }

        override fun onBindViewHolder(holder: LoiVH, position: Int) {
            val loi = Lois.toutes[position]
            val estJour = loi.numero == loiDuJourNumero
            holder.numero.text = getString(R.string.loi_numero, loi.numero)
            holder.titre.text = loi.titre
            holder.resume.text = loi.resume
            holder.aujourdhui.visibility = if (estJour) View.VISIBLE else View.GONE
            holder.carte.setBackgroundResource(
                if (estJour) R.drawable.fond_verre_carte_active else R.drawable.fond_verre_carte
            )
            holder.partager.setOnClickListener { partagerLoi(loi) }
        }
    }

    private inner class CitationsAdapter : RecyclerView.Adapter<CitationVH>() {
        private var elements: List<Citation> = emptyList()
        var citationDuJourId: Int? = null
            set(value) {
                field = value
                notifyDataSetChanged()
            }

        fun soumettre(liste: List<Citation>) {
            elements = liste
            notifyDataSetChanged()
        }

        override fun getItemCount() = elements.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CitationVH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_citation, parent, false)
            return CitationVH(v)
        }

        override fun onBindViewHolder(holder: CitationVH, position: Int) {
            val c = elements[position]
            val estJour = c.id == citationDuJourId
            holder.pastilleTheme.text = getString(c.theme.labelRes)
            holder.pastilleTheme.setBackgroundResource(c.theme.pastilleRes)
            holder.pastilleTheme.setTextColor(ContextCompat.getColor(this@MainActivity, c.theme.couleurTexteRes))
            holder.texte.text = "«\u00A0${c.texte}\u00A0»"
            holder.auteur.text = c.signatureAuteur()
            holder.astuce.text = c.astuce
            holder.aujourdhui.visibility = if (estJour) View.VISIBLE else View.GONE
            holder.carte.setBackgroundResource(
                if (estJour) R.drawable.fond_verre_carte_active else R.drawable.fond_verre_carte
            )
            holder.partager.setOnClickListener { partagerCitation(c) }
        }
    }

    private class LoiVH(v: View) : RecyclerView.ViewHolder(v) {
        val carte: View = v.findViewById(R.id.carte)
        val numero: TextView = v.findViewById(R.id.item_numero)
        val titre: TextView = v.findViewById(R.id.item_titre)
        val resume: TextView = v.findViewById(R.id.item_resume)
        val aujourdhui: TextView = v.findViewById(R.id.item_aujourdhui)
        val partager: View = v.findViewById(R.id.item_partager)
    }

    private class CitationVH(v: View) : RecyclerView.ViewHolder(v) {
        val carte: View = v.findViewById(R.id.carte_citation)
        val pastilleTheme: TextView = v.findViewById(R.id.citation_pastille_theme)
        val texte: TextView = v.findViewById(R.id.citation_texte)
        val auteur: TextView = v.findViewById(R.id.citation_auteur)
        val astuce: TextView = v.findViewById(R.id.citation_astuce)
        val aujourdhui: TextView = v.findViewById(R.id.citation_aujourdhui)
        val partager: View = v.findViewById(R.id.citation_partager)
    }
}
