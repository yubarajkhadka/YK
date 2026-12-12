package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class ReelComment(
    val id: String = UUID.randomUUID().toString(),
    val author: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class ReelItem(
    val id: String = UUID.randomUUID().toString(),
    val videoPath: String,
    val caption: String,
    val creatorName: String,
    val likesCount: Int = 0,
    val viewsCount: Int = 0,
    val sharesCount: Int = 0,
    val isLiked: Boolean = false,
    val isSaved: Boolean = false,
    val comments: List<ReelComment> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

class ReelStore(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(): List<ReelItem> {
        val raw = prefs.getString(KEY_REELS_JSON, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val path = obj.optString("videoPath", "")
                    if (path.isBlank() || !File(path).exists()) continue
                    val commentsArray = obj.optJSONArray("comments") ?: JSONArray()
                    val comments = buildList {
                        for (j in 0 until commentsArray.length()) {
                            val c = commentsArray.getJSONObject(j)
                            add(
                                ReelComment(
                                    id = c.optString("id", UUID.randomUUID().toString()),
                                    author = c.optString("author", "You"),
                                    text = c.optString("text", ""),
                                    createdAt = c.optLong("createdAt", System.currentTimeMillis())
                                )
                            )
                        }
                    }
                    add(
                        ReelItem(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            videoPath = path,
                            caption = obj.optString("caption", ""),
                            creatorName = obj.optString("creatorName", "You"),
                            likesCount = obj.optInt("likesCount", 0),
                            viewsCount = obj.optInt("viewsCount", 0),
                            sharesCount = obj.optInt("sharesCount", 0),
                            isLiked = obj.optBoolean("isLiked", false),
                            isSaved = obj.optBoolean("isSaved", false),
                            comments = comments,
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    fun saveAll(items: List<ReelItem>) {
        val array = JSONArray()
        items.forEach { item ->
            val commentsArray = JSONArray()
            item.comments.forEach { comment ->
                commentsArray.put(
                    JSONObject().apply {
                        put("id", comment.id)
                        put("author", comment.author)
                        put("text", comment.text)
                        put("createdAt", comment.createdAt)
                    }
                )
            }
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("videoPath", item.videoPath)
                    put("caption", item.caption)
                    put("creatorName", item.creatorName)
                    put("likesCount", item.likesCount)
                    put("viewsCount", item.viewsCount)
                    put("sharesCount", item.sharesCount)
                    put("isLiked", item.isLiked)
                    put("isSaved", item.isSaved)
                    put("comments", commentsArray)
                    put("createdAt", item.createdAt)
                }
            )
        }
        prefs.edit().putString(KEY_REELS_JSON, array.toString()).apply()
    }

    /**
     * Copies a picked video into internal app storage using the zero-permission Android Photo Picker URI.
     */
    fun importVideo(uri: Uri): String? {
        return runCatching {
            val dir = File(context.filesDir, REELS_DIR).apply { mkdirs() }
            val dest = File(dir, "reel_${System.currentTimeMillis()}.mp4")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            if (dest.length() == 0L) {
                dest.delete()
                return null
            }
            dest.absolutePath
        }.getOrNull()
    }

    fun deleteVideoFile(path: String) {
        if (path.isBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists() && file.absolutePath.startsWith(context.filesDir.absolutePath)) {
                file.delete()
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "daymark_reels_prefs"
        private const val KEY_REELS_JSON = "reels_json"
        private const val REELS_DIR = "reels"
    }
}

fun loadVideoThumbnail(videoPath: String): Bitmap? {
    if (videoPath.isBlank()) return null
    val file = File(videoPath)
    if (!file.exists()) return null
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(file.absolutePath)
        retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}
