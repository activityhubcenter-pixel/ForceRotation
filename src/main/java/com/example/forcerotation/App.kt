package com.example.forcerotation

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var statusText: TextView
    private lateinit var permButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#121212"))
            isFillViewport = true
        }

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 64, 48, 64)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val title = TextView(this).apply {
            text = "Force Rotation"
            textSize = 26f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
        }

        val subtitle = TextView(this).apply {
            text = "บังคับหมุนหน้าจอ แนวตั้ง ↔ แนวนอน ทับทุกแอป"
            textSize = 14f
            setTextColor(Color.parseColor("#B0B0B0"))
            setPadding(0, 8, 0, 36)
        }

        statusText = TextView(this).apply {
            textSize = 14f
            setPadding(0, 0, 0, 12)
        }

        permButton = makeButton("1. อนุญาตสิทธิ์ 'แสดงทับแอปอื่น'", "#E65100") {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        }

        val btnTile = makeButton("เพิ่มปุ่มลัดลง Quick Settings", "#00838F") {
            addQuickSettingsTile()
        }

        val btnLandscape = makeButton("บังคับแนวนอน (Landscape)", "#2E7D32") {
            applyMode(RotationService.ACTION_LANDSCAPE)
        }

        val btnSensorLand = makeButton("แนวนอนหมุน 2 ด้าน (Sensor)", "#00695C") {
            applyMode(RotationService.ACTION_SENSOR_LANDSCAPE)
        }

        val btnPortrait = makeButton("บังคับแนวตั้ง (Portrait)", "#6A1B9A") {
            applyMode(RotationService.ACTION_PORTRAIT)
        }

        val btnAuto = makeButton("หมุนอิสระตามเซ็นเซอร์ (Full Auto)", "#1565C0") {
            applyMode(RotationService.ACTION_AUTO)
        }

        val btnStop = makeButton("ปิดการบังคับ / คืนค่าปกติ", "#424242") {
            stopService(Intent(this, RotationService::class.java))
            Toast.makeText(this, "คืนค่าการหมุนหน้าจอปกติแล้ว", Toast.LENGTH_SHORT).show()
        }

        box.addView(title)
        box.addView(subtitle)
        box.addView(statusText)
        box.addView(permButton)
        box.addView(btnTile)
        box.addView(btnLandscape)
        box.addView(btnSensorLand)
        box.addView(btnPortrait)
        box.addView(btnAuto)
        box.addView(btnStop)

        scroll.addView(box)
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        val granted = Settings.canDrawOverlays(this)
        statusText.text = if (granted) {
            "สถานะสิทธิ์: พร้อมใช้งาน"
        } else {
            "สถานะสิทธิ์: ต้องอนุญาต 'แสดงทับแอปอื่น' ก่อนใช้งาน"
        }
        statusText.setTextColor(Color.parseColor(if (granted) "#81C784" else "#FFB74D"))
        permButton.visibility = if (granted) View.GONE else View.VISIBLE
    }

    private fun applyMode(actionCmd: String) {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "กรุณาอนุญาตสิทธิ์ 'แสดงทับแอปอื่น' ก่อน", Toast.LENGTH_LONG).show()
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
            return
        }
        startForegroundService(Intent(this, RotationService::class.java).apply { action = actionCmd })
    }

    private fun addQuickSettingsTile() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sbm = getSystemService(StatusBarManager::class.java)
            sbm?.requestAddTileService(
                ComponentName(this, RotationTileService::class.java),
                "หมุนจอ ตั้ง/นอน",
                Icon.createWithResource(this, android.R.drawable.ic_menu_rotate),
                mainExecutor
            ) { code ->
                if (code == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                    code == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED
                ) {
                    Toast.makeText(this, "เพิ่มปุ่มลัดเรียบร้อยแล้ว", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            Toast.makeText(
                this,
                "ลากแถบตั้งค่าด่วนด้านบนลงมา กดปุ่มแก้ไข (ดินสอ) แล้วลาก 'หมุนจอ ตั้ง/นอน' ขึ้นมาใช้งานได้เลย",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun makeButton(label: String, hexColor: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 15f
            setTextColor(Color.WHITE)
            isAllCaps = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor(hexColor))
                cornerRadius = 24f
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 14, 0, 14) }
            setPadding(32, 34, 32, 34)
            setOnClickListener { onClick() }
        }
    }
}

class RotationService : Service() {

    companion object {
        const val ACTION_PORTRAIT = "com.example.forcerotation.PORTRAIT"
        const val ACTION_LANDSCAPE = "com.example.forcerotation.LANDSCAPE"
        const val ACTION_SENSOR_LANDSCAPE = "com.example.forcerotation.SENSOR_LANDSCAPE"
        const val ACTION_AUTO = "com.example.forcerotation.AUTO"
        const val ACTION_STOP = "com.example.forcerotation.STOP"

        @Volatile
        var currentAction: String = ACTION_STOP

        private const val CHANNEL_ID = "rotation_control_channel"
        private const val NOTIFICATION_ID = 1001
    }

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "ควบคุมการหมุนหน้าจอ",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_LANDSCAPE

        if (action == ACTION_STOP || !Settings.canDrawOverlays(this)) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        currentAction = action
        val (modeLabel, orientation) = when (action) {
            ACTION_PORTRAIT -> "แนวตั้ง (Portrait)" to ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            ACTION_SENSOR_LANDSCAPE -> "แนวนอน 2 ด้าน" to ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            ACTION_AUTO -> "หมุนอิสระ (Full Auto)" to ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            else -> "แนวนอน (Landscape)" to ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        }

        val notification = buildNotification(modeLabel)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        applyOrientation(orientation)
        TileService.requestListeningState(this, ComponentName(this, RotationTileService::class.java))
        return START_STICKY
    }

    private fun applyOrientation(orientation: Int) {
        val wm = windowManager ?: return
        if (overlayView == null) {
            overlayView = View(this).apply { setBackgroundColor(Color.TRANSPARENT) }
            layoutParams = WindowManager.LayoutParams(
                1,
                1,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                screenOrientation = orientation
            }
            wm.addView(overlayView, layoutParams)
        } else {
            layoutParams?.let {
                it.screenOrientation = orientation
                wm.updateViewLayout(overlayView, it)
            }
        }
    }

    private fun buildNotification(modeText: String): Notification {
        fun serviceAction(code: Int, title: String, act: String): Notification.Action {
            val pi = PendingIntent.getService(
                this,
                code,
                Intent(this, RotationService::class.java).apply { action = act },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            return Notification.Action.Builder(
                Icon.createWithResource(this, 0),
                title,
                pi
            ).build()
        }

        val openPi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_rotate)
            .setContentTitle("Force Rotation: $modeText")
            .setContentText("แตะปุ่มด้านล่างเพื่อสลับแนวตั้ง/แนวนอน")
            .setContentIntent(openPi)
            .setOngoing(true)
            .addAction(serviceAction(1, "แนวตั้ง", ACTION_PORTRAIT))
            .addAction(serviceAction(2, "แนวนอน", ACTION_LANDSCAPE))
            .addAction(serviceAction(3, "ปิด", ACTION_STOP))
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        currentAction = ACTION_STOP
        try {
            overlayView?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {
        }
        overlayView = null
        TileService.requestListeningState(this, ComponentName(this, RotationTileService::class.java))
    }
}

class RotationTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileUI()
    }

    override fun onClick() {
        super.onClick()
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "กรุณาอนุญาตสิทธิ์ 'แสดงทับแอปอื่น' ก่อน", Toast.LENGTH_LONG).show()
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pi = PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pi)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
            return
        }

        // กดวนสลับโหมด: ปิด -> แนวนอน -> แนวตั้ง -> ปิด
        when (RotationService.currentAction) {
            RotationService.ACTION_STOP -> {
                RotationService.currentAction = RotationService.ACTION_LANDSCAPE
                startForegroundService(
                    Intent(this, RotationService::class.java).apply {
                        action = RotationService.ACTION_LANDSCAPE
                    }
                )
            }
            RotationService.ACTION_LANDSCAPE,
            RotationService.ACTION_SENSOR_LANDSCAPE,
            RotationService.ACTION_AUTO -> {
                RotationService.currentAction = RotationService.ACTION_PORTRAIT
                startForegroundService(
                    Intent(this, RotationService::class.java).apply {
                        action = RotationService.ACTION_PORTRAIT
                    }
                )
            }
            else -> {
                RotationService.currentAction = RotationService.ACTION_STOP
                stopService(Intent(this, RotationService::class.java))
            }
        }
        syncTileUI()
    }

    private fun syncTileUI() {
        val tile = qsTile ?: return
        when (RotationService.currentAction) {
            RotationService.ACTION_LANDSCAPE,
            RotationService.ACTION_SENSOR_LANDSCAPE -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = "หมุนจอ: แนวนอน"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = "แตะเพื่อสลับแนวตั้ง"
            }
            RotationService.ACTION_PORTRAIT -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = "หมุนจอ: แนวตั้ง"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = "แตะเพื่อปิด"
            }
            RotationService.ACTION_AUTO -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = "หมุนจอ: อิสระ"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = "แตะเพื่อสลับแนวตั้ง"
            }
            else -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "หมุนจอ ตั้ง/นอน"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = "ปิดอยู่"
            }
        }
        tile.updateTile()
    }
}
