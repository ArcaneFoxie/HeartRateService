package com.example.hrb.sensor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.hrb.R
import com.example.hrb.presentation.MainActivity
import android.util.Log
import java.io.BufferedOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class HeartRateService : Service(), SensorEventListener {

	companion object {
		const val NOTIFICATION_CHANNEL_ID = "hrb_heart_rate"
		const val NOTIFICATION_ID = 1001
		const val EXTRA_SERVER_URL = "extra_server_url"
		const val DEFAULT_SERVER_URL = "http://192.168.1.118:5341/update"
	}

    private lateinit var sensorManager: SensorManager
    private var heartRateSensor: Sensor? = null
    private val networkExecutor = Executors.newSingleThreadExecutor()
    private var isRegistered: Boolean = false

	override fun onCreate() {
		super.onCreate()
		sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
		heartRateSensor = sensorManager.getDefaultSensor(Sensor.TYPE_HEART_RATE)
		createNotificationChannel()
	}

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification())
        // Send an initial POST to indicate service started
        postHeartRate(-1f, System.currentTimeMillis())
        // Register sensor listener with a reasonable delay
        if (!isRegistered) {
            heartRateSensor?.let {
                try {
                    isRegistered = sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
                } catch (_: SecurityException) {
                    // Missing BODY_SENSORS permission, keep service alive and wait until permission is granted
                }
            }
        }
        // If no heart rate sensor, keep foreground running so the app doesn't appear to close
        // and inform the user via notification text
        if (heartRateSensor == null) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(NOTIFICATION_ID, buildNotification())
        }
        return START_STICKY
    }

    override fun onDestroy() {
        try {
            if (isRegistered) sensorManager.unregisterListener(this)
        } catch (_: Exception) { }
        networkExecutor.shutdownNow()
        super.onDestroy()
    }

	override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification {
		val openIntent = Intent(this, MainActivity::class.java)
		val pending = PendingIntent.getActivity(
			this,
			0,
			openIntent,
			if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
		)
		val urlConfigured = getSharedPreferences("hrb_prefs", Context.MODE_PRIVATE)
			.getString("server_url", DEFAULT_SERVER_URL)
		val statusText = if (urlConfigured.isNullOrBlank()) "Waiting for server URL" else "Measuring heart rate"
		return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
			.setSmallIcon(R.drawable.ic_launcher_foreground)
			.setContentTitle(getString(R.string.app_name))
            .setContentText(statusText)
			.setContentIntent(pending)
			.setOngoing(true)
			.build()
	}

	private fun createNotificationChannel() {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
			val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
			val channel = NotificationChannel(
				NOTIFICATION_CHANNEL_ID,
				"Heart Rate",
				NotificationManager.IMPORTANCE_LOW
			)
			manager.createNotificationChannel(channel)
		}
	}

	override fun onSensorChanged(event: SensorEvent?) {
		if (event?.sensor?.type != Sensor.TYPE_HEART_RATE) return
		val bpm = event.values.firstOrNull() ?: return
		val timestampMs = System.currentTimeMillis()
		postHeartRate(bpm, timestampMs)
	}

	override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) { /* no-op */ }

	private fun postHeartRate(bpm: Float, timestampMs: Long) {
		val serverUrl = getSharedPreferences("hrb_prefs", Context.MODE_PRIVATE)
			.getString("server_url", DEFAULT_SERVER_URL) ?: DEFAULT_SERVER_URL
		networkExecutor.execute {
			try {
				val url = URL(serverUrl)
				val conn = (url.openConnection() as HttpURLConnection).apply {
					requestMethod = "POST"
					setRequestProperty("Content-Type", "application/json")
					doOutput = true
					connectTimeout = 10000
					readTimeout = 10000
				}
                val payload = "{" +
                    "\"bpm\":$bpm," +
                    "\"timestamp\":$timestampMs" +
                    "}"
				BufferedOutputStream(conn.outputStream).use { out ->
					out.write(payload.toByteArray(Charsets.UTF_8))
					out.flush()
				}
                val code = conn.responseCode
                val stream: InputStream? = if (code in 200..299) conn.inputStream else conn.errorStream
                val body = stream?.use { String(it.readBytes()) }
                if (code !in 200..299) {
                    Log.w("HeartRateService", "POST failed: code=$code body=$body")
                }
				conn.disconnect()
            } catch (e: Exception) {
                Log.w("HeartRateService", "POST exception: ${e.message}")
			}
		}
	}
}


