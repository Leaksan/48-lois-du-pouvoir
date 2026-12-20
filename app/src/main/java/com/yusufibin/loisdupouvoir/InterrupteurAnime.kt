package com.yusufibin.loisdupouvoir

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.OvershootInterpolator

/** Interrupteur Liquid Glass animé : le curseur glisse avec un léger rebond et la piste change de couleur. */
class InterrupteurAnime @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    var actif: Boolean = false
        private set

    /** Couleur de la piste quand l'interrupteur est actif. */
    var couleurActif: Int = Color.parseColor("#F5C542")

    private var position = 0f // 0 = inactif, 1 = actif
    private var animation: ValueAnimator? = null
    private val peinture = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val dp = resources.displayMetrics.density

    private val pisteInactive = Color.parseColor("#33FFFFFF")
    private val bordure = Color.parseColor("#40FFFFFF")

    fun definir(valeur: Boolean, animer: Boolean) {
        if (valeur == actif && (animation == null || animation?.isRunning != true)) {
            position = if (valeur) 1f else 0f
            invalidate()
            return
        }
        actif = valeur
        animation?.cancel()
        val cible = if (valeur) 1f else 0f
        if (!animer || !Animations.actives(context)) {
            position = cible
            invalidate()
            return
        }
        animation = ValueAnimator.ofFloat(position, cible).apply {
            duration = 320
            interpolator = OvershootInterpolator(1.4f)
            addUpdateListener { position = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val p = position.coerceIn(-0.1f, 1.1f)
        val pc = p.coerceIn(0f, 1f)
        val couleur = ArgbEvaluator().evaluate(pc, pisteInactive, couleurActif) as Int

        // Lueur douce autour de la piste quand actif
        if (pc > 0f) {
            peinture.style = Paint.Style.FILL
            peinture.color = couleurActif
            peinture.alpha = (40 * pc).toInt()
            rect.set(-2 * dp, -2 * dp, w + 2 * dp, h + 2 * dp)
            canvas.drawRoundRect(rect, h / 2 + 2 * dp, h / 2 + 2 * dp, peinture)
        }

        peinture.style = Paint.Style.FILL
        peinture.color = couleur
        peinture.alpha = Color.alpha(couleur)
        rect.set(0f, 0f, w, h)
        canvas.drawRoundRect(rect, h / 2, h / 2, peinture)

        peinture.style = Paint.Style.STROKE
        peinture.strokeWidth = 1 * dp
        peinture.color = bordure
        rect.set(0.5f * dp, 0.5f * dp, w - 0.5f * dp, h - 0.5f * dp)
        canvas.drawRoundRect(rect, h / 2, h / 2, peinture)

        // Curseur
        val marge = 3 * dp
        val r = (h - 2 * marge) / 2
        val cx = marge + r + (w - 2 * marge - 2 * r) * p
        peinture.style = Paint.Style.FILL
        peinture.color = Color.parseColor("#33000000")
        canvas.drawCircle(cx, h / 2 + 1 * dp, r, peinture)
        peinture.color = if (pc > 0.5f) Color.parseColor("#FF1A1405") else Color.parseColor("#FFF8F9FC")
        // transition douce de la couleur du curseur
        peinture.color = ArgbEvaluator().evaluate(pc, Color.parseColor("#FFF8F9FC"), Color.parseColor("#FF1A1405")) as Int
        canvas.drawCircle(cx, h / 2, r, peinture)
    }
}
