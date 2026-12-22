package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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
import com.example.ui.theme.LocalMoodPalette
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/**
 * Full-screen in-app front camera preview built with CameraX.
 * Captures one photo, rotates it upright, resizes it to ~720 px wide, and returns JPEG bytes.
 */
@Composable
fun CameraScannerView(
    onPhotoCaptured: (ByteArray) -> Unit,
    onClose: () -> Unit,
    onCameraError: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = LocalMoodPalette.current
    val cameraOpenError = stringResource(R.string.camera_open_error)

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var isCapturing by remember { mutableStateOf(false) }

    // Pressing the system Back button returns cleanly to the main screen
    BackHandler { onClose() }

    // Bind front camera preview & capture use cases to the lifecycle
    DisposableEffect(lifecycleOwner, previewView) {
        val currentPreview = previewView ?: return@DisposableEffect onDispose {}
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var boundProvider: ProcessCameraProvider? = null

        providerFuture.addListener({
            runCatching {
                val cameraProvider = providerFuture.get()
                boundProvider = cameraProvider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = currentPreview.surfaceProvider
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_FRONT_CAMERA,
                    preview,
                    imageCapture,
                )
            }.onFailure {
                onCameraError(cameraOpenError)
                onClose()
            }
        }, executor)

        onDispose {
            boundProvider?.unbindAll()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Live CameraX preview surface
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

        // Subtle oval guide ring to help frame the face
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(width = 250.dp, height = 320.dp)
                .border(
                    width = 2.5.dp,
                    color = palette.primary.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(140.dp),
                ),
        )

        // Top close button
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .statusBarsPadding()
                .padding(16.dp)
                .align(Alignment.TopStart)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.52f))
                .testTag("close_camera_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.close_camera),
                tint = Color.White,
            )
        }

        // Bottom hint and Capture button
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 28.dp),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.58f),
                shape = CircleShape,
            ) {
                Text(
                    text = stringResource(R.string.camera_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            Button(
                onClick = {
                    if (isCapturing) return@Button
                    isCapturing = true
                    imageCapture.takePicture(
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                val jpegBytes = imageProxyToUprightJpeg(image, targetWidth = 720)
                                image.close()
                                isCapturing = false
                                if (jpegBytes != null) {
                                    onPhotoCaptured(jpegBytes)
                                } else {
                                    onCameraError("Could not process captured photo. Please try again.")
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                isCapturing = false
                                onCameraError(exception.localizedMessage ?: "Failed to capture photo.")
                            }
                        },
                    )
                },
                enabled = !isCapturing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primary,
                    contentColor = palette.onPrimary,
                ),
                shape = CircleShape,
                modifier = Modifier
                    .height(60.dp)
                    .fillMaxWidth(0.75f)
                    .testTag("capture_photo_button"),
            ) {
                if (isCapturing) {
                    CircularProgressIndicator(
                        color = palette.onPrimary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = stringResource(R.string.capture_photo),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

/**
 * Converts a CameraX ImageProxy to an upright Bitmap, resizes it to roughly 720 px wide,
 * and compresses it to JPEG bytes ready to upload to /detect.
 */
private fun imageProxyToUprightJpeg(image: ImageProxy, targetWidth: Int): ByteArray? {
    return runCatching {
        val rawBitmap = image.toBitmap()
        val rotation = image.imageInfo.rotationDegrees.toFloat()

        // Rotate upright if the camera sensor delivered a rotated frame
        val uprightBitmap = if (rotation != 0f) {
            val matrix = Matrix().apply { postRotate(rotation) }
            Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                .also { if (it !== rawBitmap) rawBitmap.recycle() }
        } else {
            rawBitmap
        }

        // Resize proportionally to targetWidth (around 720 px wide) so uploads stay fast
        val finalBitmap = if (uprightBitmap.width > targetWidth) {
            val ratio = targetWidth.toFloat() / uprightBitmap.width.toFloat()
            val targetHeight = (uprightBitmap.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(uprightBitmap, targetWidth, targetHeight, true)
                .also { if (it !== uprightBitmap) uprightBitmap.recycle() }
        } else {
            uprightBitmap
        }

        ByteArrayOutputStream().use { out ->
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            finalBitmap.recycle()
            out.toByteArray()
        }
    }.getOrNull()
}
