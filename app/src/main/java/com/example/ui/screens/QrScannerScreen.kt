package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalGetImage::class)
@Composable
fun QrScannerScreen(
  onQrScanned: (String) -> Unit,
  onPickGalleryImage: (Uri) -> Unit,
  onClose: () -> Unit
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val haptic = LocalHapticFeedback.current
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion

  BackHandler { onClose() }

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var requestedOnce by remember { mutableStateOf(false) }
  var isTorchOn by remember { mutableStateOf(false) }
  var boundCamera by remember { mutableStateOf<Camera?>(null) }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    hasCameraPermission = granted
  }

  val galleryPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      onPickGalleryImage(uri)
    }
  }

  LaunchedEffect(Unit) {
    if (!hasCameraPermission && !requestedOnce) {
      requestedOnce = true
      permissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val topPad = if (statusBarTop > 40.dp) statusBarTop + 8.dp else 44.dp

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black)
      .testTag("qr_scanner_screen")
  ) {
    if (hasCameraPermission) {
      val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
      val handledScan = remember { AtomicBoolean(false) }
      val barcodeScanner = remember {
        BarcodeScanning.getClient(
          BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
        )
      }
      val previewView = remember {
        PreviewView(context).apply {
          layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
          )
          scaleType = PreviewView.ScaleType.FILL_CENTER
        }
      }

      DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)
        var cameraProvider: ProcessCameraProvider? = null

        providerFuture.addListener({
          runCatching {
            val provider = providerFuture.get()
            cameraProvider = provider
            val preview = Preview.Builder().build().also {
              it.surfaceProvider = previewView.surfaceProvider
            }
            val analysis = ImageAnalysis.Builder()
              .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
              .build()
              .also { imageAnalysis ->
                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                  val mediaImage = imageProxy.image
                  if (mediaImage == null || handledScan.get()) {
                    imageProxy.close()
                    return@setAnalyzer
                  }
                  val inputImage = InputImage.fromMediaImage(
                    mediaImage,
                    imageProxy.imageInfo.rotationDegrees
                  )
                  barcodeScanner.process(inputImage)
                    .addOnSuccessListener { barcodes ->
                      val value = barcodes.firstNotNullOfOrNull { it.rawValue?.takeIf(String::isNotBlank) }
                      if (value != null && handledScan.compareAndSet(false, true)) {
                        previewView.post {
                          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                          onQrScanned(value)
                        }
                      }
                    }
                    .addOnCompleteListener {
                      imageProxy.close()
                    }
                }
              }

            provider.unbindAll()
            boundCamera = provider.bindToLifecycle(
              lifecycleOwner,
              CameraSelector.DEFAULT_BACK_CAMERA,
              preview,
              analysis
            )
          }
        }, mainExecutor)

        onDispose {
          runCatching { cameraProvider?.unbindAll() }
          runCatching { barcodeScanner.close() }
          runCatching { analysisExecutor.shutdown() }
        }
      }

      AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
      )

      // Sleek scan reticle with corner brackets & animated scan line
      val scanYFraction = if (reduceMotion) 0.5f else {
        val transition = rememberInfiniteTransition(label = "qr_scan_beam")
        val progress by transition.animateFloat(
          initialValue = 0.08f,
          targetValue = 0.92f,
          animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
          ),
          label = "qr_beam_y"
        )
        progress
      }

      Box(
        modifier = Modifier
          .align(Alignment.Center)
          .size(248.dp)
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val h = size.height
          val cornerLen = 28.dp.toPx()
          val radius = 20.dp.toPx()
          val stroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
          val accent = colors.accent

          val brackets = Path().apply {
            // Top-left
            moveTo(0f, cornerLen)
            lineTo(0f, radius)
            quadraticTo(0f, 0f, radius, 0f)
            lineTo(cornerLen, 0f)
            // Top-right
            moveTo(w - cornerLen, 0f)
            lineTo(w - radius, 0f)
            quadraticTo(w, 0f, w, radius)
            lineTo(w, cornerLen)
            // Bottom-right
            moveTo(w, h - cornerLen)
            lineTo(w, h - radius)
            quadraticTo(w, h, w - radius, h)
            lineTo(w - cornerLen, h)
            // Bottom-left
            moveTo(cornerLen, h)
            lineTo(radius, h)
            quadraticTo(0f, h, 0f, h - radius)
            lineTo(0f, h - cornerLen)
          }
          drawPath(brackets, color = accent, style = stroke)

          val beamY = h * scanYFraction
          drawLine(
            color = accent.copy(alpha = 0.85f),
            start = Offset(14.dp.toPx(), beamY),
            end = Offset(w - 14.dp.toPx(), beamY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
          )
        }
      }
    } else {
      // Camera permission fallback card with Gallery QR option
      Column(
        modifier = Modifier
          .align(Alignment.Center)
          .padding(horizontal = 28.dp)
          .clip(RoundedCornerShape(26.dp))
          .background(colors.surface)
          .border(1.dp, colors.cardBorder, RoundedCornerShape(26.dp))
          .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(colors.accentContainer),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.QrCodeOutline(tint = colors.onAccentContainer, size = 24.dp)
        }
        Text(
          text = "Camera Access Needed",
          style = VeilTextStyles.cardTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
          color = colors.text,
          textAlign = TextAlign.Center
        )
        Text(
          text = "Allow camera access to scan Veil QR notes offline, or pick a QR image from your gallery.",
          style = VeilTextStyles.cardBody.copy(fontSize = 13.5.sp),
          color = colors.muted,
          textAlign = TextAlign.Center
        )
        Button(
          onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
          modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .testTag("qr_request_camera_button"),
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = colors.onAccent
          )
        ) {
          Text("Allow Camera", style = VeilTextStyles.cardTitle.copy(fontWeight = FontWeight.SemiBold))
        }
      }
    }

    // Top controls: Close · Title · Flash
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(top = topPad, start = 16.dp, end = 16.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .background(Color.Black.copy(alpha = 0.55f))
          .tactilePress(scaleDown = 0.9f, hapticOnClick = true, role = Role.Button, onClick = onClose)
          .semantics { contentDescription = "Close scanner" }
          .testTag("qr_scanner_close_button"),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.Close(tint = Color.White, size = 18.dp)
      }

      Text(
        text = "Scan Veil QR",
        style = VeilTextStyles.cardTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        color = Color.White
      )

      if (hasCameraPermission && boundCamera?.cameraInfo?.hasFlashUnit() == true) {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (isTorchOn) colors.accent else Color.Black.copy(alpha = 0.55f))
            .tactilePress(scaleDown = 0.9f, hapticOnClick = true, role = Role.Button) {
              val next = !isTorchOn
              isTorchOn = next
              boundCamera?.cameraControl?.enableTorch(next)
            }
            .semantics { contentDescription = if (isTorchOn) "Turn flash off" else "Turn flash on" }
            .testTag("qr_scanner_torch_button"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.SparklesOutline(tint = if (isTorchOn) colors.onAccent else Color.White, size = 20.dp)
        }
      } else {
        Spacer(modifier = Modifier.size(48.dp))
      }
    }

    // Bottom hint + Pick QR from Gallery pill
    Column(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(horizontal = 24.dp, vertical = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Text(
        text = "Works 100% offline for Veil QR & text codes",
        style = VeilTextStyles.meta.copy(fontSize = 12.5.sp),
        color = Color.White.copy(alpha = 0.85f),
        textAlign = TextAlign.Center
      )
      Row(
        modifier = Modifier
          .height(48.dp)
          .clip(RoundedCornerShape(24.dp))
          .background(colors.surface.copy(alpha = 0.95f))
          .border(1.dp, colors.cardBorder, RoundedCornerShape(24.dp))
          .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
            galleryPickerLauncher.launch(
              PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
          }
          .padding(horizontal = 20.dp)
          .testTag("qr_scanner_gallery_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        VeilIcons.ImageOutline(tint = colors.accent, size = 18.dp)
        Text(
          text = "Pick QR from Gallery",
          style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
          color = colors.text
        )
      }
    }
  }
}
