package com.calorieoverlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

class SelectionView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    interface OnSelectionCompleteListener {
        fun onSelectionComplete(rect: RectF)
        fun onSelectionCancelled()
    }

    private val fillPaint = Paint().apply {
        color = Color.parseColor("#44E94560")
        style = Paint.Style.FILL
    }

    private val strokePaint = Paint().apply {
        color = Color.parseColor("#E94560")
        style = Paint.Style.STROKE
        strokeWidth = 3f
        isAntiAlias = true
    }

    private val cornerPaint = Paint().apply {
        color = Color.parseColor("#E94560")
        style = Paint.Style.FILL
        isAntiAlias = true
    }

    private var startX = 0f
    private var startY = 0f
    private var currentX = 0f
    private var currentY = 0f
    private var isSelecting = false

    var listener: OnSelectionCompleteListener? = null

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                currentX = event.x
                currentY = event.y
                isSelecting = true
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                currentX = event.x
                currentY = event.y
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                currentX = event.x
                currentY = event.y
                isSelecting = false
                invalidate()

                val rect = getSelectionRect()
                // Minimum selection size 50x30px
                if (rect.width() > 50 && rect.height() > 30) {
                    listener?.onSelectionComplete(rect)
                } else {
                    // Too small, reset
                    resetSelection()
                }
                return true
            }
        }
        return false
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!isSelecting && startX == 0f) return

        val rect = getSelectionRect()

        // Draw fill
        canvas.drawRoundRect(rect, 8f, 8f, fillPaint)

        // Draw border
        canvas.drawRoundRect(rect, 8f, 8f, strokePaint)

        // Draw corner handles
        val handleSize = 12f
        // Top-left
        canvas.drawCircle(rect.left, rect.top, handleSize / 2, cornerPaint)
        // Top-right
        canvas.drawCircle(rect.right, rect.top, handleSize / 2, cornerPaint)
        // Bottom-left
        canvas.drawCircle(rect.left, rect.bottom, handleSize / 2, cornerPaint)
        // Bottom-right
        canvas.drawCircle(rect.right, rect.bottom, handleSize / 2, cornerPaint)
    }

    private fun getSelectionRect(): RectF {
        return RectF(
            minOf(startX, currentX),
            minOf(startY, currentY),
            maxOf(startX, currentX),
            maxOf(startY, currentY)
        )
    }

    fun resetSelection() {
        startX = 0f
        startY = 0f
        currentX = 0f
        currentY = 0f
        isSelecting = false
        invalidate()
    }
}
