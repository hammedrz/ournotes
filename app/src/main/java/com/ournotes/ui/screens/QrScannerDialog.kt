package com.ournotes.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.ournotes.R
import com.ournotes.data.api.PairingConfig
import com.ournotes.data.api.QrPairingParser
import java.util.concurrent.Executors

@Composable
fun QrScannerDialog(
    onDismiss: () -> Unit,
    onPairingSuccess: (PairingConfig) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionAttempted by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionAttempted = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var hasCompletedPairing by remember { mutableStateOf(false) }

    // Clear transient scan errors after 2.5 seconds so the user can keep scanning
    LaunchedEffect(scanError) {
        if (scanError != null) {
            kotlinx.coroutines.delay(2500)
            scanError = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (hasCameraPermission) {
                QrCameraPreview(
                    torchEnabled = torchEnabled,
                    onFlashAvailable = { available -> hasFlashUnit = available },
                    onQrScanned = { rawText ->
                        if (hasCompletedPairing) return@QrCameraPreview
                        val result = QrPairingParser.parse(rawText)
                        if (result.isSuccess) {
                            hasCompletedPairing = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onPairingSuccess(result.getOrThrow())
                        } else {
                            scanError = result.exceptionOrNull()?.message
                                ?: "Not an ournotes pairing QR code"
                        }
                    },
                    onCameraError = { message ->
                        scanError = message
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Viewfinder scrim and corner brackets
                ScannerViewfinderOverlay(
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CameraPermissionFallback(
                    permissionAttempted = permissionAttempted,
                    onRequestPermission = {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onOpenSettings = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                )
            }

            // Top overlay controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.48f),
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close scanner")
                }

                if (hasCameraPermission && hasFlashUnit) {
                    IconButton(
                        onClick = { torchEnabled = !torchEnabled },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = Color.Black.copy(alpha = 0.48f),
                            contentColor = if (torchEnabled) MaterialTheme.colorScheme.primary else Color.White
                        )
                    ) {
                        Icon(
                            painter = painterResource(
                                if (torchEnabled) R.drawable.ic_flash_on else R.drawable.ic_flash_off
                            ),
                            contentDescription = if (torchEnabled) "Turn off flashlight" else "Turn on flashlight"
                        )
                    }
                }
            }

            // Bottom instruction / error banner
            if (hasCameraPermission) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (scanError != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = scanError ?: "",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.62f),
                        contentColor = Color.White
                    ) {
                        Text(
                            text = "Point at your server's Quick Pair QR code",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraPermissionFallback(
    permissionAttempted: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_qr_code_scanner),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(
                text = "Camera access needed",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Allow camera access to scan the Quick Pair QR code from your ournotes server.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Button(onClick = onRequestPermission) {
                Text("Allow camera")
            }
            if (permissionAttempted) {
                TextButton(onClick = onOpenSettings) {
                    Text("Open app settings")
                }
            }
        }
    }
}

@Composable
private fun ScannerViewfinderOverlay(
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cutoutSize = (minOf(size.width, size.height) * 0.68f).coerceAtMost(320.dp.toPx())
        val left = (size.width - cutoutSize) / 2f
        val top = (size.height - cutoutSize) / 2f - 24.dp.toPx()
        val cornerRadius = 24.dp.toPx()

        val cutoutPath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(Offset(left, top), Size(cutoutSize, cutoutSize)),
                    cornerRadius = CornerRadius(cornerRadius, cornerRadius)
                )
            )
        }

        clipPath(cutoutPath, clipOp = ClipOp.Difference) {
            drawRect(color = Color.Black.copy(alpha = 0.56f))
        }

        val strokeWidth = 3.dp.toPx()
        val bracketLen = 28.dp.toPx()
        val r = cornerRadius

        // Draw four rounded corner brackets around the viewfinder cutout
        val right = left + cutoutSize
        val bottom = top + cutoutSize
        val bracketColor = Color.White.copy(alpha = 0.92f)

        // Top-left
        drawPath(
            path = Path().apply {
                moveTo(left, top + bracketLen)
                lineTo(left, top + r)
                arcTo(
                    rect = Rect(left, top, left + 2 * r, top + 2 * r),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(left + bracketLen, top)
            },
            color = bracketColor,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
        // Top-right
        drawPath(
            path = Path().apply {
                moveTo(right - bracketLen, top)
                lineTo(right - r, top)
                arcTo(
                    rect = Rect(right - 2 * r, top, right, top + 2 * r),
                    startAngleDegrees = 270f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(right, top + bracketLen)
            },
            color = bracketColor,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
        // Bottom-left
        drawPath(
            path = Path().apply {
                moveTo(left, bottom - bracketLen)
                lineTo(left, bottom - r)
                arcTo(
                    rect = Rect(left, bottom - 2 * r, left + 2 * r, bottom),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = -90f,
                    forceMoveTo = false
                )
                lineTo(left + bracketLen, bottom)
            },
            color = bracketColor,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
        // Bottom-right
        drawPath(
            path = Path().apply {
                moveTo(right - bracketLen, bottom)
                lineTo(right - r, bottom)
                arcTo(
                    rect = Rect(right - 2 * r, bottom - 2 * r, right, bottom),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = -90f,
                    forceMoveTo = false
                )
                lineTo(right, bottom - bracketLen)
            },
            color = bracketColor,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )

        // Subtle inner border in rosewood primary
        drawRoundRect(
            color = accentColor.copy(alpha = 0.45f),
            topLeft = Offset(left, top),
            size = Size(cutoutSize, cutoutSize),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}

@Composable
private fun QrCameraPreview(
    torchEnabled: Boolean,
    onFlashAvailable: (Boolean) -> Unit,
    onQrScanned: (String) -> Unit,
    onCameraError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentOnQrScanned by rememberUpdatedState(onQrScanned)
    val currentOnFlashAvailable by rememberUpdatedState(onFlashAvailable)
    val currentOnCameraError by rememberUpdatedState(onCameraError)

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(boundCamera, torchEnabled) {
        boundCamera?.let { camera ->
            if (camera.cameraInfo.hasFlashUnit()) {
                camera.cameraControl.enableTorch(torchEnabled)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var cameraProvider: ProcessCameraProvider? = null

        val listener = Runnable {
            try {
                val provider = cameraProviderFuture.get()
                cameraProvider = provider

                val preview = Preview.Builder().build().apply {
                    surfaceProvider = previewView.surfaceProvider
                }

                val analyzer = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .apply {
                        setAnalyzer(
                            analysisExecutor,
                            QrCodeAnalyzer { decoded ->
                                mainExecutor.execute {
                                    currentOnQrScanned(decoded)
                                }
                            }
                        )
                    }

                provider.unbindAll()
                val camera = provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analyzer
                )
                boundCamera = camera
                currentOnFlashAvailable(camera.cameraInfo.hasFlashUnit())
            } catch (e: Exception) {
                currentOnCameraError(e.localizedMessage ?: "Unable to start camera")
            }
        }

        cameraProviderFuture.addListener(listener, mainExecutor)

        onDispose {
            try {
                cameraProvider?.unbindAll()
            } catch (_: Exception) {
            }
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

internal class QrCodeAnalyzer(
    private val onQrDetected: (String) -> Unit
) : ImageAnalysis.Analyzer {

    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true,
                DecodeHintType.ALSO_INVERTED to true
            )
        )
    }

    private var lastDecodedText: String? = null
    private var lastDecodedTimeMs: Long = 0L

    override fun analyze(imageProxy: ImageProxy) {
        try {
            val plane = imageProxy.planes.firstOrNull() ?: return
            val buffer = plane.buffer
            val width = imageProxy.width
            val height = imageProxy.height
            if (width <= 0 || height <= 0) return

            val rowStride = plane.rowStride
            val pixelStride = plane.pixelStride
            val yBytes = ByteArray(width * height)

            if (pixelStride == 1 && rowStride == width && buffer.remaining() >= width * height) {
                buffer.get(yBytes, 0, width * height)
            } else {
                val rowBuffer = ByteArray(rowStride)
                for (row in 0 until height) {
                    val remaining = buffer.remaining()
                    if (remaining < width) return
                    val toRead = minOf(rowStride, remaining)
                    buffer.get(rowBuffer, 0, toRead)
                    if (pixelStride == 1) {
                        System.arraycopy(rowBuffer, 0, yBytes, row * width, width)
                    } else {
                        for (col in 0 until width) {
                            val idx = col * pixelStride
                            if (idx >= toRead) return
                            yBytes[row * width + col] = rowBuffer[idx]
                        }
                    }
                }
            }

            val source = PlanarYUVLuminanceSource(
                yBytes,
                width,
                height,
                0,
                0,
                width,
                height,
                false
            )
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val result = reader.decodeWithState(bitmap)
            val text = result.text ?: return

            val now = System.currentTimeMillis()
            if (text != lastDecodedText || now - lastDecodedTimeMs > 1500L) {
                lastDecodedText = text
                lastDecodedTimeMs = now
                onQrDetected(text)
            }
        } catch (_: NotFoundException) {
            // No QR code found in this frame; continue scanning
        } catch (_: Exception) {
            // Ignore transient decode errors on malformed/partial frames
        } finally {
            reader.reset()
            imageProxy.close()
        }
    }
}
