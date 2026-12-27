package com.kaii.photos.compose.editing_view.image_editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.resource.bitmap.DownsampleStrategy
import com.bumptech.glide.request.target.Target
import com.kaii.photos.datastore.ImmichBasicInfo
import com.kaii.photos.mediastore.ImmichInfo
import kotlin.math.min

/** loads the image just large enough for [maxSize], since decoding all of a large photo takes long
 *
 * @return the image and the resolution it has in full size */
fun loadEditorPreview(
    context: Context,
    uri: String,
    info: ImmichBasicInfo,
    maxSize: IntSize
): Pair<Bitmap, IntSize> {
    val size = if (uri.startsWith("/api")) null else readImageSize(context, uri)

    if (size != null) {
        val preview = Glide.with(context)
            .asBitmap()
            .load(uri)
            .override(maxSize.width, maxSize.height)
            .downsample(DownsampleStrategy.CENTER_INSIDE)
            .disallowHardwareConfig()
            .diskCacheStrategy(DiskCacheStrategy.NONE)
            .skipMemoryCache(true)
            .submit()
            .get()

        // the size in the file is from before it's turned the right way up
        val isTurned = (preview.width - preview.height) * (size.width - size.height).toLong() < 0

        return Pair(preview, if (isTurned) IntSize(size.height, size.width) else size)
    }

    // only known after decoding all of it
    val drawable = Glide.with(context)
        .load(
            if (uri.startsWith("/api")) {
                ImmichInfo(
                    thumbnail = uri,
                    original = uri,
                    hash = "",
                    auth = info.auth,
                    endpoint = info.endpoint,
                    useThumbnail = false
                )
            } else uri
        )
        .override(Target.SIZE_ORIGINAL)
        .diskCacheStrategy(DiskCacheStrategy.NONE)
        .skipMemoryCache(true)
        .submit()
        .get()

    val resolution = IntSize(drawable.intrinsicWidth, drawable.intrinsicHeight)
    val scale = min(
        1f,
        min(maxSize.width.toFloat() / resolution.width, maxSize.height.toFloat() / resolution.height)
    )

    val preview = drawable.toBitmap(
        width = (resolution.width * scale).toInt().coerceAtLeast(1),
        height = (resolution.height * scale).toInt().coerceAtLeast(1)
    )

    return Pair(preview, resolution)
}

/** null if android can't read this format by itself */
private fun readImageSize(context: Context, uri: String): IntSize? {
    val options = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
    }

    runCatching {
        context.contentResolver.openInputStream(uri.toUri())?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
    }

    return if (options.outWidth > 0 && options.outHeight > 0) IntSize(options.outWidth, options.outHeight) else null
}
