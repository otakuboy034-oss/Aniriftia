package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.domain.WallpaperUtils
import com.example.ui.theme.CosmicSurface2
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

private val wallpaperHttpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
}

@Composable
fun WallpaperImage(
    imageUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val cleanUrl = imageUrl?.trim().orEmpty()
    val decodedBitmap = remember(cleanUrl) {
        if (cleanUrl.startsWith("data:image/")) {
            runCatching {
                val base64Part = cleanUrl.substringAfter("base64,", "")
                if (base64Part.isBlank()) null
                else {
                    val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }
            }.getOrNull()
        } else null
    }

    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(CosmicSurface2, ElectricBlue.copy(alpha = 0.18f))
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        when {
            decodedBitmap != null -> {
                Image(
                    bitmap = decodedBitmap,
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            }
            cleanUrl.startsWith("https://") -> {
                AsyncImage(
                    model = cleanUrl,
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Rounded.Wallpaper,
                    contentDescription = contentDescription,
                    tint = ElectricBlueSoft.copy(alpha = 0.7f)
                )
            }
        }
    }
}

suspend fun encodeWallpaperUriToDataUrl(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    val appContext = context.applicationContext
    val rawBitmap: Bitmap = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(appContext.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width.coerceAtLeast(1)
                val h = info.size.height.coerceAtLeast(1)
                val maxSide = maxOf(w, h)
                if (maxSide > 1080) {
                    val scale = 1080f / maxSide.toFloat()
                    decoder.setTargetSize(
                        (w * scale).roundToInt().coerceAtLeast(1),
                        (h * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            var sampleSize = 1
            val maxBound = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            while (maxBound / sampleSize > 1080) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            val rotation = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f

            if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else {
                decoded
            }
        }
    } catch (_: Exception) {
        return@withContext null
    }

    var currentBitmap = rawBitmap
    try {
        val targetMaxSides = intArrayOf(1080, 840, 640)
        val qualities = intArrayOf(82, 70, 58, 46, 36)
        for (targetSide in targetMaxSides) {
            val maxSide = maxOf(currentBitmap.width, currentBitmap.height).coerceAtLeast(1)
            val working = if (maxSide > targetSide) {
                val scale = targetSide.toFloat() / maxSide.toFloat()
                Bitmap.createScaledBitmap(
                    currentBitmap,
                    (currentBitmap.width * scale).roundToInt().coerceAtLeast(1),
                    (currentBitmap.height * scale).roundToInt().coerceAtLeast(1),
                    true
                )
            } else {
                currentBitmap
            }
            if (working != currentBitmap) {
                currentBitmap.recycle()
                currentBitmap = working
            }

            for (q in qualities) {
                val baos = ByteArrayOutputStream()
                currentBitmap.compress(Bitmap.CompressFormat.JPEG, q, baos)
                val dataUrl = "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                if (dataUrl.length <= 440_000) {
                    return@withContext dataUrl
                }
            }
        }
        null
    } finally {
        if (!currentBitmap.isRecycled) currentBitmap.recycle()
    }
}

suspend fun saveWallpaperToDevice(
    context: Context,
    imageUrl: String,
    title: String
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val cleanUrl = imageUrl.trim()
        val bytes: ByteArray
        val extension: String
        val mimeType: String

        if (cleanUrl.startsWith("data:image/")) {
            val header = cleanUrl.substringBefore(";base64,", "")
            val base64Part = cleanUrl.substringAfter("base64,", "")
            require(base64Part.isNotBlank()) { "Invalid image payload." }
            bytes = Base64.decode(base64Part, Base64.DEFAULT)
            when {
                header.contains("png", ignoreCase = true) -> {
                    extension = "png"
                    mimeType = "image/png"
                }
                header.contains("webp", ignoreCase = true) -> {
                    extension = "webp"
                    mimeType = "image/webp"
                }
                else -> {
                    extension = "jpg"
                    mimeType = "image/jpeg"
                }
            }
        } else {
            require(cleanUrl.startsWith("https://")) { "Only HTTPS wallpaper downloads are supported." }
            val request = Request.Builder().url(cleanUrl).build()
            val response = wallpaperHttpClient.newCall(request).execute()
            response.use { res ->
                require(res.isSuccessful) { "Download failed (HTTP ${res.code})." }
                val bodyBytes = res.body?.bytes() ?: throw IllegalStateException("Empty image response.")
                bytes = bodyBytes
                val ct = res.header("Content-Type").orEmpty().lowercase()
                when {
                    ct.contains("png") || cleanUrl.endsWith(".png", ignoreCase = true) -> {
                        extension = "png"
                        mimeType = "image/png"
                    }
                    ct.contains("webp") || cleanUrl.endsWith(".webp", ignoreCase = true) -> {
                        extension = "webp"
                        mimeType = "image/webp"
                    }
                    else -> {
                        extension = "jpg"
                        mimeType = "image/jpeg"
                    }
                }
            }
        }

        val fileName = "${WallpaperUtils.sanitizeFileName(title)}_${System.currentTimeMillis()}.$extension"
        val resolver = context.applicationContext.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mimeType)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Aniriftia")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                ?: throw IllegalStateException("Unable to create MediaStore entry.")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: throw IllegalStateException("Unable to open output stream.")
                val clearPending = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, clearPending, null, null)
            } catch (t: Throwable) {
                resolver.delete(uri, null, null)
                throw t
            }
            "Saved to Pictures/Aniriftia/$fileName"
        } else {
            val dir = context.applicationContext.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                ?: File(context.applicationContext.filesDir, "wallpapers")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, fileName)
            FileOutputStream(file).use { out ->
                out.write(bytes)
            }
            "Saved to ${file.name}"
        }
    }
}
