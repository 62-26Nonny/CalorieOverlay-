package com.calorieoverlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AnimationUtils
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlin.math.abs

class OverlayService : Service() {

    companion object {
        var isRunning = false
        const val CHANNEL_ID = "calorie_overlay_channel"
        const val NOTIF_ID = 1001
    }

    private lateinit var windowManager: WindowManager
    private var bubbleView: View? = null
    private var selectionView: View? = null
    private var resultView: View? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var apiClient: ClaudeApiClient? = null

    // Bubble drag state
    private var bubbleInitialX = 0
    private var bubbleInitialY = 0
    private var touchInitialX = 0f
    private var touchInitialY = 0f
    private var isDragging = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val prefs = getSharedPreferences("calorie_prefs", Context.MODE_PRIVATE)
        val apiKey = prefs.getString("api_key", "") ?: ""
        if (apiKey.isNotEmpty()) {
            apiClient = ClaudeApiClient(apiKey)
        }

        createNotificationChannel()
        startForeground(NOTIF_ID, buildNotification())
        showBubble()
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        removeBubble()
        removeSelectionOverlay()
        removeResultCard()
    }

    // ─── Floating Bubble ─────────────────────────────────────────────────────

    @SuppressLint("ClickableViewAccessibility", "InflateParams")
    private fun showBubble() {
        val inflater = LayoutInflater.from(this)
        bubbleView = inflater.inflate(R.layout.layout_floating_bubble, null)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 50
            y = 300
        }

        val fabBubble = bubbleView!!.findViewById<FrameLayout>(R.id.fabBubble)

        fabBubble.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    bubbleInitialX = params.x
                    bubbleInitialY = params.y
                    touchInitialX = event.rawX
                    touchInitialY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchInitialX
                    val dy = event.rawY - touchInitialY
                    if (abs(dx) > 8 || abs(dy) > 8) isDragging = true
                    if (isDragging) {
                        params.x = (bubbleInitialX + dx).toInt()
                        params.y = (bubbleInitialY + dy).toInt()
                        windowManager.updateViewLayout(bubbleView, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        onBubbleClicked()
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(bubbleView, params)
    }

    private fun onBubbleClicked() {
        // Check accessibility service
        if (!CalorieAccessibilityService.isServiceEnabled()) {
            Toast.makeText(this, "กรุณาเปิด Accessibility Service ก่อน\n(ไปที่ Settings → Accessibility)", Toast.LENGTH_LONG).show()
            return
        }
        removeResultCard()
        showSelectionOverlay()
    }

    private fun removeBubble() {
        bubbleView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
            bubbleView = null
        }
    }

    // ─── Selection Overlay ───────────────────────────────────────────────────

    @SuppressLint("InflateParams")
    private fun showSelectionOverlay() {
        val inflater = LayoutInflater.from(this)
        selectionView = inflater.inflate(R.layout.layout_selection_overlay, null)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        val selView = selectionView!!.findViewById<SelectionView>(R.id.selectionView)
        val btnCancel = selectionView!!.findViewById<TextView>(R.id.btnCancelSelection)

        selView.listener = object : SelectionView.OnSelectionCompleteListener {
            override fun onSelectionComplete(rect: RectF) {
                removeSelectionOverlay()
                processSelectedRegion(rect)
            }

            override fun onSelectionCancelled() {
                removeSelectionOverlay()
            }
        }

        btnCancel.setOnClickListener {
            removeSelectionOverlay()
        }

        windowManager.addView(selectionView, params)
    }

    private fun removeSelectionOverlay() {
        selectionView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
            selectionView = null
        }
    }

    // ─── Process selected area ───────────────────────────────────────────────

    private fun processSelectedRegion(rect: RectF) {
        // Show loading card immediately
        showResultCard(null)

        val accessibilityService = CalorieAccessibilityService.instance
        if (accessibilityService == null) {
            showResultCard(
                NutritionResult(
                    foodName = "",
                    calories = 0,
                    protein = 0f, carbs = 0f, fat = 0f, sugar = 0f,
                    isFound = false,
                    errorMessage = "Accessibility Service ไม่ได้เปิดใช้งาน"
                )
            )
            return
        }

        val extractedText = accessibilityService.getTextInRect(rect)

        if (extractedText.isBlank()) {
            showResultCard(
                NutritionResult(
                    foodName = "",
                    calories = 0,
                    protein = 0f, carbs = 0f, fat = 0f, sugar = 0f,
                    isFound = false,
                    errorMessage = "ไม่พบข้อความในบริเวณที่เลือก"
                )
            )
            return
        }

        if (apiClient == null) {
            showResultCard(
                NutritionResult(
                    foodName = extractedText,
                    calories = 0,
                    protein = 0f, carbs = 0f, fat = 0f, sugar = 0f,
                    isFound = false,
                    errorMessage = "ไม่พบ API Key กรุณาตั้งค่าก่อน"
                )
            )
            return
        }

        apiClient!!.analyzeFood(extractedText) { result ->
            mainHandler.post {
                showResultCard(result)
            }
        }
    }

    // ─── Result Card ─────────────────────────────────────────────────────────

    @SuppressLint("InflateParams")
    private fun showResultCard(result: NutritionResult?) {
        removeResultCard()

        val inflater = LayoutInflater.from(this)
        resultView = inflater.inflate(R.layout.layout_result_card, null)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = 100
        }

        val progressBar = resultView!!.findViewById<ProgressBar>(R.id.progressBar)
        val resultContent = resultView!!.findViewById<LinearLayout>(R.id.resultContent)
        val errorContent = resultView!!.findViewById<LinearLayout>(R.id.errorContent)
        val tvFoodName = resultView!!.findViewById<TextView>(R.id.tvFoodName)
        val tvCalories = resultView!!.findViewById<TextView>(R.id.tvCalories)
        val tvProtein = resultView!!.findViewById<TextView>(R.id.tvProtein)
        val tvCarbs = resultView!!.findViewById<TextView>(R.id.tvCarbs)
        val tvFat = resultView!!.findViewById<TextView>(R.id.tvFat)
        val tvSugar = resultView!!.findViewById<TextView>(R.id.tvSugar)
        val tvError = resultView!!.findViewById<TextView>(R.id.tvError)
        val tvErrorDetail = resultView!!.findViewById<TextView>(R.id.tvErrorDetail)
        val btnClose = resultView!!.findViewById<TextView>(R.id.btnCloseResult)

        btnClose.setOnClickListener {
            removeResultCard()
        }

        if (result == null) {
            // Loading state
            progressBar.visibility = View.VISIBLE
            resultContent.visibility = View.GONE
            errorContent.visibility = View.GONE
            tvFoodName.text = "กำลังวิเคราะห์..."
        } else if (result.isFound) {
            progressBar.visibility = View.GONE
            resultContent.visibility = View.VISIBLE
            errorContent.visibility = View.GONE
            tvFoodName.text = result.foodName
            tvCalories.text = result.calories.toString()
            tvProtein.text = "%.1fg".format(result.protein)
            tvCarbs.text = "%.1fg".format(result.carbs)
            tvFat.text = "%.1fg".format(result.fat)
            tvSugar.text = "%.1fg".format(result.sugar)
        } else {
            progressBar.visibility = View.GONE
            resultContent.visibility = View.GONE
            errorContent.visibility = View.VISIBLE
            tvError.text = "ไม่สามารถคำนวณแคลได้"
            tvErrorDetail.text = result.errorMessage.ifEmpty { "ข้อความไม่สามารถระบุอาหารได้" }
        }

        // Make card draggable too
        makeViewDraggable(resultView!!, params)

        windowManager.addView(resultView, params)
    }

    private fun removeResultCard() {
        resultView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
            resultView = null
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun makeViewDraggable(view: View, params: WindowManager.LayoutParams) {
        var initX = 0; var initY = 0; var touchX = 0f; var touchY = 0f; var dragging = false
        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { initX = params.x; initY = params.y; touchX = event.rawX; touchY = event.rawY; dragging = false; false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - touchX; val dy = event.rawY - touchY
                    if (abs(dx) > 8 || abs(dy) > 8) dragging = true
                    if (dragging) { params.x = (initX + dx).toInt(); params.y = (initY + dy).toInt(); try { windowManager.updateViewLayout(view, params) } catch (_: Exception) {} }
                    dragging
                }
                else -> false
            }
        }
    }

    // ─── Notification ────────────────────────────────────────────────────────

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Calorie Lens กำลังทำงาน 🍽️")
            .setContentText("แตะปุ่มลอยบนหน้าจอเพื่อคำนวณแคลลอรี")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
