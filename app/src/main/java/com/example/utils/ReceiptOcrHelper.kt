package com.example.utils

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import com.example.domain.model.CurrencyCode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object ReceiptOcrHelper {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun recognizeReceiptFromUri(
        context: Context,
        uri: Uri,
        defaultCurrency: CurrencyCode = CurrencyCode.USD
    ): Result<ParsedReceiptResult> = withContext(Dispatchers.IO) {
        runCatching {
            val image = InputImage.fromFilePath(context, uri)
            val visionText = awaitTextRecognition(image)
            ReceiptParser.parse(visionText.text, defaultCurrency)
        }
    }

    @OptIn(ExperimentalGetImage::class)
    suspend fun recognizeReceiptFromImageProxy(
        imageProxy: ImageProxy,
        defaultCurrency: CurrencyCode = CurrencyCode.USD
    ): Result<ParsedReceiptResult> {
        return try {
            val mediaImage = imageProxy.image
                ?: return Result.failure(IllegalStateException("Camera image frame is null"))
            val inputImage = InputImage.fromMediaImage(
                mediaImage,
                imageProxy.imageInfo.rotationDegrees
            )
            val visionText = awaitTextRecognition(inputImage)
            Result.success(ReceiptParser.parse(visionText.text, defaultCurrency))
        } catch (t: Throwable) {
            Result.failure(t)
        } finally {
            imageProxy.close()
        }
    }

    private suspend fun awaitTextRecognition(image: InputImage): Text =
        suspendCancellableCoroutine { continuation ->
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (continuation.isActive) {
                        continuation.resume(result)
                    }
                }
                .addOnFailureListener { error ->
                    if (continuation.isActive) {
                        continuation.resumeWithException(error)
                    }
                }
        }
}
