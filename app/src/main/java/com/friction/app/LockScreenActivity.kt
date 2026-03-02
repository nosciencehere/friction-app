package com.friction.app

import android.os.Bundle
import android.os.CountDownTimer
import android.view.WindowManager
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class LockScreenActivity : AppCompatActivity() {

    private lateinit var tvTimer: TextView
    private lateinit var tvMessage: TextView
    private lateinit var tvUnlockCount: TextView
    private lateinit var progressBar: ProgressBar
    private var countDownTimer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Make the activity appear over the lock screen and keep screen on
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )

        setContentView(R.layout.activity_lock_screen)

        tvTimer = findViewById(R.id.tvTimer)
        tvMessage = findViewById(R.id.tvMessage)
        tvUnlockCount = findViewById(R.id.tvUnlockCount)
        progressBar = findViewById(R.id.progressBar)

        startCountdown()
    }

    private fun startCountdown() {
        val prefs = FrictionPrefs(this)
        val waitSeconds = prefs.currentWaitSeconds()
        val unlockNumber = prefs.unlockCount + 1

        tvUnlockCount.text = "Unlock #$unlockNumber today"
        tvMessage.text = "Take a breath. Do you really need your phone?"

        progressBar.max = waitSeconds * 1000
        progressBar.progress = waitSeconds * 1000

        countDownTimer = object : CountDownTimer(waitSeconds * 1000L, 50) {

            override fun onTick(millisUntilFinished: Long) {
                val secondsLeft = (millisUntilFinished / 1000) + 1
                tvTimer.text = "$secondsLeft"
                progressBar.progress = millisUntilFinished.toInt()
            }

            override fun onFinish() {
                prefs.recordUnlock()
                tvTimer.text = "0"
                progressBar.progress = 0
                finish()
            }
        }.start()
    }

    override fun onBackPressed() {
        // Block back button — user must wait
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
    }
}
