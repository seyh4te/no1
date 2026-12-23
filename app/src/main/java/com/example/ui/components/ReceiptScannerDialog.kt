package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.domain.model.CurrencyCode
import com.example.ui.theme.LocalMoneyColors
import com.example.utils.CurrencyUtils
import com.example.utils.DateUtils
import com.example.utils.ParsedReceiptResult
import com.example.utils.ReceiptOcrHelper
import kotlinx.coroutines.launch

@Composable
fun ReceiptScannerDialog(
    defaultCurrency: CurrencyCode,
    onDismiss: () -> Unit,
    onApplyReceipt: (ParsedReceiptResult) -> Unit,
    onBeforeExternalPicker: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val moneyColors = LocalMoneyColors.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraUnavailable by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var parsedResult by remember { mutableStateOf<ParsedReceiptResult?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasCameraPermission = granted }
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                isProcessing = true
                errorText = null
                scope.launch {
                    val result = ReceiptOcrHelper.recognizeReceiptFromUri(context, uri, defaultCurrency)
                    isProcessing = false
                    result.fold(
                        onSuccess = { parsed ->
                            if (parsed.rawText.isBlank()) {
                                errorText = context.getString(R.string.receipt_scan_failed)
                            } else {
                                parsedResult = parsed
                            }
                        },
                        onFailure = {
                            errorText = context.getString(R.string.receipt_scan_failed)
                        }
                    )
                }
            }
        }
    )

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    DisposableEffect(hasCameraPermission, previewView, parsedResult, lifecycleOwner) {
        var cameraProvider: ProcessCameraProvider? = null
        if (hasCameraPermission && previewView != null && parsedResult == null) {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener(
                {
                    runCatching {
                        val provider = future.get()
                        cameraProvider = provider
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView?.surfaceProvider
                        }
                        val capture = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .build()
                        val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        } else {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        }
                        provider.unbindAll()
                        val camera = provider.bindToLifecycle(
                            lifecycleOwner,
                            selector,
                            preview,
                            capture
                        )
                        boundCamera = camera
                        imageCapture = capture
                        cameraUnavailable = false
                    }.onFailure {
                        cameraUnavailable = true
                    }
                },
                ContextCompat.getMainExecutor(context)
            )
        }
        onDispose {
            runCatching {
                boundCamera?.cameraControl?.enableTorch(false)
                cameraProvider?.unbindAll()
            }
            boundCamera = null
            imageCapture = null
            torchEnabled = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.receipt_scanner_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.receipt_scanner_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = moneyColors.textSecondary
                            )
                        }
                        if (boundCamera?.cameraInfo?.hasFlashUnit() == true && parsedResult == null) {
                            IconButton(
                                onClick = {
                                    val next = !torchEnabled
                                    torchEnabled = next
                                    boundCamera?.cameraControl?.enableTorch(next)
                                }
                            ) {
                                Icon(
                                    imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                    contentDescription = "Flash",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("receipt_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.action_close),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    // Main Viewport: Preview, Permission Request, or Extracted Results
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        val currentParsed = parsedResult
                        when {
                            currentParsed != null -> {
                                ExtractedReceiptPreviewCard(
                                    parsed = currentParsed,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp)
                                )
                            }
                            !hasCameraPermission -> {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.receipt_camera_permission_title),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = stringResource(R.string.receipt_camera_permission_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = moneyColors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(
                                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    ) {
                                        Text(stringResource(R.string.receipt_allow_camera))
                                    }
                                }
                            }
                            cameraUnavailable -> {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.receipt_no_camera_available),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = moneyColors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            else -> {
                                AndroidView(
                                    factory = { ctx ->
                                        PreviewView(ctx).apply {
                                            scaleType = PreviewView.ScaleType.FILL_CENTER
                                            previewView = this
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Viewfinder frame overlay
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val padX = size.width * 0.09f
                                    val padY = size.height * 0.14f
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = 0.85f),
                                        topLeft = Offset(padX, padY),
                                        size = Size(size.width - padX * 2f, size.height - padY * 2f),
                                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                                        style = Stroke(width = 2.dp.toPx())
                                    )
                                }

                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(14.dp),
                                    shape = RoundedCornerShape(50),
                                    color = Color.Black.copy(alpha = 0.72f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.receipt_scan_hint),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        if (isProcessing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.65f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(color = Color.White)
                                    Text(
                                        text = stringResource(R.string.receipt_scanning_progress),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    if (errorText != null) {
                        Text(
                            text = errorText!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = moneyColors.expense
                        )
                    }

                    // Bottom Action Bar
                    val currentParsed = parsedResult
                    if (currentParsed != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    parsedResult = null
                                    errorText = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("receipt_retake_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, moneyColors.cardBorder)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.receipt_retake))
                            }
                            Button(
                                onClick = { onApplyReceipt(currentParsed) },
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(50.dp)
                                    .testTag("receipt_apply_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.receipt_apply_details))
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onBeforeExternalPicker()
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isProcessing,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("receipt_pick_photo_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, moneyColors.cardBorder)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.receipt_pick_photo))
                            }

                            Button(
                                onClick = {
                                    val capture = imageCapture
                                    if (capture == null || !hasCameraPermission || cameraUnavailable) {
                                        if (!hasCameraPermission) {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                        return@Button
                                    }
                                    isProcessing = true
                                    errorText = null
                                    capture.takePicture(
                                        ContextCompat.getMainExecutor(context),
                                        object : ImageCapture.OnImageCapturedCallback() {
                                            override fun onCaptureSuccess(image: ImageProxy) {
                                                scope.launch {
                                                    val res = ReceiptOcrHelper.recognizeReceiptFromImageProxy(
                                                        imageProxy = image,
                                                        defaultCurrency = defaultCurrency
                                                    )
                                                    isProcessing = false
                                                    res.fold(
                                                        onSuccess = { parsed ->
                                                            if (parsed.rawText.isBlank()) {
                                                                errorText = context.getString(R.string.receipt_scan_failed)
                                                            } else {
                                                                parsedResult = parsed
                                                            }
                                                        },
                                                        onFailure = {
                                                            errorText = context.getString(R.string.receipt_scan_failed)
                                                        }
                                                    )
                                                }
                                            }

                                            override fun onError(exception: ImageCaptureException) {
                                                isProcessing = false
                                                errorText = context.getString(R.string.receipt_scan_failed)
                                            }
                                        }
                                    )
                                },
                                enabled = hasCameraPermission && !cameraUnavailable && !isProcessing,
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(52.dp)
                                    .testTag("receipt_capture_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.receipt_capture_scan))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtractedReceiptPreviewCard(
    parsed: ParsedReceiptResult,
    modifier: Modifier = Modifier
) {
    val moneyColors = LocalMoneyColors.current
    val notDetected = stringResource(R.string.receipt_not_detected)
    val amountDisplay = parsed.amountMinor?.let {
        CurrencyUtils.formatMoney(it, parsed.currency)
    } ?: notDetected
    val dateDisplay = parsed.dateMillis?.let { DateUtils.formatDate(it) } ?: notDetected
    val merchantDisplay = parsed.merchantTitle ?: notDetected

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.receipt_result_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )

        MyMoneyCard {
            ReceiptFieldRow(
                label = stringResource(R.string.receipt_detected_amount),
                value = amountDisplay
            )
            Spacer(modifier = Modifier.height(10.dp))
            ReceiptFieldRow(
                label = stringResource(R.string.receipt_detected_date),
                value = dateDisplay
            )
            Spacer(modifier = Modifier.height(10.dp))
            ReceiptFieldRow(
                label = stringResource(R.string.receipt_detected_merchant),
                value = merchantDisplay
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(16.dp),
            color = moneyColors.cardElevated,
            border = BorderStroke(1.dp, moneyColors.cardBorder)
        ) {
            Text(
                text = parsed.rawText.trim().take(600),
                style = MaterialTheme.typography.bodySmall,
                color = moneyColors.textSecondary,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            )
        }
    }
}

@Composable
private fun ReceiptFieldRow(label: String, value: String) {
    val moneyColors = LocalMoneyColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = moneyColors.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
