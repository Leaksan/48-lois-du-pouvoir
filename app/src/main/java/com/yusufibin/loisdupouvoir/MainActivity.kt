package com.yusufibin.loisdupouvoir

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val liste = findViewById<RecyclerView>(R.id.liste_lois)
        liste.layoutManager = LinearLayoutManager(this)
        liste.adapter = LoisAdapter()


        MiseAJourQuotidienne.programmer(this)
    }

    override fun onResume() {
        super.onResume()
        afficherLoiDuJour()
        MiseAJourQuotidienne.rafraichirWidgets(this)
    }

    private fun afficherLoiDuJour() {
        // L'en-tête vit dans la liste : on le fait relier par l'adaptateur.
        findViewById<RecyclerView>(R.id.liste_lois).adapter?.notifyItemChanged(0)
    }

    private fun partagerLoiDuJour() {
        val loi = LoiDuJour.loiDuJour()
        val texte = getString(R.string.partage_texte, loi.numero, loi.titre, loi.resume)
        val envoi = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texte)
        }
        startActivity(Intent.createChooser(envoi, getString(R.string.partager_via)))
    }

    private inner class LoisAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        var loiDuJour: Int = LoiDuJour.loiDuJour().numero
            set(value) { field = value; notifyDataSetChanged() }

        private val TYPE_ENTETE = 0
        private val TYPE_LOI = 1

        override fun getItemCount() = Lois.toutes.size + 1
        override fun getItemViewType(position: Int) = if (position == 0) TYPE_ENTETE else TYPE_LOI

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val inf = LayoutInflater.from(parent.context)
            return if (viewType == TYPE_ENTETE) {
                EnteteVH(inf.inflate(R.layout.item_entete, parent, false))
            }
            else LoiVH(inf.inflate(R.layout.item_loi, parent, false))
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            if (holder is EnteteVH) {
                val loi = LoiDuJour.loiDuJour()
                holder.date.text = SimpleDateFormat("EEEE d MMMM yyyy", Locale.FRENCH).format(Date())
                    .replaceFirstChar { it.titlecase(Locale.FRENCH) }
                holder.numero.text = getString(R.string.loi_numero, loi.numero)
                holder.titre.text = loi.titre
                holder.resume.text = loi.resume
                holder.partager.setOnClickListener { partagerLoiDuJour() }
                return
            }
            if (holder is LoiVH) {
                val loi = Lois.toutes[position - 1]
                holder.numero.text = getString(R.string.loi_numero, loi.numero)
                holder.titre.text = loi.titre
                holder.resume.text = loi.resume
                holder.aujourdhui.visibility = if (loi.numero == loiDuJour) View.VISIBLE else View.GONE
                holder.carte.setBackgroundResource(
                    if (loi.numero == loiDuJour) R.drawable.fond_carte_active else R.drawable.fond_carte
                )
            }
        }
    }

    private class EnteteVH(v: View) : RecyclerView.ViewHolder(v) {
        val date: TextView = v.findViewById(R.id.aujourdhui_date)
        val numero: TextView = v.findViewById(R.id.aujourdhui_numero)
        val titre: TextView = v.findViewById(R.id.aujourdhui_titre)
        val resume: TextView = v.findViewById(R.id.aujourdhui_resume)
        val partager: View = v.findViewById(R.id.bouton_partager)
    }
    private class LoiVH(v: View) : RecyclerView.ViewHolder(v) {
        val carte: View = v.findViewById(R.id.carte)
        val numero: TextView = v.findViewById(R.id.item_numero)
        val titre: TextView = v.findViewById(R.id.item_titre)
        val resume: TextView = v.findViewById(R.id.item_resume)
        val aujourdhui: TextView = v.findViewById(R.id.item_aujourdhui)
    }
}
