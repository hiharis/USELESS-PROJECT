package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.FaceMeasureAnalyzer
import com.example.data.FaceMeasurements
import com.example.data.ScanMode
import com.example.ui.theme.LocalMoodPalette
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

private const val COLLECT_DURATION_MS = 2_000L
private const val NO_FACE_TIMEOUT_MS = 6_000L
private const val TICK_MS = 50L
private val FaceLockedGreen = Color(0xFF4CE0A8)

/**
 * Full-screen front-camera analyzer using CameraX + bundled ML Kit Face Detection.
 * Collects 2 seconds of valid face frames, averages their normalized measurements,
 * and sends the result to Python mood.py (calibrate or detect).
 */
@Composable
fun CameraScannerView(
    mode: ScanMode,
    onMeasurementsCaptured: (FaceMeasurements, Int) -> Unit,
    onClose: () -> Unit,
    onCameraError: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = LocalMoodPalette.current
    val cameraOpenError = stringResource(R.string.camera_open_error)
    val noFaceMessage = stringResource(R.string.no_face_found)

    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    val collectedFrames = remember { mutableStateListOf<FaceMeasurements>() }
    var frameCount by remember { mutableIntStateOf(0) }
    var faceCurrentlyVisible by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var finished by remember { mutableStateOf(false) }
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 80),
        label = "scanProgress",
    )

    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }

    val analyzer = remember {
        FaceMeasureAnalyzer { measurement ->
            mainExecutor.execute {
                if (finished) return@execute
                faceCurrentlyVisible = measurement != null
                if (measurement != null) {
                    collectedFrames.add(measurement)
                    frameCount = collectedFrames.size
                }
            }
        }
    }

    BackHandler { onClose() }

    // 2-second collection timer (starts once the first face frame arrives; times out if none found)
    LaunchedEffect(Unit) {
        val openedAt = System.currentTimeMillis()
        var firstFaceAt: Long? = null

        while (!finished) {
            val now = System.currentTimeMillis()
            if (collectedFrames.isNotEmpty()) {
                val start = firstFaceAt ?: now.also { firstFaceAt = it }
                val elapsed = now - start
                progress = (elapsed.toFloat() / COLLECT_DURATION_MS).coerceIn(0f, 1f)
                if (elapsed >= COLLECT_DURATION_MS) {
                    finished = true
                    val snapshot = collectedFrames.toList()
                    val averaged = FaceMeasurements.averageOf(snapshot)
                    onMeasurementsCaptured(averaged, snapshot.size)
                    return@LaunchedEffect
                }
            } else if (now - openedAt >= NO_FACE_TIMEOUT_MS) {
                finished = true
                onCameraError(noFaceMessage)
                return@LaunchedEffect
            }
            delay(TICK_MS)
        }
    }

    // Bind CameraX Preview + ImageAnalysis (front camera)
    DisposableEffect(lifecycleOwner, previewView) {
        val currentPreview = previewView ?: return@DisposableEffect onDispose {}
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var boundProvider: ProcessCameraProvider? = null

        providerFuture.addListener({
            runCatching {
                val cameraProvider = providerFuture.get()
                boundProvider = cameraProvider

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = currentPreview.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also {
                        it.setAnalyzer(analyzerExecutor, analyzer)
                    }

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_FRONT_CAMERA,
                    preview,
                    analysis,
                )
            }.onFailure { error ->
                if (!finished) {
                    finished = true
                    onCameraError(error.localizedMessage ?: cameraOpenError)
                }
            }
        }, mainExecutor)

        onDispose {
            boundProvider?.unbindAll()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            finished = true
            analyzer.close()
            analyzerExecutor.shutdown()
        }
    }

    val ovalColor = if (faceCurrentlyVisible) FaceLockedGreen else palette.primary.copy(alpha = 0.8f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    previewView = this
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Face guide oval (turns green when ML Kit sees a face with contours)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(width = 250.dp, height = 320.dp)
                .border(
                    width = 3.dp,
                    color = ovalColor,
                    shape = RoundedCornerShape(140.dp),
                ),
        )

        // Top bar: Close button + Mode badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .align(Alignment.TopCenter),
        ) {
            IconButton(
                onClick = {
                    finished = true
                    onClose()
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.56f))
                    .testTag("close_camera_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.close_camera),
                    tint = Color.White,
                )
            }

            Surface(
                color = Color.Black.copy(alpha = 0.62f),
                shape = CircleShape,
                modifier = Modifier.border(1.dp, palette.primary.copy(alpha = 0.55f), CircleShape),
            ) {
                Text(
                    text = if (mode == ScanMode.CALIBRATE) "NEUTRAL CALIBRATION" else "2s MOOD SCAN",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.primary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }

            Spacer(Modifier.width(48.dp))
        }

        // Bottom live status + progress bar
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ovalColor.copy(alpha = 0.4f), RoundedCornerShape(22.dp)),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(ovalColor),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (frameCount == 0) {
                                stringResource(R.string.camera_no_face_yet)
                            } else {
                                stringResource(R.string.camera_face_locked, frameCount)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (mode == ScanMode.CALIBRATE) {
                            stringResource(R.string.camera_calibrate_hint)
                        } else {
                            stringResource(R.string.camera_scan_hint)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        color = ovalColor,
                        trackColor = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                    )
                }
            }
        }
    }
}
