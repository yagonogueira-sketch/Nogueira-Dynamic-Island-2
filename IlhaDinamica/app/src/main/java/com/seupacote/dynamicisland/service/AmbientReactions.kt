package com.seupacote.dynamicisland.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.content.pm.ApplicationInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import androidx.compose.ui.geometry.Offset
import androidx.core.content.ContextCompat
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.AppState
import com.seupacote.dynamicisland.data.FocusMode
import com.seupacote.dynamicisland.data.FocusTimer
import com.seupacote.dynamicisland.data.IslandNotification
import com.seupacote.dynamicisland.data.NotifKind
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandStateManager
import com.seupacote.dynamicisland.data.MoodState
import com.seupacote.dynamicisland.data.MotionState
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Faz os olhos reagirem ao que acontece com o celular:
 *  - inclinou o celular → os olhos olham para o lado inclinado
 *  - chacoalhou → tontos
 *  - ligou o carregador → surpresos; bateria fraca / madrugada → sonolentos
 *  - abriu a câmera → surpresos (com o modo Acessibilidade ativo)
 * Também registra quando o celular se mexe (usado pelo lembrete de bem-estar).
 */
class AmbientReactions(private val context: Context) : SensorEventListener {

    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accel: Sensor? = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var sensorOn = false
    private var lastShakeAt = 0L
    private var shakeCount = 0
    private val gravity = FloatArray(3)
    private var nausea = 0f
    private var lastSickAt = 0L
    private var lastVomitAt = 0L

    // Qualquer app tocando áudio de mídia (WhatsApp, YouTube, Spotify, player do celular...)
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
            // O estado "tocando" só se confirma alguns instantes depois
            mainHandler.removeCallbacks(checkAudio)
            mainHandler.postDelayed(checkAudio, 400L)
        }
    }
    private val checkAudio = Runnable { MoodState.setAudio(runCatching { audio.isMusicActive }.getOrDefault(false)) }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                // Bateria fraca → sonolento
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                    if (level >= 0) com.seupacote.dynamicisland.data.BatteryState.update(level * 100 / scale, charging)
                    val temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
                    if (temp > 0) com.seupacote.dynamicisland.data.BatteryState.tempC = temp / 10f
                    MoodState.setCharging(charging)
                }
                // Ligação tocando (precisa da permissão "Ligações")
                android.telephony.TelephonyManager.ACTION_PHONE_STATE_CHANGED -> {
                    if (!Graph.settings.state.value.callReactions) return
                    when (intent.getStringExtra(android.telephony.TelephonyManager.EXTRA_STATE)) {
                        android.telephony.TelephonyManager.EXTRA_STATE_RINGING ->
                            com.seupacote.dynamicisland.data.CallState.ring("phone", null)
                        else -> com.seupacote.dynamicisland.data.CallState.end("phone")
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                    if (hour in 0..4) IslandStateManager.ambientLater(AnimKind.SLEEPY, delayMs = 2_500L, cooldownMs = 10 * 60_000L)
                    MoodState.sessionStart = System.currentTimeMillis()
                    updateSensor(true)
                }
                Intent.ACTION_POWER_CONNECTED -> {
                    MoodState.setCharging(true)
                    IslandStateManager.ambient(AnimKind.SURPRISED, cooldownMs = 20_000L)
                }
                Intent.ACTION_POWER_DISCONNECTED -> MoodState.setCharging(false)
                android.app.AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED -> com.seupacote.dynamicisland.data.ClockState.refresh(context)
                Intent.ACTION_BATTERY_LOW -> IslandStateManager.ambient(AnimKind.SLEEPY, cooldownMs = 0L)
                Intent.ACTION_SCREEN_ON -> updateSensor(true)
                Intent.ACTION_SCREEN_OFF -> {
                    updateSensor(false)
                    // Bloqueou: o estresse da madrugada passa e o enjoo também
                    MoodState.setStress(0f)
                    nausea = 0f
                    MoodState.setSick(0f)
                }
            }
        }
    }

    fun start() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(android.app.AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(android.telephony.TelephonyManager.ACTION_PHONE_STATE_CHANGED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        updateSensor(pm.isInteractive)
        // Já está carregando?
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        MoodState.setCharging(bm.isCharging)
        runCatching { audio.registerAudioPlaybackCallback(playbackCallback, mainHandler) }
        com.seupacote.dynamicisland.data.ClockState.refresh(context)
        checkAudio.run()
    }

    fun stop() {
        runCatching { context.unregisterReceiver(receiver) }
        runCatching { audio.unregisterAudioPlaybackCallback(playbackCallback) }
        mainHandler.removeCallbacks(checkAudio)
        updateSensor(false)
    }

    /** O acelerômetro só fica ligado com a tela acesa, para economizar bateria. */
    private fun updateSensor(screenOn: Boolean) {
        val s = Graph.settings.state.value
        val want = screenOn && accel != null && (s.eyes.followMotion || s.shakeReaction || s.motionSickness || s.wellbeingEnabled)
        if (want && !sensorOn) {
            sensors.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
            sensorOn = true
        } else if (!want && sensorOn) {
            sensors.unregisterListener(this)
            sensorOn = false
            MotionState.setGaze(Offset.Zero)
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        // Filtro passa-baixa: direção da gravidade (inclinação do celular)
        val a = 0.85f
        gravity[0] = a * gravity[0] + (1 - a) * x
        gravity[1] = a * gravity[1] + (1 - a) * y
        gravity[2] = a * gravity[2] + (1 - a) * z
        MotionState.setGaze(
            Offset(
                (-gravity[0] / 4.5f).coerceIn(-1f, 1f),
                ((gravity[2] - 6.5f) / 4f).coerceIn(-1f, 1f)
            )
        )

        // Movimento de verdade (andar, pegar o celular)
        val g = sqrt(x * x + y * y + z * z)
        if (abs(g - SensorManager.GRAVITY_EARTH) > 1.3f) MotionState.moved()

        // Muito movimento por alguns segundos → enjoado (sobe rápido, passa devagar)
        val settings = Graph.settings.state.value
        if (settings.motionSickness) {
            val jolt = abs(g - SensorManager.GRAVITY_EARTH)
            // balançando já enjoa (sobe rápido com chacoalhão forte)
            nausea = (nausea + when {
                jolt > 8f -> 0.03f
                jolt > 4.5f -> 0.015f
                else -> -0.004f
            }).coerceIn(0f, 1f)
            MoodState.setSick(if (nausea > 0.35f) (nausea - 0.35f) / 0.65f else 0f)
            val now = System.currentTimeMillis()
            if (nausea > 0.75f && now - lastSickAt > 12_000L) {
                lastSickAt = now
                IslandStateManager.react(AnimKind.SICK)
            }
            // Muito enjoado: vomita códigos por 4 s (no máximo a cada 15 s)
            if (nausea > 0.92f && now - lastVomitAt > 15_000L) {
                lastVomitAt = now
                MoodState.setVomiting(true)
                IslandStateManager.react(AnimKind.SICK)
                mainHandler.postDelayed({ MoodState.setVomiting(false) }, 4_000L)
            }
        }

        // Chacoalhar → tonto
        if (!settings.shakeReaction) return
        if (g / SensorManager.GRAVITY_EARTH < 2.6f) return
        val now = System.currentTimeMillis()
        shakeCount = if (now - lastShakeAt < 800L) shakeCount + 1 else 1
        lastShakeAt = now
        if (shakeCount >= 3) {
            shakeCount = 0
            IslandStateManager.ambient(AnimKind.DIZZY, cooldownMs = 8_000L)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        private var lastPackage: String? = null
        private val guardWarned = HashMap<String, Long>()

        /** Apps que costumam distrair durante o foco. */
        private val DISTRACTING = setOf(
            "com.instagram.android", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
            "com.facebook.katana", "com.twitter.android", "com.google.android.youtube",
            "com.kwai.video", "com.reddit.frontpage", "com.netflix.mediaclient", "com.snapchat.android",
            "com.pinterest", "tv.twitch.android.app",
        )

        /**
         * Chamado pelo serviço de Acessibilidade quando outro app vem para a frente.
         * Os olhos reagem e a IA passa a saber em que app você está.
         */
        fun onAppOpened(context: Context, packageName: String?) {
            if (packageName == null || packageName == lastPackage) return
            // Teclado, sistema e a própria ilha não contam
            if (packageName == context.packageName || packageName == "com.android.systemui" ||
                packageName.contains("inputmethod") || packageName.contains("keyboard")
            ) return
            lastPackage = packageName
            MoodState.appSwitched()
            val pm = context.packageManager
            val info = runCatching { pm.getApplicationInfo(packageName, 0) }.getOrNull()
            val label = info?.let { pm.getApplicationLabel(it).toString() } ?: packageName
            AppState.set(packageName, label)

            val s = Graph.settings.state.value
            val focus = FocusTimer.state.value
            when {
                // Proteção do foco: abriu um app que distrai
                s.focusGuard && focus.running && !focus.paused && focus.mode == FocusMode.FOCUS && packageName in DISTRACTING -> {
                    val now = System.currentTimeMillis()
                    if (now - (guardWarned[packageName] ?: 0L) > 120_000L) {
                        guardWarned[packageName] = now
                        IslandStateManager.onNewNotification(
                            IslandNotification(
                                key = "guard:$packageName", packageName = context.packageName, appName = "Foco",
                                title = "Ei, você está no foco! ⏱", text = "Faltam ${focus.label()} • feche o $label",
                                postedAt = now, kind = NotifKind.FOCUS,
                            )
                        )
                        IslandStateManager.react(AnimKind.ANGRY)
                    }
                }
                packageName.contains("camera", ignoreCase = true) ->
                    IslandStateManager.ambient(AnimKind.SURPRISED, cooldownMs = 30_000L)
                info?.category == ApplicationInfo.CATEGORY_GAME ->
                    IslandStateManager.ambient(AnimKind.SURPRISED, cooldownMs = 5 * 60_000L)
            }
        }
    }
}
