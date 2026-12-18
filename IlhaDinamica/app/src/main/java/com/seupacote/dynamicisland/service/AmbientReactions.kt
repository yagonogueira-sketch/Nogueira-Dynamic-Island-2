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
import androidx.core.content.ContextCompat
import com.seupacote.dynamicisland.data.AnimKind
import com.seupacote.dynamicisland.data.Graph
import com.seupacote.dynamicisland.data.IslandStateManager
import java.util.Calendar
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Faz o personagem reagir, de vez em quando, ao que você está fazendo:
 *  - desbloqueou o celular → surpreso (de madrugada → bravo, "vai dormir!")
 *  - ligou o carregador → surpreso
 *  - bateria fraca → bravo
 *  - chacoalhou o celular → bravo (tonto)
 *  - abriu a câmera → surpreso (só com o modo Acessibilidade ativo)
 * Outras reações (muitas mensagens seguidas, toques repetidos) ficam no IslandStateManager e na UI.
 */
class AmbientReactions(private val context: Context) : SensorEventListener {

    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accel: Sensor? = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var sensorOn = false
    private var lastShakeAt = 0L
    private var shakeCount = 0

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_USER_PRESENT -> {
                    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                    if (hour in 0..4) {
                        IslandStateManager.ambient(AnimKind.ANGRY, cooldownMs = 10 * 60_000L)
                    } else if (Random.nextFloat() < 0.4f) {
                        IslandStateManager.ambient(AnimKind.SURPRISED)
                    }
                    updateSensor(true)
                }
                Intent.ACTION_POWER_CONNECTED -> IslandStateManager.ambient(AnimKind.SURPRISED, cooldownMs = 20_000L)
                Intent.ACTION_BATTERY_LOW -> IslandStateManager.ambient(AnimKind.ANGRY, cooldownMs = 0L)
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
        val want = screenOn && accel != null && Graph.settings.state.value.shakeReaction
        if (want && !sensorOn) {
            sensors.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
            sensorOn = true
        } else if (!want && sensorOn) {
            sensors.unregisterListener(this)
            sensorOn = false
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (x, y, z) = Triple(event.values[0], event.values[1], event.values[2])
        val g = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
        if (g < 2.6f) return
        val now = System.currentTimeMillis()
        shakeCount = if (now - lastShakeAt < 800L) shakeCount + 1 else 1
        lastShakeAt = now
        if (shakeCount >= 3) {
            shakeCount = 0
            IslandStateManager.ambient(AnimKind.ANGRY, cooldownMs = 8_000L)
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
