package com.example.ui.stage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DanceStyle
import com.example.data.Emotion
import com.example.data.Viseme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Zero-allocation full-body anime idol animation state.
 * Drives 3 real studio-quality full-body blue anime sprites (idle, mid-stride walk, joyful waving/singing)
 * with bright open royal-blue eyes (zero wink), free stage walking, tap-to-walk, beat-locked dancing,
 * and GPU 2.5D transforms optimized for Unisoc T760.
 */
private class FullAnimeStageRig {
    val pathTmp = Path()

    var timeSec = 0f

    // Free-roaming stage coordinates (-0.30..+0.30 normalized X across stage)
    var posX = 0f
    var targetX = 0.22f
    var velocityX = 0f
    var facingSign = 1f // +1 right, -1 left
    var smoothFlipX = 1f // smooth 2.5D yaw mirror
    var walkPhase = 0f
    var walkBlend = 0f
    var wanderTimer = 2.0f
    var greetTimer = 0f

    // Pose weights (cross-fading real full-body painted sprites cleanly)
    var walkWeight = 0f
    var singWeight = 0f

    // Secondary 2.5D motion & bounce
    var bounceY = 0f
    var tiltZ = 0f
    var yawY = 0f
    var pitchX = 0f
    var scaleX = 1f
    var scaleY = 1f

    // Headpat bounce & drag gaze
    var patSquash = 0f
    var patVel = 0f
    var gazeX = 0f
    var gazeTargetX = 0f

    // Fixed particle pool (zero allocations per frame)
    val pX = FloatArray(12)
    val pY = FloatArray(12)
    val pLife = FloatArray(12)
    val pType = IntArray(12) // 0=sparkle, 1=heart, 2=note
    var nextParticle = 0
    var particleCooldown = 0f

    // Frame pacing telemetry
    var lastDrawNanos = 0L
    var fpsAccumFrames = 0
    var fpsAccumNanos = 0L
    var lastReportNanos = 0L
}

private val AuraBlue = Color(0xFF4DA8FF)
private val AuraCyan = Color(0xFF38E4FF)
private val SparkIce = Color(0xFFB8ECFF)
private val HeartPink = Color(0xFFFF7FB4)

@Composable
fun AikoAvatarCanvas(
    emotion: Emotion,
    viseme: Viseme,
    audioAmplitude: Float,
    isListening: Boolean,
    isSinging: Boolean,
    beatPhase: Float,
    beatIndex: Int,
    danceStyle: DanceStyle,
    targetFps: Int,
    particlesEnabled: Boolean,
    glowPasses: Int,
    patTriggerId: Int,
    onHeadPat: () -> Unit,
    onFaceTap: () -> Unit,
    onFrameTelemetry: (fps: Float, frameMs: Float) -> Unit,
    modifier: Modifier = Modifier,
    customIdlePainter: androidx.compose.ui.graphics.painter.Painter? = null,
    customWalkPainter: androidx.compose.ui.graphics.painter.Painter? = null,
    customSingPainter: androidx.compose.ui.graphics.painter.Painter? = null
) {
    val rig = remember { FullAnimeStageRig() }
    val frameTick = remember { mutableLongStateOf(0L) }
    val density = LocalDensity.current.density

    // Preload built-in full-body blue anime sprites (or use imported custom 2D poses)
    val builtInIdle = painterResource(id = R.drawable.img_aiko_full_idle)
    val builtInWalk = painterResource(id = R.drawable.img_aiko_full_walk)
    val builtInSing = painterResource(id = R.drawable.img_aiko_full_sing)
    val idlePainter = customIdlePainter ?: builtInIdle
    val walkPainter = customWalkPainter ?: customIdlePainter ?: builtInWalk
    val singPainter = customSingPainter ?: customIdlePainter ?: builtInSing

    val latestEmotion by rememberUpdatedState(emotion)
    val latestViseme by rememberUpdatedState(viseme)
    val latestAmp by rememberUpdatedState(audioAmplitude)
    val latestListening by rememberUpdatedState(isListening)
    val latestSinging by rememberUpdatedState(isSinging)
    val latestBeatPhase by rememberUpdatedState(beatPhase)
    val latestBeatIndex by rememberUpdatedState(beatIndex)
    val latestDance by rememberUpdatedState(danceStyle)
    val latestParticles by rememberUpdatedState(particlesEnabled)
    val latestTargetFps by rememberUpdatedState(targetFps)
    val latestTelemetryCb by rememberUpdatedState(onFrameTelemetry)

    // Headpat triggers cheerful raised-arms bounce + floating hearts
    LaunchedEffect(patTriggerId) {
        if (patTriggerId > 0) {
            rig.patSquash = 0.08f
            rig.patVel = -0.34f
            rig.greetTimer = 1.8f
            if (latestParticles) {
                repeat(4) { i ->
                    val idx = rig.nextParticle % 12
                    rig.nextParticle++
                    rig.pX[idx] = rig.posX + (-0.16f + i * 0.10f)
                    rig.pY[idx] = 0.18f + (i % 2) * 0.07f
                    rig.pLife[idx] = 1f
                    rig.pType[idx] = 1
                }
            }
        }
    }

    // Adaptive FPS Choreographer clock
    LaunchedEffect(Unit) {
        while (true) {
            val minFrameNanos = 1_000_000_000L / latestTargetFps.coerceIn(10, 60)
            val now = withFrameNanos { it }
            if (rig.lastDrawNanos == 0L) {
                rig.lastDrawNanos = now
                rig.lastReportNanos = now
                frameTick.longValue = now
                continue
            }
            val elapsed = now - rig.lastDrawNanos
            if (elapsed >= minFrameNanos - 1_500_000L) {
                val dt = (elapsed / 1_000_000_000f).coerceIn(0.005f, 0.08f)
                rig.lastDrawNanos = now
                stepStageRig(
                    rig = rig,
                    dt = dt,
                    emotion = latestEmotion,
                    viseme = latestViseme,
                    amp = latestAmp,
                    isSinging = latestSinging,
                    isListening = latestListening,
                    beatPhase = latestBeatPhase,
                    beatIndex = latestBeatIndex,
                    danceStyle = latestDance,
                    particlesEnabled = latestParticles
                )
                frameTick.longValue = now

                rig.fpsAccumFrames++
                rig.fpsAccumNanos += elapsed
                if (now - rig.lastReportNanos >= 800_000_000L && rig.fpsAccumFrames > 0) {
                    val fps = rig.fpsAccumFrames * 1_000_000_000f / rig.fpsAccumNanos.coerceAtLeast(1L)
                    val avgMs = (rig.fpsAccumNanos / 1_000_000f) / rig.fpsAccumFrames
                    latestTelemetryCb(fps, avgMs)
                    rig.fpsAccumFrames = 0
                    rig.fpsAccumNanos = 0L
                    rig.lastReportNanos = now
                }
            }
        }
    }

    val cdText = stringResource(R.string.avatar_cd)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val normX = (offset.x / size.width.coerceAtLeast(1)) - 0.5f
                    val normY = offset.y / size.height.coerceAtLeast(1)
                    val dist = abs(normX - rig.posX)
                    if (dist < 0.16f && normY < 0.42f) {
                        onHeadPat()
                    } else if (dist < 0.16f && normY < 0.72f) {
                        rig.greetTimer = 1.6f
                        onFaceTap()
                    } else {
                        // Tap anywhere on stage floor -> Aiko walks freely right to that spot!
                        rig.targetX = normX.coerceIn(-0.30f, 0.30f)
                        rig.greetTimer = 0f
                        rig.wanderTimer = 4.6f
                    }
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { rig.gazeTargetX = 0f },
                    onDragCancel = { rig.gazeTargetX = 0f },
                    onDrag = { change, _ ->
                        val w = size.width.coerceAtLeast(1).toFloat()
                        val target = (change.position.x / w) - 0.5f
                        rig.gazeTargetX = (target * 2f).coerceIn(-1f, 1f)
                        rig.targetX = target.coerceIn(-0.30f, 0.30f)
                    }
                )
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        val tick = frameTick.longValue
        if (tick < 0L) return@BoxWithConstraints

        val availW = maxWidth
        val availH = maxHeight
        // 9:16 full-body framing showing head-to-boots heroically above the dialogue bubble
        val spriteH = minOf(availH * 0.99f, availW * 1.48f)
        val spriteW = spriteH * (9f / 16f)

        // Stage lights, halo & floor contact shadow moving underneath Aiko
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * (0.5f + rig.posX)
            val groundY = h * 0.955f
            val unit = minOf(w, h) * 0.22f
            drawStageLighting(
                pathTmp = rig.pathTmp,
                cx = cx,
                groundY = groundY,
                w = w,
                h = h,
                unit = unit,
                bounceY = rig.bounceY,
                amp = latestAmp,
                isSinging = latestSinging,
                isListening = latestListening,
                beatPhase = latestBeatPhase,
                beatIndex = latestBeatIndex,
                timeSec = rig.timeSec,
                glowPasses = glowPasses
            )
        }

        // Real full-body studio anime character animated on GPU hardware layer
        Box(
            modifier = Modifier
                .width(spriteW)
                .height(spriteH)
                .graphicsLayer {
                    cameraDistance = 14f * density
                    transformOrigin = TransformOrigin(0.5f, 0.94f)
                    translationX = rig.posX * constraints.maxWidth.toFloat()
                    translationY = rig.bounceY * spriteH.toPx() * 0.06f
                    rotationZ = rig.tiltZ
                    rotationY = rig.yawY
                    rotationX = rig.pitchX
                    scaleX = rig.scaleX * rig.smoothFlipX
                    scaleY = rig.scaleY
                    compositingStrategy = CompositingStrategy.Auto
                }
        ) {
            // Base idle standing sprite (shown when not fully obscured by sing/walk)
            val idleAlpha = (1f - maxOf(rig.singWeight, rig.walkWeight)).coerceIn(0f, 1f)
            if (idleAlpha > 0.02f || (rig.singWeight < 0.99f && rig.walkWeight < 0.99f)) {
                Image(
                    painter = idlePainter,
                    contentDescription = cdText,
                    contentScale = ContentScale.Fit,
                    alpha = idleAlpha.coerceAtLeast(if (rig.singWeight < 0.95f && rig.walkWeight < 0.95f) 1f else 0f),
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Real mid-stride walking sprite (arms swinging, knee bent, skirt & hair flowing!)
            if (rig.walkWeight > 0.02f) {
                Image(
                    painter = walkPainter,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    alpha = rig.walkWeight.coerceIn(0f, 1f),
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Real joyful waving & singing full-body idol pose (open eyes, zero wink!)
            if (rig.singWeight > 0.02f) {
                Image(
                    painter = singPainter,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    alpha = rig.singWeight.coerceIn(0f, 1f),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Foreground beat-synced particles (toggleable in Eco mode)
        if (latestParticles) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawStageParticles(rig)
            }
        }
    }
}

private fun stepStageRig(
    rig: FullAnimeStageRig,
    dt: Float,
    emotion: Emotion,
    viseme: Viseme,
    amp: Float,
    isSinging: Boolean,
    isListening: Boolean,
    beatPhase: Float,
    beatIndex: Int,
    danceStyle: DanceStyle,
    particlesEnabled: Boolean
) {
    rig.timeSec += dt
    val t = rig.timeSec
    val smoothFast = (dt * 12f).coerceIn(0f, 1f)
    val smoothMed = (dt * 7.5f).coerceIn(0f, 1f)

    rig.gazeX += (rig.gazeTargetX - rig.gazeX) * smoothMed

    // Autonomous free-roam walking AI across the stage floor
    if (isSinging) {
        rig.targetX = sin(t * 0.72f) * 0.18f
        rig.greetTimer = 0f
    } else if (isListening) {
        rig.targetX = 0f
        rig.greetTimer = 0f
    } else if (rig.greetTimer > 0f) {
        rig.greetTimer -= dt
        if (rig.greetTimer <= 0f) {
            rig.wanderTimer = 1.6f
        }
    } else {
        rig.wanderTimer -= dt
        if (rig.wanderTimer <= 0f) {
            if (abs(rig.targetX - rig.posX) < 0.025f) {
                val next = (sin(t * 3.1f + 0.7f) * 0.27f).coerceIn(-0.28f, 0.28f)
                rig.targetX = if (abs(next - rig.posX) < 0.12f) -rig.posX.coerceIn(-0.24f, 0.24f) else next
                if (abs(rig.targetX) < 0.08f) rig.targetX = 0.22f
                rig.wanderTimer = 3.8f + abs(sin(t * 1.7f)) * 2.0f
            }
        }
    }

    val dx = rig.targetX - rig.posX
    val maxSpeed = if (isSinging) 0.14f else 0.16f
    val desiredVel = if (rig.greetTimer <= 0f && abs(dx) > 0.015f) {
        (dx * 2.3f).coerceIn(-maxSpeed, maxSpeed)
    } else {
        0f
    }
    rig.velocityX += (desiredVel - rig.velocityX) * (dt * 6f).coerceIn(0f, 1f)
    rig.posX = (rig.posX + rig.velocityX * dt).coerceIn(-0.30f, 0.30f)

    val speedNorm = (abs(rig.velocityX) / maxSpeed).coerceIn(0f, 1f)
    if (abs(rig.velocityX) > 0.025f) {
        rig.facingSign = if (rig.velocityX >= 0f) 1f else -1f
        rig.walkPhase += dt * (4.8f + speedNorm * 4.5f)
    } else if (!isSinging) {
        rig.facingSign = 1f
    }
    rig.walkBlend += (speedNorm - rig.walkBlend) * smoothMed

    // Brief joyful wave when arriving at a destination
    if (!isSinging && !isListening && rig.greetTimer <= 0f && abs(dx) <= 0.018f && rig.wanderTimer > 2.1f) {
        rig.greetTimer = 1.9f
    }

    // Decide smooth flip direction: while walking flip smoothly toward travel direction;
    // while dancing alternate cleanly on measure beats for full left-right idol footwork!
    val targetFlip = when {
        isSinging && danceStyle == DanceStyle.CYBER_BOUNCE -> if ((beatIndex / 2) % 2 == 0) 1f else -1f
        rig.walkBlend > 0.2f -> rig.facingSign
        else -> 1f
    }
    rig.smoothFlipX += (targetFlip - rig.smoothFlipX) * (dt * 8f).coerceIn(0f, 1f)
    // Avoid ultra-thin zero edge during flip by keeping magnitude readable
    if (abs(rig.smoothFlipX) < 0.08f) {
        rig.smoothFlipX = if (targetFlip >= 0f) 0.08f else -0.08f
    }

    // Select crisp pose cross-fades across our 3 real full-body sprites
    val beatRad = beatPhase * (2f * PI.toFloat())
    val stepCycle = (0.5f + 0.5f * sin(rig.walkPhase)).coerceIn(0f, 1f)

    val targetSingW: Float
    val targetWalkW: Float
    when {
        isSinging -> {
            // Alternate between joyful waving/singing pose and energetic stepping pose on the beat!
            val onSingBeat = (beatIndex % 2 == 0) || amp > 0.35f
            targetSingW = if (onSingBeat) (0.72f + amp * 0.28f).coerceIn(0f, 1f) else 0.15f
            targetWalkW = if (onSingBeat) 0f else 0.90f
        }
        rig.greetTimer > 0f || emotion == Emotion.EXCITED -> {
            targetSingW = 0.98f
            targetWalkW = 0f
        }
        amp > 0.06f -> {
            // Speaking lip-sync oscillates naturally between idle smiling & joyful open-mouth singing pose!
            targetSingW = (viseme.openAmount * 0.6f + amp * 0.6f).coerceIn(0.15f, 1f)
            targetWalkW = 0f
        }
        rig.walkBlend > 0.15f -> {
            // Smooth alternating stride between mid-stride walk sprite and standing contact sprite
            targetSingW = 0f
            targetWalkW = (if (stepCycle > 0.32f) 1f else 0f) * rig.walkBlend.coerceAtLeast(0.7f)
        }
        else -> {
            targetSingW = if (emotion == Emotion.SURPRISED) 0.85f else 0f
            targetWalkW = 0f
        }
    }

    rig.singWeight += (targetSingW - rig.singWeight) * smoothFast
    rig.walkWeight += (targetWalkW - rig.walkWeight) * smoothFast

    // Headpat bounce spring
    rig.patVel += (-rig.patSquash * 150f - rig.patVel * 11f) * dt
    rig.patSquash += rig.patVel * dt

    // Secondary 2.5D motion (breathing, rhythmic footstep bob, idol sway & lean)
    val breath = sin(t * 2.0f)
    val alt = if (beatIndex % 2 == 0) 1f else -1f
    val stride = abs(cos(rig.walkPhase))

    val tBounceY: Float
    val tTiltZ: Float
    val tYawY: Float
    val tPitchX: Float
    val tScaleX: Float
    val tScaleY: Float

    if (isSinging) {
        when (danceStyle) {
            DanceStyle.IDOL_POP -> {
                val pop = abs(sin(beatRad))
                tBounceY = -pop * 0.65f
                tTiltZ = alt * 3.8f
                tYawY = sin(t * 1.9f) * 8f
                tPitchX = pop * 2.5f
                tScaleX = 1.015f + (1f - beatPhase) * 0.015f
                tScaleY = 1.015f - (1f - beatPhase) * 0.012f
            }
            DanceStyle.SAKURA_SWAY -> {
                tBounceY = sin(beatRad) * 0.22f
                tTiltZ = sin(t * 1.7f) * 4.8f
                tYawY = cos(t * 1.2f) * 9f
                tPitchX = sin(beatRad * 0.5f) * 2f
                tScaleX = 1.0f + breath * 0.008f
                tScaleY = 1.0f - breath * 0.006f
            }
            DanceStyle.CYBER_BOUNCE -> {
                val pop = abs(sin(beatRad))
                tBounceY = -pop * 0.92f
                tTiltZ = alt * 5.0f
                tYawY = alt * 9f
                tPitchX = pop * 3.5f
                tScaleX = 1.02f + pop * 0.022f
                tScaleY = 1.02f - pop * 0.018f
            }
            DanceStyle.LULLABY_DRIFT -> {
                tBounceY = breath * 0.14f
                tTiltZ = sin(t * 1.15f) * 3.0f
                tYawY = sin(t * 0.75f) * 5.5f
                tPitchX = cos(t * 1.2f) * 1.5f
                tScaleX = 1f + breath * 0.008f
                tScaleY = 1f + breath * 0.010f
            }
        }
    } else if (rig.walkBlend > 0.14f) {
        tBounceY = -stride * 0.36f * rig.walkBlend
        tTiltZ = rig.velocityX * 14f * rig.facingSign
        tYawY = rig.facingSign * 10f
        tPitchX = stride * 1.4f
        tScaleX = 1f + breath * 0.005f
        tScaleY = 1f + stride * 0.010f
    } else {
        tBounceY = breath * 0.10f - amp * 0.16f
        tTiltZ = if (rig.greetTimer > 0f) sin(t * 6.5f) * 2.2f else sin(t * 0.9f) * 1.2f
        tYawY = sin(t * 0.7f) * 3.8f + rig.gazeX * 8f
        tPitchX = breath * 1.2f + amp * 1.8f
        tScaleX = 1f + breath * 0.007f
        tScaleY = 1f + breath * 0.011f
    }

    rig.bounceY += (tBounceY - rig.bounceY) * smoothFast
    rig.tiltZ += (tTiltZ - rig.tiltZ) * smoothMed
    rig.yawY += (tYawY - rig.yawY) * smoothMed
    rig.pitchX += (tPitchX - rig.pitchX) * smoothMed
    rig.scaleX += ((tScaleX + rig.patSquash * 0.35f) - rig.scaleX) * smoothFast
    rig.scaleY += ((tScaleY - rig.patSquash * 0.40f) - rig.scaleY) * smoothFast

    // Particle pool updates
    if (particlesEnabled) {
        rig.particleCooldown -= dt
        val interval = if (isSinging) 0.34f else if (emotion == Emotion.EXCITED || rig.greetTimer > 0f) 0.65f else 1.8f
        if (rig.particleCooldown <= 0f) {
            val idx = rig.nextParticle % 12
            rig.nextParticle++
            rig.pX[idx] = rig.posX + ((idx * 37) % 100 / 100f - 0.5f) * 0.36f
            rig.pY[idx] = 0.25f + ((idx * 17) % 26 / 100f)
            rig.pLife[idx] = 1f
            rig.pType[idx] = if (isSinging && idx % 2 == 0) 2 else if (emotion == Emotion.SHY) 1 else 0
            rig.particleCooldown = interval
        }
        for (i in 0 until 12) {
            if (rig.pLife[i] > 0f) {
                rig.pLife[i] = (rig.pLife[i] - dt * 0.45f).coerceAtLeast(0f)
                rig.pY[i] -= dt * 0.20f
                rig.pX[i] += sin(t * 2.3f + i) * dt * 0.025f
            }
        }
    } else {
        for (i in 0 until 12) rig.pLife[i] = 0f
    }
}

private fun DrawScope.drawStageLighting(
    pathTmp: Path,
    cx: Float,
    groundY: Float,
    w: Float,
    h: Float,
    unit: Float,
    bounceY: Float,
    amp: Float,
    isSinging: Boolean,
    isListening: Boolean,
    beatPhase: Float,
    beatIndex: Int,
    timeSec: Float,
    glowPasses: Int
) {
    val beatPulse = if (isSinging) (1f - beatPhase) * 0.14f else 0f
    val accent = if (isListening || (isSinging && beatIndex % 2 == 1)) AuraCyan else AuraBlue

    // Follow spotlight cone tracking Aiko across the stage floor
    if (glowPasses >= 1) {
        val beamW = if (isSinging) unit * 1.45f else unit * 1.15f
        pathTmp.reset()
        pathTmp.moveTo(w * 0.5f - unit * 0.35f, 0f)
        pathTmp.lineTo(w * 0.5f + unit * 0.35f, 0f)
        pathTmp.lineTo(cx + beamW, groundY)
        pathTmp.lineTo(cx - beamW, groundY)
        pathTmp.close()
        drawPath(
            pathTmp,
            brush = Brush.verticalGradient(
                colors = listOf(accent.copy(alpha = if (isSinging) 0.22f + beatPulse * 0.4f else 0.11f), Color.Transparent)
            )
        )
    }

    // Soft rim glow halo behind Aiko so sapphire twin-tails stand out dramatically
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.26f + amp * 0.18f + beatPulse), Color.Transparent),
            center = Offset(cx, h * 0.44f),
            radius = unit * 1.85f
        ),
        radius = unit * 1.85f,
        center = Offset(cx, h * 0.44f)
    )

    // Contact shadow right under Aiko's boots
    val shadowScale = (1f - abs(bounceY) * 0.28f).coerceIn(0.68f, 1.04f)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xAA020612), Color.Transparent),
            center = Offset(cx, groundY),
            radius = unit * 0.72f * shadowScale
        ),
        topLeft = Offset(cx - unit * 0.72f * shadowScale, groundY - unit * 0.12f),
        size = Size(unit * 1.44f * shadowScale, unit * 0.24f)
    )

    // Glowing floor ring moving with her footsteps
    drawOval(
        color = accent.copy(alpha = if (isSinging || isListening) 0.52f else 0.24f),
        topLeft = Offset(cx - unit * (0.82f + beatPulse * 0.8f), groundY - unit * 0.13f),
        size = Size(unit * (1.64f + beatPulse * 1.6f), unit * 0.26f),
        style = Stroke(width = 3f)
    )

    if (glowPasses >= 2 && isSinging) {
        val sweep = sin(timeSec * 1.6f) * w * 0.18f
        pathTmp.reset()
        pathTmp.moveTo(w * 0.12f, 0f)
        pathTmp.lineTo(w * 0.22f, 0f)
        pathTmp.lineTo(cx + sweep + unit * 0.7f, h)
        pathTmp.lineTo(cx + sweep - unit * 0.7f, h)
        pathTmp.close()
        drawPath(
            pathTmp,
            brush = Brush.verticalGradient(colors = listOf(AuraCyan.copy(alpha = 0.12f), Color.Transparent))
        )
    }
}

private fun DrawScope.drawStageParticles(rig: FullAnimeStageRig) {
    val w = size.width
    val h = size.height
    val rBase = minOf(w, h) * 0.024f

    for (i in 0 until 12) {
        val life = rig.pLife[i]
        if (life <= 0.01f) continue
        val px = w * (0.5f + rig.pX[i])
        val py = h * (0.45f + rig.pY[i])
        val r = rBase * (0.8f + (1f - life) * 0.45f)
        val alpha = life.coerceIn(0f, 1f)

        when (rig.pType[i]) {
            1 -> {
                drawCircle(HeartPink.copy(alpha = alpha), radius = r * 0.65f, center = Offset(px - r * 0.45f, py))
                drawCircle(HeartPink.copy(alpha = alpha), radius = r * 0.65f, center = Offset(px + r * 0.45f, py))
                val p = rig.pathTmp
                p.reset()
                p.moveTo(px - r * 1.0f, py + r * 0.2f)
                p.lineTo(px, py + r * 1.35f)
                p.lineTo(px + r * 1.0f, py + r * 0.2f)
                p.close()
                drawPath(p, color = HeartPink.copy(alpha = alpha))
            }
            2 -> {
                drawCircle(AuraCyan.copy(alpha = alpha), radius = r * 0.6f, center = Offset(px, py))
                drawLine(AuraCyan.copy(alpha = alpha), Offset(px + r * 0.45f, py), Offset(px + r * 0.45f, py - r * 1.85f), strokeWidth = r * 0.26f, cap = StrokeCap.Round)
                drawLine(AuraCyan.copy(alpha = alpha), Offset(px + r * 0.45f, py - r * 1.85f), Offset(px + r * 1.3f, py - r * 1.5f), strokeWidth = r * 0.28f, cap = StrokeCap.Round)
            }
            else -> {
                drawLine(SparkIce.copy(alpha = alpha), Offset(px - r, py), Offset(px + r, py), strokeWidth = r * 0.26f, cap = StrokeCap.Round)
                drawLine(SparkIce.copy(alpha = alpha), Offset(px, py - r), Offset(px, py + r), strokeWidth = r * 0.26f, cap = StrokeCap.Round)
            }
        }
    }
}
