package com.example.ui.stage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.util.Log
import android.view.TextureView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.DanceStyle
import com.example.data.Emotion
import com.example.data.Viseme
import com.example.engine.MeshPart
import com.example.engine.Model3DAsset
import com.example.engine.PartRole
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared live state passed lock-free from Compose into the EGL render thread.
 */
class Stage3DInputState {
    @Volatile var emotion: Emotion = Emotion.HAPPY
    @Volatile var viseme: Viseme = Viseme.CLOSED
    @Volatile var audioAmp: Float = 0f
    @Volatile var isSinging: Boolean = false
    @Volatile var isListening: Boolean = false
    @Volatile var beatPhase: Float = 0f
    @Volatile var beatIndex: Int = 0
    @Volatile var danceStyle: DanceStyle = DanceStyle.IDOL_POP
    @Volatile var targetFps: Int = 60
    @Volatile var outlineEnabled: Boolean = true
    @Volatile var autoWalkEnabled: Boolean = true
    @Volatile var orbitYawDeg: Float = 0f
    @Volatile var orbitPitchDeg: Float = 4f
    @Volatile var zoomDist: Float = 3.25f
    @Volatile var patPulse: Float = 0f
    @Volatile var stagePosX: Float = 0f // published back for floor shadow tracking
    @Volatile var onFrameTelemetry: ((Float, Float) -> Unit)? = null
}

@Composable
fun Aiko3DStageView(
    asset: Model3DAsset,
    emotion: Emotion,
    viseme: Viseme,
    audioAmplitude: Float,
    isListening: Boolean,
    isSinging: Boolean,
    beatPhase: Float,
    beatIndex: Int,
    danceStyle: DanceStyle,
    targetFps: Int,
    outlineEnabled: Boolean,
    autoWalkEnabled: Boolean,
    resetCameraToken: Int,
    patTriggerId: Int,
    onHeadPat: () -> Unit,
    onFaceTap: () -> Unit,
    onFrameTelemetry: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val input = remember { Stage3DInputState() }
    var glErrorMsg by remember { mutableStateOf<String?>(null) }

    // Keep volatile bridge synchronized with Compose state
    input.emotion = emotion
    input.viseme = viseme
    input.audioAmp = audioAmplitude
    input.isListening = isListening
    input.isSinging = isSinging
    input.beatPhase = beatPhase
    input.beatIndex = beatIndex
    input.danceStyle = danceStyle
    input.targetFps = targetFps
    input.outlineEnabled = outlineEnabled
    input.autoWalkEnabled = autoWalkEnabled
    input.onFrameTelemetry = onFrameTelemetry

    LaunchedEffect(resetCameraToken) {
        if (resetCameraToken > 0) {
            input.orbitYawDeg = 0f
            input.orbitPitchDeg = 4f
            input.zoomDist = 3.25f
        }
    }

    LaunchedEffect(patTriggerId) {
        if (patTriggerId > 0) {
            input.patPulse = 1.0f
        }
    }

    val latestHeadPat by rememberUpdatedState(onHeadPat)
    val latestFaceTap by rememberUpdatedState(onFaceTap)
    val rendererRef = remember { mutableStateOf<Anime3DTextureView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            rendererRef.value?.shutdown()
            rendererRef.value = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    input.orbitYawDeg = (input.orbitYawDeg + pan.x * 0.42f) % 360f
                    input.orbitPitchDeg = (input.orbitPitchDeg + pan.y * 0.18f).coerceIn(-22f, 28f)
                    if (zoom != 1f) {
                        input.zoomDist = (input.zoomDist / zoom).coerceIn(2.0f, 5.8f)
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val normY = offset.y / size.height.coerceAtLeast(1)
                    if (normY < 0.44f) {
                        input.patPulse = 1.0f
                        latestHeadPat()
                    } else if (normY < 0.72f) {
                        latestFaceTap()
                    }
                }
            }
    ) {
        // Subtle glowing sapphire stage halo & floor ring behind transparent 3D TextureView
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f + input.stagePosX * w * 0.24f
            val groundY = h * 0.90f
            val r = minOf(w, h) * 0.28f
            val accent = if (isListening || (isSinging && beatIndex % 2 == 1)) Color(0xFF38E4FF) else Color(0xFF4DA8FF)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.24f + audioAmplitude * 0.14f), Color.Transparent),
                    center = Offset(cx, h * 0.46f),
                    radius = r * 1.45f
                ),
                radius = r * 1.45f,
                center = Offset(cx, h * 0.46f)
            )
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x99020612), Color.Transparent),
                    center = Offset(cx, groundY),
                    radius = r * 0.72f
                ),
                topLeft = Offset(cx - r * 0.72f, groundY - r * 0.12f),
                size = Size(r * 1.44f, r * 0.24f)
            )
            drawOval(
                color = accent.copy(alpha = if (isSinging || isListening) 0.58f else 0.30f),
                topLeft = Offset(cx - r * 0.85f, groundY - r * 0.14f),
                size = Size(r * 1.70f, r * 0.28f),
                style = Stroke(width = 3f)
            )
        }

        if (glErrorMsg != null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = glErrorMsg ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    Anime3DTextureView(
                        context = ctx,
                        input = input,
                        onError = { msg -> glErrorMsg = msg }
                    ).also { view ->
                        view.isOpaque = false // composes cleanly over backdrop and below Compose HUD!
                        view.setModel(asset)
                        rendererRef.value = view
                    }
                },
                update = { view ->
                    view.setModel(asset)
                }
            )
        }
    }
}

private class GpuPart(
    val part: MeshPart,
    val posVbo: Int,
    val normVbo: Int,
    val uvVbo: Int,
    val texId: Int,
    val hasTex: Boolean
)

/**
 * Lightweight transparent TextureView + EGL14 + GLES 2.0 cel-shaded toon renderer.
 * Respects Compose layer ordering cleanly and targets Mali-G57 (Unisoc T760).
 */
private class Anime3DTextureView(
    context: Context,
    private val input: Stage3DInputState,
    private val onError: (String) -> Unit
) : TextureView(context), TextureView.SurfaceTextureListener {

    @Volatile private var pendingAsset: Model3DAsset? = null
    @Volatile private var surfaceW = 1
    @Volatile private var surfaceH = 1
    private val running = AtomicBoolean(false)
    private var renderThread: Thread? = null

    init {
        surfaceTextureListener = this
    }

    fun setModel(asset: Model3DAsset) {
        pendingAsset = asset
    }

    fun shutdown() {
        running.set(false)
        renderThread?.let { t ->
            t.interrupt()
            runCatching { t.join(400) }
        }
        renderThread = null
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        surfaceW = width.coerceAtLeast(1)
        surfaceH = height.coerceAtLeast(1)
        shutdown()
        running.set(true)
        renderThread = Thread(
            { runGlLoop(surface) },
            "Aiko3D-GLES2"
        ).also { it.start() }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        surfaceW = width.coerceAtLeast(1)
        surfaceH = height.coerceAtLeast(1)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        shutdown()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    private fun runGlLoop(surfaceTexture: SurfaceTexture) {
        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        val gpuParts = ArrayList<GpuPart>()

        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) throw RuntimeException("No EGL display available.")
            val version = IntArray(2)
            if (!EGL14.eglInitialize(display, version, 0, version, 1)) {
                throw RuntimeException("EGL initialization failed.")
            }

            val configAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            if (!EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] == null) {
                throw RuntimeException("No suitable EGL RGBA8888 depth config found.")
            }
            val cfg = configs[0]!!

            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(display, cfg, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            if (eglContext == EGL14.EGL_NO_CONTEXT) throw RuntimeException("EGL context creation failed.")

            eglSurface = EGL14.eglCreateWindowSurface(display, cfg, surfaceTexture, intArrayOf(EGL14.EGL_NONE), 0)
            if (eglSurface == EGL14.EGL_NO_SURFACE) throw RuntimeException("EGL window surface creation failed.")

            if (!EGL14.eglMakeCurrent(display, eglSurface, eglSurface, eglContext)) {
                throw RuntimeException("eglMakeCurrent failed.")
            }

            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glDepthFunc(GLES20.GL_LEQUAL)
            GLES20.glDepthMask(true)
            GLES20.glFrontFace(GLES20.GL_CCW)
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glClearColor(0f, 0f, 0f, 0f)

            val toonProg = compileProgram(TOON_VERTEX_SHADER, TOON_FRAGMENT_SHADER)
            val outlineProg = compileProgram(OUTLINE_VERTEX_SHADER, OUTLINE_FRAGMENT_SHADER)

            // Cache uniform/attrib locations once
            val tPos = GLES20.glGetAttribLocation(toonProg, "aPos")
            val tNorm = GLES20.glGetAttribLocation(toonProg, "aNorm")
            val tUv = GLES20.glGetAttribLocation(toonProg, "aUv")
            val tMvp = GLES20.glGetUniformLocation(toonProg, "uMvp")
            val tModel = GLES20.glGetUniformLocation(toonProg, "uModel")
            val tColor = GLES20.glGetUniformLocation(toonProg, "uColor")
            val tSpec = GLES20.glGetUniformLocation(toonProg, "uSpec")
            val tMetal = GLES20.glGetUniformLocation(toonProg, "uMetal")
            val tHairSheen = GLES20.glGetUniformLocation(toonProg, "uHairSheen")
            val tUnlit = GLES20.glGetUniformLocation(toonProg, "uUnlit")
            val tHasTex = GLES20.glGetUniformLocation(toonProg, "uHasTex")
            val tTex = GLES20.glGetUniformLocation(toonProg, "uTex")
            val tCamPos = GLES20.glGetUniformLocation(toonProg, "uCamPos")

            val oPos = GLES20.glGetAttribLocation(outlineProg, "aPos")
            val oNorm = GLES20.glGetAttribLocation(outlineProg, "aNorm")
            val oMvp = GLES20.glGetUniformLocation(outlineProg, "uMvp")
            val oThick = GLES20.glGetUniformLocation(outlineProg, "uThickness")

            // Reusable matrices (zero per-frame heap allocation!)
            val projMat = FloatArray(16)
            val viewMat = FloatArray(16)
            val vpMat = FloatArray(16)
            val rootMat = FloatArray(16)
            val partMat = FloatArray(16)
            val mvpMat = FloatArray(16)

            var uploadedAsset: Model3DAsset? = null
            var timeSec = 0f
            var lastFrameNs = System.nanoTime()
            var fpsAccumFrames = 0
            var fpsAccumNs = 0L
            var lastReportNs = lastFrameNs

            // Walking & spring animation state
            var posX = 0f
            var targetX = 0.34f
            var velX = 0f
            var facingYaw = 0f
            var walkPhase = 0f
            var wanderTimer = 2.0f
            var hairSway = 0f
            var hairSwayVel = 0f
            var blinkTimer = 3.2f
            var blinkAmount = 0f

            while (running.get()) {
                val frameStartNs = System.nanoTime()
                val dt = ((frameStartNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.005f, 0.06f)
                lastFrameNs = frameStartNs
                timeSec += dt

                // Swap uploaded VBOs if model changed
                val wanted = pendingAsset
                if (wanted != null && wanted !== uploadedAsset) {
                    releaseGpuParts(gpuParts)
                    uploadAsset(wanted, gpuParts)
                    uploadedAsset = wanted
                    posX = 0f
                }

                // Autonomous free-roam walking across 3D stage floor
                val singing = input.isSinging
                val listening = input.isListening
                val autoWalk = input.autoWalkEnabled
                if (singing && autoWalk) {
                    targetX = sin(timeSec * 0.72f) * 0.42f
                } else if (listening || !autoWalk) {
                    targetX = 0f
                } else {
                    wanderTimer -= dt
                    if (wanderTimer <= 0f) {
                        val next = (sin(timeSec * 2.7f + 0.9f) * 0.52f).coerceIn(-0.55f, 0.55f)
                        targetX = if (abs(next - posX) < 0.16f) -posX.coerceIn(-0.45f, 0.45f) else next
                        wanderTimer = 3.6f + abs(sin(timeSec * 1.3f)) * 2.2f
                    }
                }

                val dx = targetX - posX
                val maxSpd = if (singing) 0.34f else 0.38f
                val desiredVel = if (abs(dx) > 0.02f) (dx * 2.0f).coerceIn(-maxSpd, maxSpd) else 0f
                velX += (desiredVel - velX) * (dt * 6.5f).coerceIn(0f, 1f)
                posX = (posX + velX * dt).coerceIn(-0.62f, 0.62f)
                input.stagePosX = posX

                val speedNorm = (abs(velX) / maxSpd).coerceIn(0f, 1f)
                if (speedNorm > 0.08f) {
                    walkPhase += dt * (5.2f + speedNorm * 4.5f)
                    val wantYaw = if (velX >= 0f) 28f else -28f
                    facingYaw += (wantYaw - facingYaw) * (dt * 6f).coerceIn(0f, 1f)
                } else {
                    facingYaw += (0f - facingYaw) * (dt * 5f).coerceIn(0f, 1f)
                }

                // Hair secondary spring sway
                val hairTarget = (-velX * 26f) + sin(timeSec * 1.8f) * 4.5f + if (singing) sin(timeSec * 5.2f) * 7f else 0f
                hairSwayVel += ((hairTarget - hairSway) * 55f - hairSwayVel * 6.5f) * dt
                hairSway += hairSwayVel * dt

                // Periodic symmetric blink (both eyes together, zero wink!)
                blinkTimer -= dt
                if (blinkTimer <= 0f) {
                    blinkTimer = 2.8f + abs(sin(timeSec * 4.1f)) * 2.6f
                }
                val targetBlink = if (blinkTimer < 0.14f) 1f else if (input.emotion == Emotion.SLEEPY) 0.62f else 0f
                blinkAmount += (targetBlink - blinkAmount) * (dt * 22f).coerceIn(0f, 1f)

                // Decay headpat bounce pulse
                val pat = input.patPulse
                if (pat > 0.01f) {
                    input.patPulse = (pat - dt * 1.8f).coerceAtLeast(0f)
                }

                // Setup viewport & projection
                val w = surfaceW
                val h = surfaceH
                GLES20.glViewport(0, 0, w, h)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

                val aspect = w.toFloat() / h.toFloat().coerceAtLeast(1f)
                Matrix.perspectiveM(projMat, 0, 38f, aspect, 0.2f, 24f)

                val pitchRad = Math.toRadians(input.orbitPitchDeg.toDouble()).toFloat()
                val yawRad = Math.toRadians(input.orbitYawDeg.toDouble()).toFloat()
                val dist = input.zoomDist
                val camX = sin(yawRad) * cos(pitchRad) * dist
                val camY = 0.96f + sin(pitchRad) * dist
                val camZ = cos(yawRad) * cos(pitchRad) * dist
                Matrix.setLookAtM(viewMat, 0, camX, camY, camZ, 0f, 0.95f, 0f, 0f, 1f, 0f)
                Matrix.multiplyMM(vpMat, 0, projMat, 0, viewMat, 0)

                // Root animation transform (free walking, beat-locked bounce, sway, pat jump!)
                val beatRad = input.beatPhase * (2f * PI.toFloat())
                val alt = if (input.beatIndex % 2 == 0) 1f else -1f
                val bounceY = when {
                    singing -> abs(sin(beatRad)) * 0.085f
                    speedNorm > 0.1f -> abs(cos(walkPhase)) * 0.042f * speedNorm
                    else -> sin(timeSec * 2.0f) * 0.012f + pat * 0.09f
                }
                val bodyTilt = when {
                    singing -> when (input.danceStyle) {
                        DanceStyle.SAKURA_SWAY -> sin(timeSec * 1.9f) * 6.5f
                        DanceStyle.LULLABY_DRIFT -> sin(timeSec * 1.2f) * 4.0f
                        else -> alt * 5.2f
                    }
                    else -> sin(timeSec * 0.95f) * 1.8f + velX * 8f
                }

                Matrix.setIdentityM(rootMat, 0)
                Matrix.translateM(rootMat, 0, posX, bounceY, 0f)
                Matrix.rotateM(rootMat, 0, facingYaw, 0f, 1f, 0f)
                Matrix.rotateM(rootMat, 0, bodyTilt, 0f, 0f, 1f)

                val drawOutlines = input.outlineEnabled
                val mouthScaleY = (0.28f + input.viseme.openAmount * 1.35f + input.audioAmp * 0.9f).coerceIn(0.28f, 2.2f)
                val armWaveBase = if (singing || pat > 0.15f || input.emotion == Emotion.EXCITED) 118f else 0f

                for (gp in gpuParts) {
                    val p = gp.part
                    computePartMatrix(
                        outMat = partMat,
                        rootMat = rootMat,
                        part = p,
                        timeSec = timeSec,
                        walkPhase = walkPhase,
                        speedNorm = speedNorm,
                        hairSway = hairSway,
                        blinkAmount = blinkAmount,
                        mouthScaleY = mouthScaleY,
                        armWaveBase = armWaveBase,
                        singing = singing,
                        beatRad = beatRad,
                        alt = alt
                    )
                    Matrix.multiplyMM(mvpMat, 0, vpMat, 0, partMat, 0)

                    // Pass 1: Cel-shaded anime toon surface (drawn first so front depth locks cleanly)
                    GLES20.glUseProgram(toonProg)
                    GLES20.glDisable(GLES20.GL_CULL_FACE)
                    GLES20.glUniformMatrix4fv(tMvp, 1, false, mvpMat, 0)
                    GLES20.glUniformMatrix4fv(tModel, 1, false, partMat, 0)
                    GLES20.glUniform4fv(tColor, 1, p.baseColor, 0)
                    GLES20.glUniform1f(tSpec, p.specStrength)
                    GLES20.glUniform1f(tMetal, p.metallic)
                    GLES20.glUniform1f(tHairSheen, p.hairSheen)
                    GLES20.glUniform1f(tUnlit, if (p.isUnlit) 1f else 0f)
                    GLES20.glUniform3f(tCamPos, camX, camY, camZ)

                    if (gp.hasTex && gp.texId != 0 && gp.uvVbo != 0) {
                        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, gp.texId)
                        GLES20.glUniform1i(tTex, 0)
                        GLES20.glUniform1f(tHasTex, 1f)
                        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, gp.uvVbo)
                        GLES20.glEnableVertexAttribArray(tUv)
                        GLES20.glVertexAttribPointer(tUv, 2, GLES20.GL_FLOAT, false, 0, 0)
                    } else {
                        GLES20.glUniform1f(tHasTex, 0f)
                        GLES20.glDisableVertexAttribArray(tUv)
                    }

                    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, gp.posVbo)
                    GLES20.glEnableVertexAttribArray(tPos)
                    GLES20.glVertexAttribPointer(tPos, 3, GLES20.GL_FLOAT, false, 0, 0)

                    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, gp.normVbo)
                    GLES20.glEnableVertexAttribArray(tNorm)
                    GLES20.glVertexAttribPointer(tNorm, 3, GLES20.GL_FLOAT, false, 0, 0)

                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, p.vertexCount)
                    GLES20.glDisableVertexAttribArray(tPos)
                    GLES20.glDisableVertexAttribArray(tNorm)
                    GLES20.glDisableVertexAttribArray(tUv)

                    // Pass 2: Inverted-hull dark navy anime outline (back-faces only, clean silhouette)
                    if (drawOutlines && p.outlineEnabled && !gp.hasTex) {
                        GLES20.glUseProgram(outlineProg)
                        GLES20.glEnable(GLES20.GL_CULL_FACE)
                        GLES20.glCullFace(GLES20.GL_FRONT)
                        GLES20.glUniformMatrix4fv(oMvp, 1, false, mvpMat, 0)
                        GLES20.glUniform1f(oThick, p.outlineThickness)

                        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, gp.posVbo)
                        GLES20.glEnableVertexAttribArray(oPos)
                        GLES20.glVertexAttribPointer(oPos, 3, GLES20.GL_FLOAT, false, 0, 0)

                        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, gp.normVbo)
                        GLES20.glEnableVertexAttribArray(oNorm)
                        GLES20.glVertexAttribPointer(oNorm, 3, GLES20.GL_FLOAT, false, 0, 0)

                        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, p.vertexCount)
                        GLES20.glDisableVertexAttribArray(oPos)
                        GLES20.glDisableVertexAttribArray(oNorm)
                        GLES20.glDisable(GLES20.GL_CULL_FACE)
                    }
                }

                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
                EGL14.eglSwapBuffers(display, eglSurface)

                // Report real frame telemetry
                val frameEndNs = System.nanoTime()
                val workMs = (frameEndNs - frameStartNs) / 1_000_000f
                val targetMs = 1000f / input.targetFps.coerceIn(10, 60)
                val sleepMs = (targetMs - workMs).toLong()
                if (sleepMs > 1L) {
                    try {
                        Thread.sleep(sleepMs)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
                val totalNs = System.nanoTime() - frameStartNs
                fpsAccumFrames++
                fpsAccumNs += totalNs
                if (frameEndNs - lastReportNs >= 800_000_000L && fpsAccumFrames > 0) {
                    val fps = fpsAccumFrames * 1_000_000_000f / fpsAccumNs.coerceAtLeast(1L)
                    val avgMs = (fpsAccumNs / 1_000_000f) / fpsAccumFrames
                    input.onFrameTelemetry?.invoke(fps, avgMs)
                    fpsAccumFrames = 0
                    fpsAccumNs = 0L
                    lastReportNs = frameEndNs
                }
            }

            GLES20.glDeleteProgram(toonProg)
            GLES20.glDeleteProgram(outlineProg)
        } catch (t: Throwable) {
            Log.e("Aiko3D", "GLES2 renderer error", t)
            post { onError("3D renderer unavailable on this device (${t.message ?: "EGL error"}). Switch back to 2D.") }
        } finally {
            releaseGpuParts(gpuParts)
            if (display != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, eglSurface)
                if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, eglContext)
                EGL14.eglTerminate(display)
            }
        }
    }

    private fun computePartMatrix(
        outMat: FloatArray,
        rootMat: FloatArray,
        part: MeshPart,
        timeSec: Float,
        walkPhase: Float,
        speedNorm: Float,
        hairSway: Float,
        blinkAmount: Float,
        mouthScaleY: Float,
        armWaveBase: Float,
        singing: Boolean,
        beatRad: Float,
        alt: Float
    ) {
        System.arraycopy(rootMat, 0, outMat, 0, 16)
        when (part.role) {
            PartRole.HEAD -> {
                val nod = sin(timeSec * 1.4f) * 3.0f + if (singing) abs(sin(beatRad)) * 5.0f else 0f
                val headTilt = sin(timeSec * 0.9f) * 3.2f
                pivotRotate(outMat, part, nod, 0f, headTilt)
            }
            PartRole.EYELID_LEFT, PartRole.EYELID_RIGHT -> {
                val nod = sin(timeSec * 1.4f) * 2.8f + if (singing) abs(sin(beatRad)) * 4.5f else 0f
                val headTilt = sin(timeSec * 0.9f) * 2.8f
                Matrix.translateM(outMat, 0, 0f, 1.515f, 0f)
                Matrix.rotateM(outMat, 0, nod, 1f, 0f, 0f)
                Matrix.rotateM(outMat, 0, headTilt, 0f, 0f, 1f)
                Matrix.translateM(outMat, 0, 0f, -1.515f, 0f)
                // Scale eyelid downward from upper lash line (0.04 = open, 1.05 = closed)
                val sy = (0.04f + blinkAmount * 1.02f).coerceIn(0.04f, 1.08f)
                Matrix.translateM(outMat, 0, part.pivotX, part.pivotY, part.pivotZ)
                Matrix.scaleM(outMat, 0, 1f, sy, 1f)
                Matrix.translateM(outMat, 0, -part.pivotX, -part.pivotY, -part.pivotZ)
            }
            PartRole.MOUTH -> {
                val nod = sin(timeSec * 1.4f) * 2.8f + if (singing) abs(sin(beatRad)) * 4.5f else 0f
                val headTilt = sin(timeSec * 0.9f) * 2.8f
                Matrix.translateM(outMat, 0, 0f, 1.515f, 0f)
                Matrix.rotateM(outMat, 0, nod, 1f, 0f, 0f)
                Matrix.rotateM(outMat, 0, headTilt, 0f, 0f, 1f)
                Matrix.translateM(outMat, 0, 0f, -1.515f, 0f)
                Matrix.translateM(outMat, 0, part.pivotX, part.pivotY, part.pivotZ)
                Matrix.scaleM(outMat, 0, 1f + (mouthScaleY - 0.3f) * 0.14f, mouthScaleY, 1f)
                Matrix.translateM(outMat, 0, -part.pivotX, -part.pivotY, -part.pivotZ)
            }
            PartRole.HAIR_LEFT -> {
                val nod = sin(timeSec * 1.4f) * 2.8f + if (singing) abs(sin(beatRad)) * 4.5f else 0f
                val headTilt = sin(timeSec * 0.9f) * 2.8f
                Matrix.translateM(outMat, 0, 0f, 1.515f, 0f)
                Matrix.rotateM(outMat, 0, nod, 1f, 0f, 0f)
                Matrix.rotateM(outMat, 0, headTilt, 0f, 0f, 1f)
                Matrix.translateM(outMat, 0, 0f, -1.515f, 0f)
                pivotRotate(outMat, part, sin(timeSec * 1.6f) * 2.4f, 0f, hairSway - 2.5f)
            }
            PartRole.HAIR_RIGHT -> {
                val nod = sin(timeSec * 1.4f) * 2.8f + if (singing) abs(sin(beatRad)) * 4.5f else 0f
                val headTilt = sin(timeSec * 0.9f) * 2.8f
                Matrix.translateM(outMat, 0, 0f, 1.515f, 0f)
                Matrix.rotateM(outMat, 0, nod, 1f, 0f, 0f)
                Matrix.rotateM(outMat, 0, headTilt, 0f, 0f, 1f)
                Matrix.translateM(outMat, 0, 0f, -1.515f, 0f)
                pivotRotate(outMat, part, sin(timeSec * 1.6f + 0.6f) * 2.4f, 0f, hairSway + 2.5f)
            }
            PartRole.LEFT_ARM -> {
                val walkSwing = sin(walkPhase) * 34f * speedNorm
                val zWave = if (armWaveBase > 0f) -(armWaveBase + sin(timeSec * 5.8f) * 18f) else -8f - sin(timeSec * 1.7f) * 4f
                pivotRotate(outMat, part, walkSwing, 0f, zWave)
            }
            PartRole.RIGHT_ARM -> {
                val walkSwing = -sin(walkPhase) * 34f * speedNorm
                val zWave = if (armWaveBase > 0f) (armWaveBase - sin(timeSec * 5.8f + 0.5f) * 18f) else 8f + sin(timeSec * 1.7f) * 4f
                pivotRotate(outMat, part, walkSwing, 0f, zWave)
            }
            PartRole.LEFT_LEG -> {
                val stride = -sin(walkPhase) * 30f * speedNorm
                val dance = if (singing) alt * 9f else 0f
                pivotRotate(outMat, part, stride + dance, 0f, 0f)
            }
            PartRole.RIGHT_LEG -> {
                val stride = sin(walkPhase) * 30f * speedNorm
                val dance = if (singing) -alt * 9f else 0f
                pivotRotate(outMat, part, stride + dance, 0f, 0f)
            }
            PartRole.SKIRT -> {
                val sway = -hairSway * 0.22f + if (singing) alt * 4.5f else 0f
                pivotRotate(outMat, part, 0f, 0f, sway)
            }
            PartRole.COAT_TAIL -> {
                val sway = -hairSway * 0.38f + if (singing) alt * 6.0f else 0f
                val flutter = 4f + speedNorm * 16f + abs(sin(timeSec * 2.2f)) * 4f
                pivotRotate(outMat, part, flutter, 0f, sway)
            }
            else -> Unit
        }
    }

    private fun pivotRotate(m: FloatArray, part: MeshPart, rx: Float, ry: Float, rz: Float) {
        Matrix.translateM(m, 0, part.pivotX, part.pivotY, part.pivotZ)
        if (rx != 0f) Matrix.rotateM(m, 0, rx, 1f, 0f, 0f)
        if (ry != 0f) Matrix.rotateM(m, 0, ry, 0f, 1f, 0f)
        if (rz != 0f) Matrix.rotateM(m, 0, rz, 0f, 0f, 1f)
        Matrix.translateM(m, 0, -part.pivotX, -part.pivotY, -part.pivotZ)
    }

    private fun uploadAsset(asset: Model3DAsset, out: MutableList<GpuPart>) {
        val texCache = HashMap<Int, Int>()
        for (part in asset.parts) {
            if (part.vertexCount == 0) continue
            val posVbo = createFloatVbo(part.positions)
            val normVbo = createFloatVbo(part.normals)
            val hasUv = part.texCoords.isNotEmpty() && part.textureBytes != null
            val uvVbo = if (hasUv) createFloatVbo(part.texCoords) else 0
            val texId = if (hasUv) {
                val key = part.textureBytes.hashCode()
                texCache.getOrPut(key) { uploadTexture(part.textureBytes!!) }
            } else 0
            out.add(GpuPart(part, posVbo, normVbo, uvVbo, texId, texId != 0))
        }
    }

    private fun createFloatVbo(data: FloatArray): Int {
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        val fb: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ids[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, fb, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        return ids[0]
    }

    private fun uploadTexture(bytes: ByteArray): Int {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) sample *= 2
            val bmp: Bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }) ?: return 0

            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
            bmp.recycle()
            ids[0]
        }.getOrDefault(0)
    }

    private fun releaseGpuParts(parts: MutableList<GpuPart>) {
        val bufs = ArrayList<Int>()
        val texs = HashSet<Int>()
        for (p in parts) {
            if (p.posVbo != 0) bufs.add(p.posVbo)
            if (p.normVbo != 0) bufs.add(p.normVbo)
            if (p.uvVbo != 0) bufs.add(p.uvVbo)
            if (p.texId != 0) texs.add(p.texId)
        }
        if (bufs.isNotEmpty()) {
            val arr = bufs.toIntArray()
            GLES20.glDeleteBuffers(arr.size, arr, 0)
        }
        if (texs.isNotEmpty()) {
            val arr = texs.toIntArray()
            GLES20.glDeleteTextures(arr.size, arr, 0)
        }
        parts.clear()
    }

    private fun compileProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val link = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, link, 0)
        if (link[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(prog)
            GLES20.glDeleteProgram(prog)
            throw RuntimeException("Shader link error: $log")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val sh = GLES20.glCreateShader(type)
        GLES20.glShaderSource(sh, src)
        GLES20.glCompileShader(sh)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(sh, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(sh)
            GLES20.glDeleteShader(sh)
            throw RuntimeException("Shader compile error: $log")
        }
        return sh
    }

    companion object {
        private const val TOON_VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNorm;
            attribute vec2 aUv;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vUv;
            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                vNormal = normalize((uModel * vec4(aNorm, 0.0)).xyz);
                vUv = aUv;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val TOON_FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec4 uColor;
            uniform float uSpec;
            uniform float uMetal;
            uniform float uHairSheen;
            uniform float uUnlit;
            uniform float uHasTex;
            uniform sampler2D uTex;
            uniform vec3 uCamPos;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vUv;
            void main() {
                vec4 base = uColor;
                if (uHasTex > 0.5) {
                    base = texture2D(uTex, vUv) * uColor;
                }
                if (base.a < 0.15) discard;
                if (uUnlit > 0.5) {
                    gl_FragColor = base;
                    return;
                }
                vec3 N = normalize(vNormal);
                vec3 L = normalize(vec3(0.42, 0.76, 0.62));
                vec3 V = normalize(uCamPos - vWorldPos);
                // Handle double-sided imported VRM/GLB skirts & bangs gracefully
                if (!gl_FrontFacing) N = -N;
                vec3 H = normalize(L + V);
                float ndl = dot(N, L) * 0.5 + 0.5;
                // Smooth Genshin-style warm-to-cool cel shading ramp
                float band1 = smoothstep(0.42, 0.50, ndl);
                float band2 = smoothstep(0.76, 0.84, ndl);
                vec3 shadowTint = vec3(0.60, 0.67, 0.90);
                vec3 midTint = vec3(0.91, 0.94, 1.00);
                vec3 litTint = vec3(1.06, 1.05, 1.04);
                vec3 toonLight = mix(shadowTint, midTint, band1);
                toonLight = mix(toonLight, litTint, band2);
                // Crisp specular (warmer & stronger for metallic gold trim)
                float rawSpec = pow(max(dot(N, H), 0.0), mix(24.0, 42.0, uMetal));
                float specBand = smoothstep(0.48, 0.58, rawSpec) * uSpec;
                vec3 specCol = mix(vec3(0.92, 0.97, 1.00), vec3(1.00, 0.90, 0.58), uMetal) * specBand;
                // Iconic anisotropic anime hair halo sheen band
                float hairBand = 0.0;
                if (uHairSheen > 0.5) {
                    float nyAbs = abs(N.y - 0.16);
                    float viewLit = max(dot(N, normalize(vec3(0.15, 0.35, 1.0))), 0.0);
                    hairBand = smoothstep(0.24, 0.06, nyAbs) * smoothstep(0.45, 0.78, viewLit) * 0.28;
                }
                // Crisp Hydro-cyan Fresnel silhouette rim light
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.2);
                vec3 rim = vec3(0.28, 0.86, 1.00) * smoothstep(0.32, 0.68, fresnel) * 0.44;
                vec3 col = base.rgb * toonLight + specCol + vec3(0.84, 0.94, 1.00) * hairBand + rim;
                gl_FragColor = vec4(col, base.a);
            }
        """

        private const val OUTLINE_VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform float uThickness;
            attribute vec3 aPos;
            attribute vec3 aNorm;
            void main() {
                vec3 inflated = aPos + normalize(aNorm) * uThickness;
                gl_Position = uMvp * vec4(inflated, 1.0);
            }
        """

        private const val OUTLINE_FRAGMENT_SHADER = """
            precision mediump float;
            void main() {
                gl_FragColor = vec4(0.05, 0.09, 0.25, 1.0);
            }
        """
    }
}
