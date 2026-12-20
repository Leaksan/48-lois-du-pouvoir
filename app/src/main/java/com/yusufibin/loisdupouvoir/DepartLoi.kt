
package com.yusufibin.loisdupouvoir

import android.app.Activity
import android.app.AlertDialog
import android.widget.ArrayAdapter
import android.widget.Toast

/** v1.4 : choix de la loi de départ, avec confirmation. */
object DepartLoi {

    fun choisirDansListe(activite: Activity, apres: () -> Unit) {
        val items = Lois.toutes.map { activite.getString(R.string.depart_loi_item, it.numero, it.titre) }
        val adapter = ArrayAdapter(activite, android.R.layout.simple_list_item_1, items)
        AlertDialog.Builder(activite)
            .setTitle(R.string.depart_loi_choisir)
            .setAdapter(adapter) { _, which -> confirmer(activite, Lois.toutes[which].numero, apres) }
            .setNegativeButton(R.string.annuler, null)
            .show()
    }

    fun confirmer(activite: Activity, n: Int, apres: () -> Unit) {
        val loi = Lois.toutes.first { it.numero == n }
        val mode = Cycle.mode(activite)
        val aujourdhui = LoiDuJour.entreeDuJour(activite)
        val immediat = aujourdhui is EntreeDuJour.EntreeLoi || mode == MoteurCycle.LOIS_DABORD
        val sb = StringBuilder(activite.getString(R.string.depart_loi_confirmer, n, if (n == 1) 48 else n - 1))
        if (immediat) sb.append(activite.getString(R.string.depart_loi_confirmer_aujourdhui, n))
        if (!Cycle.loisOrdonnees(activite)) sb.append(activite.getString(R.string.depart_loi_confirmer_ordre_off))
        AlertDialog.Builder(activite)
            .setTitle(activite.getString(R.string.depart_loi_confirmer_titre, n) )
            .setMessage(activite.getString(R.string.depart_loi_item, loi.numero, loi.titre) + "\n\n" + sb.toString())
            .setPositiveButton(R.string.depart_loi_ok) { _, _ ->
                Cycle.commencerALoi(activite, n)
                MiseAJourQuotidienne.rafraichirWidgets(activite)
                Toast.makeText(activite, activite.getString(R.string.depart_loi_fait, n), Toast.LENGTH_SHORT).show()
                apres()
            }
            .setNegativeButton(R.string.annuler, null)
            .show()
    }
}
