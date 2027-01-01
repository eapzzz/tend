package io.github.eapzzz.tend.ui.wake

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import android.util.Size
import androidx.activity.compose.LocalActivity
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.viewfinder.core.ImplementationMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.ReaderException
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import kotlinx.coroutines.awaitCancellation

fun mayLook(context: Context) = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/** The camera, reading any code it sees. Nothing is stored or sent. */
@Composable
fun Scanner(torch: Boolean, modifier: Modifier = Modifier, onBlind: () -> Unit = {}, onCode: (text: String, square: Boolean) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val found by rememberUpdatedState(onCode)
    var request by remember { mutableStateOf<SurfaceRequest?>(null) }
    var camera by remember { mutableStateOf<androidx.camera.core.Camera?>(null) }
    val work = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) { onDispose { work.shutdown() } }
    LaunchedEffect(owner) {
        val provider = try { ProcessCameraProvider.awaitInstance(context) } catch (e: Exception) { onBlind(); return@LaunchedEffect }
        val preview = Preview.Builder().build().apply { setSurfaceProvider { request = it } }
        val reader = Codes()
        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).setResolutionSelector(SHARP).build().apply {
            setAnalyzer(work) { image -> image.use(reader::read)?.let { (text, square) -> context.mainExecutor.execute { found(text, square) } } }
        }
        try {
            camera = provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            // The stripes on a tube of toothpaste are 3 cm wide, and closer than a hand the picture is blurred.
            camera?.let { it.cameraControl.setZoomRatio(minOf(2f, it.cameraInfo.zoomState.value?.maxZoomRatio ?: 1f)) }
            awaitCancellation()
        } catch (e: IllegalArgumentException) { onBlind() } finally { provider.unbind(preview, analysis) }
    }
    LaunchedEffect(camera, torch) { camera?.cameraControl?.enableTorch(torch) }
    // The embedded kind can be cut to any shape.
    request?.let { CameraXViewfinder(it, modifier, implementationMode = ImplementationMode.EMBEDDED) }
}

private val SHARP = ResolutionSelector.Builder().setResolutionStrategy(ResolutionStrategy(Size(1920, 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)).build()

/** Finds a code in the square the owner sees: squares and stripes, upright or lying. */
private class Codes {
    private val reader = MultiFormatReader().apply { setHints(mapOf(DecodeHintType.TRY_HARDER to true)) }

    fun read(image: ImageProxy): Pair<String, Boolean>? {
        val plane = image.planes[0]
        val n = minOf(image.width, image.height)
        val grey = ByteArray(n * n)
        val row = plane.buffer
        for (y in 0 until n) { row.position((y + (image.height - n) / 2) * plane.rowStride + (image.width - n) / 2); row.get(grey, y * n, n) }
        // Stripes are only read along a row, and a phone held upright sees them along a column.
        val turned = ByteArray(n * n) { i -> grey[(n - 1 - i % n) * n + i / n] }
        return find(grey, n) ?: find(turned, n)
    }

    private fun find(grey: ByteArray, n: Int): Pair<String, Boolean>? = try {
        reader.decodeWithState(BinaryBitmap(HybridBinarizer(PlanarYUVLuminanceSource(grey, n, n, 0, 0, n, n, false)))).let { it.text to (it.barcodeFormat in SQUARE) }
    } catch (_: ReaderException) { null } finally { reader.reset() }

    private companion object { val SQUARE = setOf(BarcodeFormat.QR_CODE, BarcodeFormat.DATA_MATRIX, BarcodeFormat.AZTEC, BarcodeFormat.MAXICODE) }
}

fun hasTags(context: Context) = NfcAdapter.getDefaultAdapter(context) != null

/** Reads the number of a tag held to the phone, while this is on screen. Null when the thing makes up a new number each time. */
@Composable
fun TagReader(onTag: (String?) -> Unit) {
    val activity: Activity = LocalActivity.current ?: return
    val found by rememberUpdatedState(onTag)
    LifecycleResumeEffect(activity) {
        val nfc = NfcAdapter.getDefaultAdapter(activity)
        val kinds = NfcAdapter.FLAG_READER_NFC_A or NfcAdapter.FLAG_READER_NFC_B or NfcAdapter.FLAG_READER_NFC_F or NfcAdapter.FLAG_READER_NFC_V or NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK or NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS
        nfc?.enableReaderMode(activity, { tag ->
            val id = tag.id
            // Phones and bank cards answer with a passing number, which starts with 08.
            val lasting = id.isNotEmpty() && !(id.size == 4 && id[0] == 0x08.toByte())
            activity.runOnUiThread { found(if (lasting) id.joinToString("") { "%02x".format(it) } else null) }
        }, kinds, null)
        onPauseOrDispose { runCatching { nfc?.disableReaderMode(activity) } }
    }
}
