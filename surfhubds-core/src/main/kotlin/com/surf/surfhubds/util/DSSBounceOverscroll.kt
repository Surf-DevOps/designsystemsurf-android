package com.surf.surfhubds.util

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.content.Context
import android.graphics.Canvas
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.EdgeEffect
import androidx.core.widget.EdgeEffectCompat
import androidx.core.widget.NestedScrollView
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.FloatPropertyCompat
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.surf.surfhubds.R
import kotlin.math.max
import kotlin.math.min

/**
 * Overscroll "elástico" estilo iOS (rubber band) para listas e scrolls.
 *
 * Substitui o glow/stretch nativo do Android por um deslocamento do conteúdo que
 * oferece resistência crescente ao puxar além da borda e volta com uma mola ao soltar.
 * Um fling que bate na borda também "quica" (onAbsorb).
 *
 * Funciona trocando o [EdgeEffect] da view — sem interceptar toque —, então convive
 * com nested scrolling, bottom sheets (o sheet continua arrastando pelo topo) e
 * pull-to-refresh:
 * - [RecyclerView]: via [RecyclerView.setEdgeEffectFactory] (API pública). Move os filhos,
 *   não a RecyclerView, para o fundo e as views vizinhas ficarem paradas.
 * - [NestedScrollView]: troca `mEdgeGlowTop`/`mEdgeGlowBottom` (campos públicos do androidx).
 *   Move o filho único.
 * - `android.widget.ScrollView`/`HorizontalScrollView` NÃO são suportados (os campos são
 *   hidden API bloqueada para targetSdk > 28). Use [NestedScrollView] no lugar.
 *
 * Ligado automaticamente em [com.surf.surfhubds.SurfHubDS.initialize] via [register]:
 * todas as Activities (e os bottom sheets do DS) passam a ter o efeito sem editar telas.
 * Exceções:
 * - views com `overScrollMode = OVER_SCROLL_NEVER` ficam sem efeito nenhum (como antes);
 * - a RecyclerView interna do [ViewPager2] é ignorada (PageTransformers usam translation);
 * - RecyclerViews com `edgeEffectFactory` customizada são respeitadas;
 * - [exclude] desliga numa view específica; [isEnabled] = false desliga globalmente
 *   (setar antes de `SurfHubDS.initialize`).
 */
object DSSBounceOverscroll {

    /** Liga/desliga a instalação automática. Setar antes de `SurfHubDS.initialize`. */
    @Volatile
    var isEnabled: Boolean = true

    /** Resistência do elástico (constante do UIScrollView ≈ 0.55). Menor = mais duro. */
    var resistance: Float = 0.55f

    /** Rigidez da mola de retorno. */
    var stiffness: Float = 280f

    /** Fração da velocidade do fling convertida em quique ao bater na borda. */
    var flingVelocityFactor: Float = 0.45f

    /** Liga o efeito automático em todas as Activities do app. Idempotente. */
    fun register(application: Application) {
        if (registered) return
        registered = true
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                // onStarted (e não onCreated): acessar decorView antes do setContentView
                // impediria requestWindowFeature nas Activities.
                activity.window?.decorView?.let(::watch)
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    @Volatile
    private var registered = false

    /**
     * Observa a árvore a partir de [root] e aplica o efeito em toda RecyclerView /
     * NestedScrollView que aparecer (inclusive as adicionadas depois, ex.: fragments).
     * Idempotente.
     */
    fun watch(root: View) {
        if (!isEnabled || root.getTag(R.id.dss_bounce_overscroll_watcher) != null) return
        val listener = ViewTreeObserver.OnGlobalLayoutListener { applyToTree(root) }
        root.setTag(R.id.dss_bounce_overscroll_watcher, listener)
        root.viewTreeObserver.addOnGlobalLayoutListener(listener)
        applyToTree(root)
    }

    /** Aplica o efeito em todas as views roláveis suportadas dentro de [root]. */
    fun applyToTree(root: View) {
        if (!isEnabled) return
        apply(root)
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) applyToTree(root.getChildAt(i))
        }
    }

    /**
     * Aplica o efeito numa view específica (RecyclerView ou NestedScrollView).
     * Retorna `true` se a view tem (ou passou a ter) o efeito.
     */
    fun apply(view: View): Boolean {
        if (!isEnabled) return false
        if (view.getTag(R.id.dss_bounce_overscroll) != null) return true
        if (view.getTag(R.id.dss_bounce_overscroll_excluded) != null) return false
        if (view.overScrollMode == View.OVER_SCROLL_NEVER) return false
        return when (view) {
            is RecyclerView -> installOn(view)
            is NestedScrollView -> installOn(view)
            else -> false
        }
    }

    /** Desliga o efeito em [view] (e impede a instalação automática nela). */
    @SuppressLint("VisibleForTests")
    fun exclude(view: View) {
        view.setTag(R.id.dss_bounce_overscroll_excluded, true)
        val installed = view.getTag(R.id.dss_bounce_overscroll) as? Array<*> ?: return
        installed.filterIsInstance<Bounce>().forEach { it.reset() }
        view.setTag(R.id.dss_bounce_overscroll, null)
        when (view) {
            is RecyclerView -> view.edgeEffectFactory = RecyclerView(view.context).edgeEffectFactory
            is NestedScrollView -> {
                view.mEdgeGlowTop = EdgeEffectCompat.create(view.context, null)
                view.mEdgeGlowBottom = EdgeEffectCompat.create(view.context, null)
            }
        }
    }

    // --- instalação -------------------------------------------------------------------

    private fun installOn(rv: RecyclerView): Boolean {
        // PageTransformers do ViewPager2 animam translation dos filhos — não mexer.
        if (rv.parent is ViewPager2) return false
        // Alguém já customizou a factory: respeita. (A factory padrão varia com a versão da
        // recyclerview — 1.4+ usa uma subclasse "Stretch" — e o R8 pode renomear a classe,
        // então compara com a de uma RecyclerView recém-criada em vez de por nome.)
        if (rv.edgeEffectFactory.javaClass != defaultFactoryClass(rv.context)) return false

        val bounces = arrayOfNulls<Bounce>(2) // [0] = vertical, [1] = horizontal
        rv.setTag(R.id.dss_bounce_overscroll, bounces)

        fun bounceFor(vertical: Boolean): Bounce {
            val idx = if (vertical) 0 else 1
            return bounces[idx] ?: Bounce(rv, vertical) { offset ->
                for (i in 0 until rv.childCount) rv.getChildAt(i).setAxisTranslation(vertical, offset)
            }.also { bounces[idx] = it }
        }

        // Filhos que entram durante o quique nascem já deslocados.
        rv.addOnChildAttachStateChangeListener(object : RecyclerView.OnChildAttachStateChangeListener {
            override fun onChildViewAttachedToWindow(view: View) {
                bounces[0]?.offset?.takeIf { it != 0f }?.let { view.translationY = it }
                bounces[1]?.offset?.takeIf { it != 0f }?.let { view.translationX = it }
            }

            override fun onChildViewDetachedFromWindow(view: View) {
                // ViewHolder reciclado não pode voltar deslocado.
                if (bounces[0]?.offset?.let { it != 0f } == true) view.translationY = 0f
                if (bounces[1]?.offset?.let { it != 0f } == true) view.translationX = 0f
            }
        })

        rv.edgeEffectFactory = object : RecyclerView.EdgeEffectFactory() {
            override fun createEdgeEffect(view: RecyclerView, direction: Int): EdgeEffect {
                val vertical = direction == DIRECTION_TOP || direction == DIRECTION_BOTTOM
                val sign = if (direction == DIRECTION_TOP || direction == DIRECTION_LEFT) 1 else -1
                return BounceEdgeEffect(view.context, bounceFor(vertical), sign)
            }
        }
        return true
    }

    private var defaultFactoryClass: Class<*>? = null

    private fun defaultFactoryClass(context: Context): Class<*> =
        defaultFactoryClass ?: RecyclerView(context).edgeEffectFactory.javaClass.also { defaultFactoryClass = it }

    @SuppressLint("VisibleForTests")
    private fun installOn(sv: NestedScrollView): Boolean {
        val bounce = Bounce(sv, vertical = true) { offset -> sv.getChildAt(0)?.translationY = offset }
        sv.setTag(R.id.dss_bounce_overscroll, arrayOf(bounce))
        sv.mEdgeGlowTop = BounceEdgeEffect(sv.context, bounce, 1)
        sv.mEdgeGlowBottom = BounceEdgeEffect(sv.context, bounce, -1)
        return true
    }

    private fun View.setAxisTranslation(vertical: Boolean, value: Float) {
        if (vertical) translationY = value else translationX = value
    }

    // --- física -----------------------------------------------------------------------

    /**
     * Estado de um eixo de uma view: [offset] em px, positivo = borda inicial (topo/esquerda)
     * puxada, negativo = borda final. Compartilhado pelos dois EdgeEffects do eixo.
     */
    private class Bounce(
        private val host: View,
        private val vertical: Boolean,
        private val applyOffset: (Float) -> Unit,
    ) {
        var offset = 0f
            private set

        private val spring = SpringAnimation(this, OFFSET, 0f).apply {
            spring = SpringForce(0f).setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY)
            minimumVisibleChange = DynamicAnimation.MIN_VISIBLE_CHANGE_PIXELS
        }

        val isAnimating: Boolean get() = spring.isRunning

        val size: Float get() = max(if (vertical) host.height else host.width, 1).toFloat()

        fun setOffset(value: Float) {
            if (value == offset) return
            offset = value
            applyOffset(value)
        }

        /** Quanto a borda [sign] está puxada, em px (>= 0). */
        fun extent(sign: Int): Float = max(0f, offset * sign)

        /**
         * Arrasto do dedo na borda [sign]. [deltaFraction] é fração do tamanho da view:
         * positivo puxa para fora, negativo devolve. Retorna a fração consumida.
         */
        fun pull(sign: Int, deltaFraction: Float): Float {
            spring.cancel()
            if (deltaFraction == 0f) return 0f // "agarrar" o quique no ACTION_DOWN
            val size = size
            val current = extent(sign)
            // Derivada da curva do UIScrollView: x' = c·(1 − x/d)² → resistência cresce com x.
            val factor = DSSBounceOverscroll.resistance * square(1f - min(current / size, 1f))
            val deltaPx = deltaFraction * size
            return if (deltaPx >= 0f) {
                setOffset((current + deltaPx * factor) * sign)
                deltaFraction
            } else {
                val maxRelease = if (factor > 0f) current / factor else current
                val rawPx = max(deltaPx, -maxRelease)
                setOffset(max(0f, current + rawPx * factor) * sign)
                rawPx / size
            }
        }

        fun release() {
            if (offset == 0f || spring.isRunning) return
            spring.setStartVelocity(0f)
            start()
        }

        /** Fling bateu na borda [sign] com [velocity] px/s (positivo = indo para fora). */
        fun absorb(sign: Int, velocity: Int) {
            spring.cancel()
            spring.setStartVelocity(sign * velocity * DSSBounceOverscroll.flingVelocityFactor)
            start()
        }

        fun reset() {
            spring.cancel()
            setOffset(0f)
        }

        private fun start() {
            spring.spring.stiffness = DSSBounceOverscroll.stiffness
            spring.start()
        }

        private fun square(x: Float) = x * x

        companion object {
            val OFFSET = object : FloatPropertyCompat<Bounce>("dssBounceOffset") {
                override fun getValue(b: Bounce) = b.offset
                override fun setValue(b: Bounce, value: Float) = b.setOffset(value)
            }
        }
    }

    /**
     * EdgeEffect que não desenha nada: só alimenta o [Bounce]. Implementa a API de
     * distância do Android 12+ (getDistance/onPullDistance) para que a view "agarre" o
     * quique no toque e devolva o elástico quando o dedo inverte o sentido.
     */
    private class BounceEdgeEffect(
        context: Context,
        private val bounce: Bounce,
        private val sign: Int,
    ) : EdgeEffect(context) {

        override fun onPull(deltaDistance: Float) {
            bounce.pull(sign, deltaDistance)
        }

        override fun onPull(deltaDistance: Float, displacement: Float) {
            bounce.pull(sign, deltaDistance)
        }

        override fun onPullDistance(deltaDistance: Float, displacement: Float): Float =
            bounce.pull(sign, deltaDistance)

        override fun getDistance(): Float = bounce.extent(sign) / bounce.size

        override fun onRelease() = bounce.release()

        override fun onAbsorb(velocity: Int) = bounce.absorb(sign, velocity)

        // finish() é "encerre já": em vez de pular, volta pela mola.
        override fun finish() = bounce.release()

        override fun isFinished(): Boolean = bounce.extent(sign) == 0f

        override fun draw(canvas: Canvas): Boolean = false
    }
}
