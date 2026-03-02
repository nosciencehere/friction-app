package com.friction.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvStats: TextView
    private lateinit var tvNextWait: TextView
    private lateinit var btnToggle: Button
    private lateinit var prefs: FrictionPrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvStatus)
        tvStats = findViewById(R.id.tvStats)
        tvNextWait = findViewById(R.id.tvNextWait)
        btnToggle = findViewById(R.id.btnToggle)
        prefs = FrictionPrefs(this)

        btnToggle.setOnClickListener {
            if (prefs.serviceEnabled) {
                stopFrictionService()
            } else {
                checkPermissionsAndStart()
            }
            updateUI()
        }

        requestNotificationPermission()
    }

    override fun onResume() {
        super.onResume()
        updateUI()
    }

    private fun updateUI() {
        val enabled = prefs.serviceEnabled
        val count = prefs.unlockCount
        val nextWait = prefs.currentWaitSeconds()

        tvStatus.text = if (enabled) "ACTIVE" else "INACTIVE"
        tvStatus.setTextColor(
            ContextCompat.getColor(
                this,
                if (enabled) android.R.color.holo_green_dark else android.R.color.holo_red_dark
            )
        )

        tvStats.text = "Unlocks today: $count"
        tvNextWait.text = "Next unlock wait: ${nextWait}s"

        btnToggle.text = if (enabled) "Disable Friction" else "Enable Friction"
    }

    private fun checkPermissionsAndStart() {
        // Check overlay permission
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivityForResult(intent, REQUEST_OVERLAY)
            return
        }

        startFrictionService()
    }

    private fun startFrictionService() {
        prefs.serviceEnabled = true
        val intent = Intent(this, FrictionService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    private fun stopFrictionService() {
        prefs.serviceEnabled = false
        stopService(Intent(this, FrictionService::class.java))
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    REQUEST_NOTIFICATION
                )
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_OVERLAY) {
            if (Settings.canDrawOverlays(this)) {
                startFrictionService()
                updateUI()
            }
        }
    }

    companion object {
        private const val REQUEST_OVERLAY = 100
        private const val REQUEST_NOTIFICATION = 101
    }
}
