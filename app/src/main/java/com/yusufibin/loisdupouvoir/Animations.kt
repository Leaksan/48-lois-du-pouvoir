package com.yusufibin.loisdupouvoir

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import androidx.recyclerview.widget.RecyclerView

/** Animations « Liquid Glass » : fluides, sobres, désactivées si le système demande de réduire les animations. */
object Animations {

    val doux = PathInterpolator(0.2f, 0f, 0f, 1f)
    val sortie = PathInterpolator(0.4f, 0f, 1f, 1f)

    fun actives(context: Context): Boolean = try {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f &&
            ValueAnimator.areAnimatorsEnabled()
    } catch (e: Exception) {
        true
    }

    private fun View.dp(v: Float) = v * resources.displayMetrics.density

    /** Remet une vue dans son état final visible. */
    fun reinitialiser(v: View) {
        v.animate().cancel()
        v.alpha = 1f
        v.translationX = 0f
        v.translationY = 0f
        v.scaleX = 1f
        v.scaleY = 1f
    }

    /** Apparition de la carte du jour : fondu + léger zoom + glissement vers le haut. */
    fun entreeCarteJour(carte: View, vararg suivants: View) {
        if (!actives(carte.context)) {
            reinitialiser(carte); suivants.forEach { reinitialiser(it) }; return
        }
        carte.animate().cancel()
        carte.alpha = 0f
        carte.scaleX = 0.94f
        carte.scaleY = 0.94f
        carte.translationY = carte.dp(26f)
        carte.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
            .setDuration(620).setStartDelay(40).setInterpolator(doux).start()
        suivants.forEachIndexed { i, v ->
            v.animate().cancel()
            v.alpha = 0f
            v.translationY = v.dp(18f)
            v.animate().alpha(1f).translationY(0f)
                .setDuration(520).setStartDelay(200L + i * 90L).setInterpolator(doux).start()
        }
    }

    /** Transition entre onglets : l'ancienne vue s'efface, la nouvelle glisse depuis le côté du nouvel onglet. */
    fun transitionOnglet(sortante: View?, entrante: View, direction: Int) {
        if (sortante === entrante) return
        if (!actives(entrante.context)) {
            sortante?.let { it.animate().cancel(); reinitialiser(it); it.visibility = View.GONE }
            entrante.visibility = View.VISIBLE
            reinitialiser(entrante)
            return
        }
        if (sortante != null && sortante.visibility == View.VISIBLE) {
            sortante.animate().cancel()
            sortante.animate().alpha(0f).translationX(-direction * sortante.dp(28f)).scaleX(0.98f).scaleY(0.98f)
                .setDuration(160).setInterpolator(sortie)
                .withEndAction {
                    sortante.visibility = View.GONE
                    reinitialiser(sortante)
                }.start()
        }
        entrante.animate().cancel()
        entrante.visibility = View.VISIBLE
        entrante.alpha = 0f
        entrante.translationX = direction * entrante.dp(44f)
        entrante.scaleX = 0.985f
        entrante.scaleY = 0.985f
        entrante.animate().alpha(1f).translationX(0f).scaleX(1f).scaleY(1f)
            .setDuration(360).setStartDelay(if (sortante != null) 90 else 0).setInterpolator(doux)
            .withEndAction { reinitialiser(entrante) }
            .start()
    }

    /** Retour d'appui : la vue se réduit légèrement sous le doigt puis revient avec un petit rebond. */
    @SuppressLint("ClickableViewAccessibility")
    fun retourAppui(v: View, echelle: Float = 0.965f) {
        v.setOnTouchListener { vue, ev ->
            if (actives(vue.context)) {
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> vue.animate().scaleX(echelle).scaleY(echelle).setDuration(110)
                        .setInterpolator(doux).start()
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> vue.animate().scaleX(1f).scaleY(1f)
                        .setDuration(260).setInterpolator(OvershootInterpolator(2.2f)).start()
                }
            }
            false
        }
    }

    /** Déplier / replier un bloc avec animation de hauteur et fondu. */
    fun deplier(v: View, ouvrir: Boolean) {
        val parent = v.parent as? ViewGroup
        if (!actives(v.context) || parent == null) {
            v.visibility = if (ouvrir) View.VISIBLE else View.GONE
            v.alpha = 1f
            v.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
            return
        }
        (v.getTag(R.id.tag_animateur_hauteur) as? ValueAnimator)?.cancel()
        if (ouvrir) {
            val largeur = parent.width - parent.paddingLeft - parent.paddingRight
            v.measure(
                View.MeasureSpec.makeMeasureSpec(largeur.coerceAtLeast(0), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val cible = v.measuredHeight
            v.layoutParams.height = 0
            v.visibility = View.VISIBLE
            v.alpha = 0f
            val a = ValueAnimator.ofFloat(0f, 1f).setDuration(340)
            a.interpolator = doux
            a.addUpdateListener {
                val f = it.animatedValue as Float
                v.layoutParams.height = (cible * f).toInt()
                v.alpha = f
                v.requestLayout()
            }
            a.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    v.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    v.alpha = 1f
                    v.requestLayout()
                }
            })
            v.setTag(R.id.tag_animateur_hauteur, a)
            a.start()
        } else {
            val depart = v.height
            val a = ValueAnimator.ofFloat(1f, 0f).setDuration(260)
            a.interpolator = doux
            a.addUpdateListener {
                val f = it.animatedValue as Float
                v.layoutParams.height = (depart * f).toInt()
                v.alpha = f
                v.requestLayout()
            }
            a.addListener(object : AnimatorListenerAdapter() {
                var annule = false
                override fun onAnimationCancel(animation: Animator) { annule = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (!annule) v.visibility = View.GONE
                    v.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                    v.alpha = 1f
                    v.requestLayout()
                }
            })
            v.setTag(R.id.tag_animateur_hauteur, a)
            a.start()
        }
    }

    /** Fait apparaître en cascade les éléments visibles d'une liste. */
    fun cascadeListe(rv: RecyclerView) {
        if (!actives(rv.context)) return
        rv.post {
            var rang = 0
            for (i in 0 until rv.childCount) {
                val c = rv.getChildAt(i)
                c.animate().cancel()
                c.alpha = 0f
                c.translationY = c.dp(30f)
                c.scaleX = 0.97f
                c.scaleY = 0.97f
                c.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                    .setDuration(460).setStartDelay(40L + rang * 55L).setInterpolator(doux)
                    .withEndAction { c.alpha = 1f; c.translationY = 0f; c.scaleX = 1f; c.scaleY = 1f }
                    .start()
                rang++
            }
        }
    }

    /** Anime l'apparition d'un élément quand il entre dans la liste par défilement. */
    fun apparitionElement(v: View) {
        if (!actives(v.context)) { v.alpha = 1f; v.translationY = 0f; return }
        v.animate().cancel()
        v.alpha = 0f
        v.translationY = v.dp(22f)
        v.animate().alpha(1f).translationY(0f).setDuration(380).setInterpolator(DecelerateInterpolator(1.6f))
            .withEndAction { v.alpha = 1f; v.translationY = 0f }.start()
    }
}

/**
 * Reflet lumineux qui balaie une pastille (badge).
 * Posé en foreground de la vue ; suit la forme arrondie.
 */
class RefletPastille(private val couleur: Int = Color.WHITE, private val intensite: Int = 0x70) : Drawable() {
    private val peinture = Paint(Paint.ANTI_ALIAS_FLAG)
    private var animateur: ValueAnimator? = null
    private var progression = -1f
    private val rect = RectF()

    fun demarrer(vue: View, delai: Long = 0L) {
        if (!Animations.actives(vue.context)) return
        if (animateur?.isRunning == true) return
        animateur = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 3600
            startDelay = delai
            // v1.3 : quelques passages seulement, puis le reflet s'arrête (moins de CPU au repos).
            repeatCount = 2
            repeatMode = ValueAnimator.RESTART
            interpolator = Animations.doux
            addUpdateListener {
                val f = it.animatedValue as Float
                // Le reflet passe pendant 40 % du cycle, puis pause (effet premium, pas agressif).
                progression = if (f < 0.4f) f / 0.4f else -1f
                invalidateSelf()
            }
            start()
        }
    }

    fun arreter() {
        animateur?.cancel()
        animateur = null
        progression = -1f
        invalidateSelf()
    }

    override fun draw(canvas: Canvas) {
        if (progression < 0f) return
        val b = bounds
        if (b.width() <= 0) return
        val l = b.width().toFloat()
        val bande = l * 0.55f
        val x = -bande + (l + 2 * bande) * progression
        peinture.shader = LinearGradient(
            x, 0f, x + bande, b.height().toFloat() * 0.6f,
            intArrayOf(Color.TRANSPARENT, (intensite shl 24) or (couleur and 0xFFFFFF), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
        )
        rect.set(b)
        val rayon = b.height() / 2f
        canvas.drawRoundRect(rect, rayon, rayon, peinture)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
