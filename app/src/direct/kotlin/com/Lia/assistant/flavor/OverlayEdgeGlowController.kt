package com.Lia.assistant.flavor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.SweepGradient
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.WindowManager

object OverlayEdgeGlowController {
    private var wm: WindowManager? = null
    private var view: View? = null

    fun start(ctx: Context) {
        if (!Settings.canDrawOverlays(ctx)) return
        Handler(Looper.getMainLooper()).post {
            if (view != null) return@post
            try {
                val manager = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val v = GlowEdgeView(ctx)
                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                )
                manager.addView(v, params)
                wm = manager
                view = v
            } catch (_: Exception) {}
        }
    }

    fun stop(ctx: Context) {
        Handler(Looper.getMainLooper()).post {
            val v = view as? GlowEdgeView
            v?.stopAnim()
            if (v != null) {
                try { wm?.removeView(v) } catch (_: Exception) {}
            }
            view = null
            wm = null
        }
    }

    private class GlowEdgeView(ctx: Context) : View(ctx) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 14f
        }
        private val matrix = Matrix()
        private val rect = RectF()
        private val handler = Handler(Looper.getMainLooper())
        private var gradient: SweepGradient? = null
        private var angle = 0f
        private var running = true

        private val ticker = object : Runnable {
            override fun run() {
                if (!running) return
                angle = (angle + 5f) % 360f
                invalidate()
                handler.postDelayed(this, 33)
            }
        }

        init { handler.post(ticker) }
        fun stopAnim() { running = false; handler.removeCallbacks(ticker) }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            val cols = intArrayOf(0xFF8B5CF6.toInt(), 0xFFFF6FAE.toInt(), 0xFF3FE0D0.toInt(), 0xFFFFB547.toInt(), 0xFF8B5CF6.toInt())
            gradient = SweepGradient(w / 2f, h / 2f, cols, null)
            paint.shader = gradient
            rect.set(7f, 7f, w - 7f, h - 7f)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val g = gradient ?: return
            matrix.setRotate(angle, width / 2f, height / 2f)
            g.setLocalMatrix(matrix)
            canvas.drawRoundRect(rect, 36f, 36f, paint)
        }
    }
}
