package com.seupacote.dynamicisland.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager
import androidx.compose.ui.geometry.Offset
import androidx.core.content.ContextCompat
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandStateManager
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

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_USER_PRESENT -> {
                    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                    if (hour in 0..4) IslandStateManager.ambientLater(AnimKind.SLEEPY, delayMs = 2_500L, cooldownMs = 10 * 60_000L)
                    updateSensor(true)
                }
                Intent.ACTION_POWER_CONNECTED -> IslandStateManager.ambient(AnimKind.SURPRISED, cooldownMs = 20_000L)
                Intent.ACTION_BATTERY_LOW -> IslandStateManager.ambient(AnimKind.SLEEPY, cooldownMs = 0L)
                Intent.ACTION_SCREEN_ON -> updateSensor(true)
                Intent.ACTION_SCREEN_OFF -> updateSensor(false)
            }
        }
    }

    fun start() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        updateSensor(pm.isInteractive)
    }

    fun stop() {
        runCatching { context.unregisterReceiver(receiver) }
        updateSensor(false)
    }

    /** O acelerômetro só fica ligado com a tela acesa, para economizar bateria. */
    private fun updateSensor(screenOn: Boolean) {
        val s = Graph.settings.state.value
        val want = screenOn && accel != null && (s.eyes.followMotion || s.shakeReaction || s.wellbeingEnabled)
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

        // Chacoalhar → tonto
        if (!Graph.settings.state.value.shakeReaction) return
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

        /** Chamado pelo serviço de Acessibilidade quando outro app vem para a frente. */
        fun onAppOpened(packageName: String?) {
            if (packageName == null || packageName == lastPackage) return
            lastPackage = packageName
            if (packageName.contains("camera", ignoreCase = true)) {
                IslandStateManager.ambient(AnimKind.SURPRISED, cooldownMs = 30_000L)
            }
        }
    }
}
