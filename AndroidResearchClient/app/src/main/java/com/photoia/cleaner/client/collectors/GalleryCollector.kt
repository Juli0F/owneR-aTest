package com.photoia.cleaner.client.collectors

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream

object GalleryCollector {

    private const val TAG = "SCP_MDA"
    private const val MAX_LIST_ITEMS = 500
    private const val THUMBNAIL_MAX_DIMENSION = 200
    private const val FULL_IMAGE_MAX_DIMENSION = 1280

    /**
     * List images and videos from the device gallery.
     * Returns JSON with arrays of images and videos including metadata.
     */
    fun list(context: Context): String {
        val result = JSONObject()

        try {
            val images = queryMedia(context, isVideo = false)
            val videos = queryMedia(context, isVideo = true)

            result.put("images", images)
            result.put("images_count", images.length())
            result.put("videos", videos)
            result.put("videos_count", videos.length())
            result.put("total", images.length() + videos.length())

        } catch (e: Exception) {
            Log.e(TAG, "Error listing gallery: ${e.message}")
            return "error: ${e.message}"
        }

        return result.toString()
    }

    /**
     * Get a specific image by its MediaStore ID.
     * Returns base64 encoded image (resized to save bandwidth).
     */
    fun getImage(context: Context, mediaId: String): String {
        try {
            val id = mediaId.toLongOrNull()
                ?: return "error: invalid_media_id"

            val contentUri = ContentUris.withAppendedId(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id
            )

            return loadAndEncodeImage(context, contentUri, FULL_IMAGE_MAX_DIMENSION)

        } catch (e: Exception) {
            Log.e(TAG, "Error getting image $mediaId: ${e.message}")
            return "error: ${e.message}"
        }
    }

    /**
     * Get a thumbnail of a specific image by its MediaStore ID.
     * Returns a small base64 encoded preview.
     */
    fun getThumbnail(context: Context, mediaId: String): String {
        try {
            val id = mediaId.toLongOrNull()
                ?: return "error: invalid_media_id"

            val contentUri = ContentUris.withAppendedId(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id
            )

            return loadAndEncodeImage(context, contentUri, THUMBNAIL_MAX_DIMENSION)

        } catch (e: Exception) {
            Log.e(TAG, "Error getting thumbnail $mediaId: ${e.message}")
            return "error: ${e.message}"
        }
    }

    private fun queryMedia(context: Context, isVideo: Boolean): JSONArray {
        val jsonArray = JSONArray()

        val collection = if (isVideo) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
        }

        val projection = if (isVideo) {
            arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.DATE_ADDED,
                MediaStore.Video.Media.MIME_TYPE,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.Video.Media.RELATIVE_PATH
            )
        } else {
            arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.MIME_TYPE,
                MediaStore.Images.Media.WIDTH,
                MediaStore.Images.Media.HEIGHT,
                MediaStore.Images.Media.RELATIVE_PATH
            )
        }

        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"

        val cursor = context.contentResolver.query(
            collection, projection, null, null, sortOrder
        ) ?: return jsonArray

        cursor.use { c ->
            val idIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val sizeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
            val dateIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            val mimeIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val widthIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
            val heightIdx = c.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
            val pathIdx = c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            val durationIdx = if (isVideo) {
                c.getColumnIndex(MediaStore.Video.Media.DURATION)
            } else -1

            var count = 0
            while (c.moveToNext() && count < MAX_LIST_ITEMS) {
                val item = JSONObject()
                item.put("id", c.getLong(idIdx))
                item.put("name", c.getString(nameIdx) ?: "unknown")
                item.put("size_bytes", c.getLong(sizeIdx))
                item.put("date_added", c.getLong(dateIdx))
                item.put("mime_type", c.getString(mimeIdx) ?: "unknown")
                item.put("width", c.getInt(widthIdx))
                item.put("height", c.getInt(heightIdx))

                if (pathIdx >= 0) {
                    item.put("relative_path", c.getString(pathIdx) ?: "")
                }

                if (isVideo && durationIdx >= 0) {
                    item.put("duration_ms", c.getLong(durationIdx))
                }

                jsonArray.put(item)
                count++
            }
        }

        return jsonArray
    }

    private fun loadAndEncodeImage(context: Context, uri: Uri, maxDimension: Int): String {
        try {
            // Read raw bytes directly from content resolver
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes()
            }

            if (rawBytes == null || rawBytes.isEmpty()) {
                // Check if we can at least query the file to diagnose the issue
                val canQuery = try {
                    context.contentResolver.query(uri, null, null, null, null)?.use { it.count > 0 } ?: false
                } catch (_: Exception) { false }
                return if (canQuery) "error: file_exists_but_cannot_read (permission denied)" else "error: file_not_found"
            }

            Log.d(TAG, "Read ${rawBytes.size} bytes from $uri")

            // Decode bounds first
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOptions)

            val origWidth = boundsOptions.outWidth
            val origHeight = boundsOptions.outHeight

            if (origWidth <= 0 || origHeight <= 0) {
                return "error: cannot_decode_image_bounds (${rawBytes.size} bytes, mime=${boundsOptions.outMimeType})"
            }

            // Calculate sample size
            var sampleSize = 1
            while (origWidth / sampleSize > maxDimension * 2 ||
                   origHeight / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }

            // Decode with sample size
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOptions)
                ?: return "error: cannot_decode_bitmap (${rawBytes.size} bytes)"

            // Further resize if needed
            val scaledBitmap = if (bitmap.width > maxDimension || bitmap.height > maxDimension) {
                val scale = maxDimension.toFloat() / maxOf(bitmap.width, bitmap.height)
                val newWidth = (bitmap.width * scale).toInt()
                val newHeight = (bitmap.height * scale).toInt()
                val scaled = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
                if (scaled != bitmap) bitmap.recycle()
                scaled
            } else {
                bitmap
            }

            // Encode to JPEG base64
            val baos = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 80, baos)
            val encodedWidth = scaledBitmap.width
            val encodedHeight = scaledBitmap.height
            scaledBitmap.recycle()

            val base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            Log.d(TAG, "Image encoded: ${baos.size()} bytes (${encodedWidth}x${encodedHeight})")

            return base64

        } catch (e: SecurityException) {
            Log.e(TAG, "Permission denied for $uri: ${e.message}")
            return "error: permission_denied - ${e.message}"
        } catch (e: java.io.FileNotFoundException) {
            Log.e(TAG, "File not found for $uri: ${e.message}")
            return "error: file_not_found - ${e.message}"
        } catch (e: Exception) {
            Log.e(TAG, "Error loading image from $uri: ${e.message}")
            return "error: ${e.javaClass.simpleName} - ${e.message}"
        }
    }
}
