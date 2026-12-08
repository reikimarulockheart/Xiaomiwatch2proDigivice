package com.example.digivicewear

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.wear.compose.material.Text
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.random.Random
import androidx.compose.ui.graphics.drawscope.drawRect


val LcdBg = Color(0xFF9BBC0F)
val LcdDark = Color(0xFF0F380F)
val LcdMid = Color(0xFF306230)
val BezelBlue = Color(0xFF1E3A8A)

enum class DigimonStage(val title: String, val reqSteps: Int, val reqDp: Int, val basePower: Int) {
    DIGITAMA("DIGITAMA", 0, 0, 5),

    // 1. Jalur Renamon
    
REKIMON("REKIMON", 50, 5, 15),
RENAMON("RENAMON", 300, 15, 35),
KYUBIMON("KYUBIMON", 1000, 30, 65),
TAOMON("TAOMON", 1800, 42, 82),
SAKUYAMON("SAKUYAMON", 2500, 50, 100),

    // 2. Jalur Malaikat (Angemon, Angewomon, Lucemon)
    ANGEMON("ANGEMON", 200, 12, 38),
    ANGEWOMON("ANGEWOMON", 900, 28, 75),
    LUCEMON("LUCEMON", 1600, 40, 88),

    // 3. Jalur Lopmon, Impmon, Lilithmon
    LOPMON("LOPMON", 100, 8, 20),
    IMPMON("IMPMON", 350, 16, 36),
    LILITHMON("LILITHMON", 1800, 45, 95),
   
    BEELZEMON("BEELZEMON", 2200, 48, 98)
}

fun triggerVibrate(context: Context, isEvolution: Boolean = false) {
    val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        manager.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    vibrator?.let {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = if (isEvolution) {
                VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 120, 80, 260), -1)
            } else {
                VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            it.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            if (isEvolution) it.vibrate(longArrayOf(0, 120, 80, 120, 80, 260), -1)
            else it.vibrate(45)
        }
    }
}

class MainActivity : ComponentActivity() {
    private val requestPermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val neededPermissions = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(Manifest.permission.ACTIVITY_RECOGNITION)
            }
            add(Manifest.permission.BODY_SENSORS)
        }.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (neededPermissions.isNotEmpty()) {
            requestPermissionsLauncher.launch(neededPermissions.toTypedArray())
        }

        setContent {
            DigiviceWatchApp()
        }
    }
}

@Composable
fun DigiviceWatchApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("digivice_save", Context.MODE_PRIVATE) }

    var steps by remember { mutableIntStateOf(prefs.getInt("steps", 0)) }
    var dp by remember { mutableIntStateOf(prefs.getInt("dp", 10)) }
    var hunger by remember { mutableIntStateOf(prefs.getInt("hunger", 3)) }
    // 0 = FOX (Renamon line), 1 = ANG (Angemon, Angewomon, Lucemon), 2 = DRK (Lopmon, Impmon, Lilithmon)
    var pathType by remember { mutableIntStateOf(prefs.getInt("pathType", 0)) }
    var stageIndex by remember { mutableIntStateOf(prefs.getInt("stage", 0)) }
    var heartRate by remember { mutableIntStateOf(0) }
    var statusMsg by remember { mutableStateOf("READY") }
    var animFrame by remember { mutableIntStateOf(0) }
    var isFirstLoad by remember { mutableStateOf(true) }

    val activeLine = remember(pathType) {
        when (pathType) {
            1 -> listOf(
                DigimonStage.DIGITAMA,
                DigimonStage.ANGEMON,
                DigimonStage.ANGEWOMON,
                DigimonStage.LUCEMON
            )
            2 -> listOf(
                DigimonStage.DIGITAMA,
                DigimonStage.LOPMON,
                DigimonStage.IMPMON,
                DigimonStage.LILITHMON
            )
            else -> listOf(
                else -> listOf(
    DigimonStage.DIGITAMA,
    DigimonStage.REKIMON,
    DigimonStage.RENAMON,
    DigimonStage.KYUBIMON,
    DigimonStage.TAOMON,
    DigimonStage.SAKUYAMON
)

            )
            2 -> listOf(
    DigimonStage.DIGITAMA,
    DigimonStage.IMPMON,
    DigimonStage.BAALMON,
    DigimonStage.BEELZEMON
)

        }
    }

    val safeIndex = stageIndex.coerceIn(0, activeLine.lastIndex)
    val currentStage = activeLine[safeIndex]

    LaunchedEffect(steps, dp, hunger, safeIndex, pathType) {
        prefs.edit()
            .putInt("steps", steps)
            .putInt("dp", dp)
            .putInt("hunger", hunger)
            .putInt("stage", safeIndex)
            .putInt("pathType", pathType)
            .apply()

        if (safeIndex < activeLine.lastIndex) {
            val nextStage = activeLine[safeIndex + 1]
            if (steps >= nextStage.reqSteps && dp >= nextStage.reqDp) {
                stageIndex = safeIndex + 1
                statusMsg = "DIGIVOLVED!"
                if (!isFirstLoad) {
                    triggerVibrate(context, isEvolution = true)
                }
            }
        }
        isFirstLoad = false
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(600)
            animFrame = 1 - animFrame
        }
    }

    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val stepSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        val hrSensor = sensorManager.getDefaultSensor(Sensor.TYPE_HEART_RATE)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                when (event?.sensor?.type) {
                    Sensor.TYPE_STEP_DETECTOR -> steps += event.values.size
                    Sensor.TYPE_HEART_RATE -> {
                        val bpm = event.values.firstOrNull()?.roundToInt() ?: 0
                        if (bpm > 0) heartRate = bpm
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        stepSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        hrSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }

        onDispose { sensorManager.unregisterListener(listener) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BezelBlue)
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(LcdBg)
                .border(4.dp, LcdDark, CircleShape)
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = currentStage.title,
                        color = LcdDark,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(LcdMid)
                            .clickable {
                                triggerVibrate(context)
                                pathType = (pathType + 1) % 3
                                stageIndex = 0
                                statusMsg = when (pathType) {
                                    1 -> "ANGEL PATH"
                                    2 -> "DARK PATH"
                                    else -> "FOX PATH"
                                }
                            }
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = when (pathType) {
                                1 -> "ANG"
                                2 -> "DRK"
                                else -> "FOX"
                            },
                            color = LcdBg,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                Text(
                    text = "S:$steps DP:$dp",
                    color = LcdMid,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = if (heartRate > 0) "HR:${heartRate}BPM" else "HR:--BPM",
                    color = LcdDark,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            DigimonPixelSprite(
                stage = currentStage,
                frame = animFrame,
                modifier = Modifier.size(60.dp)
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = statusMsg,
                    color = LcdDark,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LcdButton(label = "FEED") {
                        triggerVibrate(context)
                        if (hunger < 4) {
                            hunger++
                            statusMsg = "YUM! H:$hunger/4"
                        } else {
                            statusMsg = "FULL!"
                        }
                    }

                    LcdButton(label = "TRAIN") {
                        triggerVibrate(context)
                        if (hunger > 0) {
                            hunger--
                            val hrBonus = if (heartRate >= 100) 2 else 0
                            val gainedDp = 2 + hrBonus
                            dp += gainedDp
                            steps += 15
                            statusMsg = "+$gainedDp DP!"
                        } else {
                            statusMsg = "HUNGRY!"
                        }
                    }

                    LcdButton(label = "ATK") {
                        triggerVibrate(context)
                        if (hunger > 0) {
                            hunger--
                            val hrMultiplier = if (heartRate > 0) (heartRate / 70f).coerceIn(1f, 1.8f) else 1f
                            val atkPower = (currentStage.basePower * hrMultiplier).roundToInt()
                            val enemyPower = Random.nextInt(10, (currentStage.basePower + 20).coerceAtLeast(20))
                            if (atkPower >= enemyPower) {
                                dp += 3
                                statusMsg = "WIN $atkPower>$enemyPower +3DP"
                            } else {
                                statusMsg = "LOSE $atkPower<$enemyPower"
                            }
                        } else {
                            statusMsg = "NEED FOOD!"
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LcdButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(LcdDark)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = LcdBg,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
fun DigimonPixelSprite(stage: DigimonStage, frame: Int, modifier: Modifier = Modifier) {
    val grid = remember(stage, frame) {
        when (stage) {
            DigimonStage.DIGITAMA -> listOf(
                "00111100",
                "01000010",
                "10100101",
                "10011001",
                "10100101",
                "10000001",
                "01000010",
                "00111100"
            )
            DigimonStage.REKIMON -> listOf(
                "01000010",
                "11100111",
                "01111110",
                "11011011",
                "11111111",
                "01111110",
                if (frame == 0) "01000010" else "00100100",
                "00000000"
            )
            DigimonStage.RENAMON -> listOf(
                "11000011",
                "11100111",
                "01111110",
                "01011010",
                "00111100",
                "01111110",
                "01011010",
                if (frame == 0) "10000001" else "01000010"
            )
            DigimonStage.KYUBIMON -> listOf(
                "10100101",
                "11111111",
                "01011010",
                "11111111",
                "10111101",
                "11111111",
                if (frame == 0) "10100101" else "01011010",
                "00000000"
            (
            DigimonStage.TAOMON -> listOf(
                "00111100",
                "11111111",
                "01011010",
                "11111111",
                "01111110",
                "10111101",
                "00111100",
    if (frame == 0) "01000010" else "00100100"


            )
            DigimonStage.SAKUYAMON -> listOf(
                "01111110",
                "10111101",
                "01011010",
                "01111110",
                "11111111",
                "10111101",
                "00111100",
                if (frame == 0) "01000010" else "00100100"
            )
            DigimonStage.ANGEMON -> listOf(
                "00111100",
                "11111111",
                "11011011",
                "11111111",
                "01111110",
                "00111100",
                if (frame == 0) "01000010" else "00100100",
                "01000010"
            )
            DigimonStage.ANGEWOMON -> listOf(
                "00111100",
                "11011011",
                "11111111",
                "01111110",
                "11111111",
                "00111100",
                if (frame == 0) "01000010" else "00100100",
                "00000000"
            )
            DigimonStage.LUCEMON -> listOf(
                "00111100",
                "11011011",
                "01111110",
                "11111111",
                "01111110",
                "00111100",
                if (frame == 0) "01000010" else "00100100",
                "10000001"
            )
            DigimonStage.LOPMON -> listOf(
                "01000010",
                "11100111",
                "01111110",
                "11011011",
                "01111110",
                "00111100",
                if (frame == 0) "01000010" else "00100100",
                "00000000"
            )
            DigimonStage.IMPMON -> listOf(
                "10011001",
                "01111110",
                "11011011",
                "01111110",
                "10111101",
                "01111110",
                if (frame == 0) "01000010" else "00100100",
                "01000010"
            )
            DigimonStage.WIZARDMON -> listOf(
                "00111100",
                "01111110",
                "11111111",
                "10111101",
                "01111110",
                "11111111",
                if (frame == 0) "01000010" else "00100100",
                "00000000"
            )
            DigimonStage.BAALMON -> listOf(
                "10011001",
                "01111110",
                "11111111",
                "01011010",
                "11111111",
                "01111110",
                "10111101",
                if (frame == 0) "01000010" else "00100100"
            )
            DigimonStage.BEELZEMON -> listOf(
                "11011011",
                "01111110",
                "11111111",
                "01111110",
                "11111111",
                "10111101",
                "01111110",
                if (frame == 0) "10000001" else "01000010"
            DigimonStage.LILITHMON -> listOf(
                "11011011",
                "01111110",
                "11011011",
                "01111110",
                "11111111",
                "01111110",
                "00111100",
                if (frame == 0) "01000010" else "00100100"
            )
        }
    }

    Canvas(modifier = modifier) {
        val cellSize = size.width / 8f
        val yOffset = if (frame == 1) -cellSize * 0.3f else 0f

        for (row in 0 until 8) {
            for (col in 0 until 8) {
                if (grid[row][col] == '1') {
                    drawRect(
                        color = LcdDark,
                        topLeft = Offset(col * cellSize, row * cellSize + yOffset),
                        size = Size(cellSize * 0.92f, cellSize * 0.92f)
                    )
                }
            }
        }
    }
}
