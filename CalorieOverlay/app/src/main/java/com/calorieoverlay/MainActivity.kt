package com.calorieoverlay

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.calorieoverlay.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        loadSavedApiKey()
        setupClickListeners()
        updateServiceButton()
    }

    override fun onResume() {
        super.onResume()
        updateServiceButton()
    }

    private fun loadSavedApiKey() {
        val prefs = getSharedPreferences("calorie_prefs", Context.MODE_PRIVATE)
        val savedKey = prefs.getString("api_key", "") ?: ""
        if (savedKey.isNotEmpty()) {
            binding.etApiKey.setText(savedKey)
        }
    }

    private fun setupClickListeners() {
        binding.btnSaveKey.setOnClickListener {
            val apiKey = binding.etApiKey.text?.toString()?.trim() ?: ""
            if (apiKey.isEmpty()) {
                Toast.makeText(this, "กรุณาใส่ API Key", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val prefs = getSharedPreferences("calorie_prefs", Context.MODE_PRIVATE)
            prefs.edit().putString("api_key", apiKey).apply()
            Toast.makeText(this, "✅ บันทึก API Key แล้ว", Toast.LENGTH_SHORT).show()
        }

        binding.btnGrantOverlay.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                Toast.makeText(this, "✅ มีสิทธิ์ Overlay แล้ว", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnGrantAccessibility.setOnClickListener {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivity(intent)
            Toast.makeText(this, "กรุณาเปิดใช้ 'Calorie Lens Overlay' ใน Accessibility", Toast.LENGTH_LONG).show()
        }

        binding.btnToggleService.setOnClickListener {
            if (!checkPermissions()) return@setOnClickListener

            val prefs = getSharedPreferences("calorie_prefs", Context.MODE_PRIVATE)
            val apiKey = prefs.getString("api_key", "") ?: ""
            if (apiKey.isEmpty()) {
                Toast.makeText(this, "กรุณาใส่ API Key ก่อน", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (OverlayService.isRunning) {
                stopService(Intent(this, OverlayService::class.java))
                updateServiceButton(false)
            } else {
                val serviceIntent = Intent(this, OverlayService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
                updateServiceButton(true)
                Toast.makeText(this, "🍽️ Overlay เปิดแล้ว! ดูปุ่มลอยบนหน้าจอ", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun checkPermissions(): Boolean {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "กรุณาอนุญาต Overlay ก่อน", Toast.LENGTH_SHORT).show()
            return false
        }
        return true
    }

    private fun updateServiceButton(running: Boolean = OverlayService.isRunning) {
        if (running) {
            binding.btnToggleService.text = getString(R.string.stop_service)
            binding.btnToggleService.setIconResource(android.R.drawable.ic_media_pause)
        } else {
            binding.btnToggleService.text = getString(R.string.start_service)
            binding.btnToggleService.setIconResource(android.R.drawable.ic_media_play)
        }
    }
}
