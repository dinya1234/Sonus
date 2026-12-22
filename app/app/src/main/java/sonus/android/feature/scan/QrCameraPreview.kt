package sonus.android.feature.scan

import android.os.SystemClock
import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import sonus.android.R
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun QrCameraPreview(
    onCode: (String) -> Unit,
    onError: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val barcodeScanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build(),
        )
    }
    val cameraProvider = remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val enabledState = rememberUpdatedState(enabled)

    val previewLabel = stringResource(R.string.a11y_camera_preview)
    AndroidView(
        factory = { previewView },
        modifier = modifier.semantics { contentDescription = previewLabel },
    )

    LaunchedEffect(Unit) {
        var lastEmission = 0L
        try {
            val provider = withContext(Dispatchers.IO) {
                ProcessCameraProvider.getInstance(context).get()
            }
            cameraProvider.value = provider
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(ContextCompat.getMainExecutor(context)) { image ->
                analyzeFrame(image, barcodeScanner, enabledProvider = { enabledState.value }) { code ->
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastEmission >= SCAN_DEBOUNCE_MS) {
                        lastEmission = now
                        onCode(code)
                    }
                }
            }
            provider.unbindAll()
            provider.bindToLifecycle(
                lifecycleOwner,
                CameraSelector.DEFAULT_BACK_CAMERA,
                preview,
                analysis,
            )
        } catch (_: Exception) {
            onError()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraProvider.value?.unbindAll()
            barcodeScanner.close()
        }
    }
}

private fun analyzeFrame(
    image: ImageProxy,
    scanner: BarcodeScanner,
    enabledProvider: () -> Boolean,
    onCode: (String) -> Unit,
) {
    val mediaImage = image.image
    if (mediaImage == null || !enabledProvider()) {
        image.close()
        return
    }
    val inputImage = InputImage.fromMediaImage(mediaImage, image.imageInfo.rotationDegrees)
    scanner.process(inputImage)
        .addOnSuccessListener { barcodes ->
            if (enabledProvider()) {
                barcodes.firstOrNull()?.rawValue?.trim()?.takeIf { it.isNotEmpty() }?.let(onCode)
            }
        }
        .addOnCompleteListener { image.close() }
}

private const val SCAN_DEBOUNCE_MS = 1_500L
