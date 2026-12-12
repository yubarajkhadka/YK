package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream

enum class AvatarColorOption(val color: Color, val label: String) {
    COBALT(Color(0xFF2563EB), "Cobalt"),
    VIOLET(Color(0xFF7C3AED), "Violet"),
    EMERALD(Color(0xFF059669), "Emerald"),
    AMBER(Color(0xFFD97706), "Amber"),
    TEAL(Color(0xFF0D9488), "Teal"),
    ROSE(Color(0xFFE11D48), "Rose");

    companion object {
        fun fromName(raw: String?): AvatarColorOption =
            entries.firstOrNull { it.name == raw } ?: COBALT
    }
}

enum class GenderOption(val label: String) {
    UNSPECIFIED("Not set"),
    MALE("Male"),
    FEMALE("Female");

    companion object {
        fun fromName(raw: String?): GenderOption =
            entries.firstOrNull { it.name == raw } ?: UNSPECIFIED
    }
}

enum class SocialListTab(val label: String) {
    FOLLOWING("Following"),
    FOLLOWERS("Followers"),
    FRIENDS("Friends")
}

data class UserProfile(
    val name: String = "",
    val username: String = "",
    val role: String = "",
    val email: String = "",
    val phone: String = "",
    val bio: String = "",
    val gender: GenderOption = GenderOption.UNSPECIFIED,
    val avatarColor: AvatarColorOption = AvatarColorOption.COBALT,
    val photoPath: String = "",
    val nameChangedAt: Long = 0L,
    val usernameChangedAt: Long = 0L,
    val followingList: List<String> = emptyList(),
    val followersList: List<String> = emptyList(),
    val friendsList: List<String> = emptyList()
) {
    val initials: String
        get() {
            val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                parts.isEmpty() -> ""
                parts.size == 1 -> parts[0].take(2).uppercase()
                else -> "${parts.first().first().uppercaseChar()}${parts.last().first().uppercaseChar()}"
            }
        }

    val displayUsername: String
        get() = username.trim().removePrefix("@").lowercase()

    fun canChangeName(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (name.isBlank() || nameChangedAt <= 0L) return true
        return nowMillis - nameChangedAt >= SEVEN_DAYS_MILLIS
    }

    fun canChangeUsername(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (username.isBlank() || usernameChangedAt <= 0L) return true
        return nowMillis - usernameChangedAt >= SEVEN_DAYS_MILLIS
    }

    fun remainingNameLockLabel(nowMillis: Long = System.currentTimeMillis()): String =
        formatRemainingLock(nameChangedAt, nowMillis)

    fun remainingUsernameLockLabel(nowMillis: Long = System.currentTimeMillis()): String =
        formatRemainingLock(usernameChangedAt, nowMillis)

    companion object {
        const val SEVEN_DAYS_MILLIS = 7L * 24L * 60L * 60L * 1000L

        private fun formatRemainingLock(changedAt: Long, nowMillis: Long): String {
            val remaining = (SEVEN_DAYS_MILLIS - (nowMillis - changedAt)).coerceAtLeast(0L)
            val days = remaining / (24L * 60L * 60L * 1000L)
            val hours = (remaining % (24L * 60L * 60L * 1000L)) / (60L * 60L * 1000L)
            return when {
                days >= 1L -> "$days day${if (days == 1L) "" else "s"}"
                hours >= 1L -> "$hours hour${if (hours == 1L) "" else "s"}"
                else -> "less than 1 hour"
            }
        }

        fun sanitizeUsername(raw: String): String {
            return raw.removePrefix("@")
                .lowercase()
                .filter { it.isLetterOrDigit() || it == '_' || it == '.' }
                .take(24)
        }
    }
}

class ProfileStore(private val context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): UserProfile {
        val rawPath = prefs.getString(KEY_PHOTO_PATH, "") ?: ""
        val validPath = if (rawPath.isNotBlank() && File(rawPath).exists()) rawPath else ""
        return UserProfile(
            name = prefs.getString(KEY_NAME, "") ?: "",
            username = prefs.getString(KEY_USERNAME, "") ?: "",
            role = prefs.getString(KEY_ROLE, "") ?: "",
            email = prefs.getString(KEY_EMAIL, "") ?: "",
            phone = prefs.getString(KEY_PHONE, "") ?: "",
            bio = prefs.getString(KEY_BIO, "") ?: "",
            gender = GenderOption.fromName(prefs.getString(KEY_GENDER, null)),
            avatarColor = AvatarColorOption.fromName(prefs.getString(KEY_AVATAR_COLOR, null)),
            photoPath = validPath,
            nameChangedAt = prefs.getLong(KEY_NAME_CHANGED_AT, 0L),
            usernameChangedAt = prefs.getLong(KEY_USERNAME_CHANGED_AT, 0L),
            followingList = loadStringList(KEY_FOLLOWING_LIST),
            followersList = loadStringList(KEY_FOLLOWERS_LIST),
            friendsList = loadStringList(KEY_FRIENDS_LIST)
        )
    }

    fun save(profile: UserProfile) {
        val cleanUsername = UserProfile.sanitizeUsername(profile.username)
        val previousUsername = UserProfile.sanitizeUsername(prefs.getString(KEY_USERNAME, "") ?: "")
        prefs.edit()
            .putString(KEY_NAME, profile.name.trim())
            .putString(KEY_USERNAME, cleanUsername)
            .putString(KEY_ROLE, profile.role.trim())
            .putString(KEY_EMAIL, profile.email.trim())
            .putString(KEY_PHONE, profile.phone.trim())
            .putString(KEY_BIO, profile.bio.trim())
            .putString(KEY_GENDER, profile.gender.name)
            .putString(KEY_AVATAR_COLOR, profile.avatarColor.name)
            .putString(KEY_PHOTO_PATH, profile.photoPath)
            .putLong(KEY_NAME_CHANGED_AT, profile.nameChangedAt)
            .putLong(KEY_USERNAME_CHANGED_AT, profile.usernameChangedAt)
            .putString(KEY_FOLLOWING_LIST, serializeStringList(profile.followingList))
            .putString(KEY_FOLLOWERS_LIST, serializeStringList(profile.followersList))
            .putString(KEY_FRIENDS_LIST, serializeStringList(profile.friendsList))
            .apply()

        if (cleanUsername.isNotBlank() && cleanUsername != previousUsername) {
            recordClaimedUsername(cleanUsername)
        }
    }

    /**
     * Checks whether a username is already taken by another user.
     * Display names may be shared freely; usernames must be unique.
     */
    fun isUsernameTaken(candidate: String, currentProfile: UserProfile): Boolean {
        val clean = UserProfile.sanitizeUsername(candidate)
        if (clean.isBlank()) return false
        val ownCurrent = UserProfile.sanitizeUsername(currentProfile.username)
        if (clean == ownCurrent) return false

        val claimed = loadStringList(KEY_CLAIMED_USERNAMES)
            .map { UserProfile.sanitizeUsername(it) }
        val socialHandles = (currentProfile.followingList + currentProfile.followersList + currentProfile.friendsList)
            .map { UserProfile.sanitizeUsername(it) }
            .filter { it.isNotBlank() }

        return clean in claimed || clean in socialHandles
    }

    private fun recordClaimedUsername(username: String) {
        val clean = UserProfile.sanitizeUsername(username)
        if (clean.isBlank()) return
        val existing = loadStringList(KEY_CLAIMED_USERNAMES).toMutableList()
        if (existing.none { UserProfile.sanitizeUsername(it) == clean }) {
            existing.add(clean)
            prefs.edit().putString(KEY_CLAIMED_USERNAMES, serializeStringList(existing)).apply()
        }
    }

    private fun loadStringList(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i, "").trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeStringList(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { if (it.isNotBlank()) arr.put(it.trim()) }
        return arr.toString()
    }

    /**
     * Copies a picked photo from the zero-permission Android Photo Picker into app-private
     * internal storage, scaled to max 512px for crisp rendering and fast load times.
     */
    fun importProfilePhoto(uri: Uri): String? {
        return try {
            val resolver = context.applicationContext.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

            val maxDim = 512
            var sampleSize = 1
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > maxDim * 2) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOptions)
            } ?: return null

            val scale = minOf(
                1f,
                maxDim.toFloat() / maxOf(decoded.width, decoded.height).coerceAtLeast(1)
            )
            val finalBitmap = if (scale < 1f) {
                val matrix = Matrix().apply { postScale(scale, scale) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                    .also { if (it != decoded) decoded.recycle() }
            } else {
                decoded
            }

            // Use a timestamped filename so Compose/remember always detects the updated image
            val oldPath = prefs.getString(KEY_PHOTO_PATH, "") ?: ""
            val destFile = File(context.applicationContext.filesDir, "profile_avatar_${System.currentTimeMillis()}.jpg")
            FileOutputStream(destFile).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            if (!finalBitmap.isRecycled) finalBitmap.recycle()

            if (oldPath.isNotBlank() && oldPath != destFile.absolutePath) {
                runCatching { File(oldPath).delete() }
            }
            destFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun deletePhotoFile(path: String) {
        if (path.isNotBlank()) {
            runCatching { File(path).delete() }
        }
    }

    companion object {
        private const val PREFS_NAME = "daymark_profile_prefs"
        private const val KEY_NAME = "name"
        private const val KEY_USERNAME = "username"
        private const val KEY_ROLE = "role"
        private const val KEY_EMAIL = "email"
        private const val KEY_PHONE = "phone"
        private const val KEY_BIO = "bio"
        private const val KEY_GENDER = "gender"
        private const val KEY_AVATAR_COLOR = "avatar_color"
        private const val KEY_PHOTO_PATH = "photo_path"
        private const val KEY_NAME_CHANGED_AT = "name_changed_at"
        private const val KEY_USERNAME_CHANGED_AT = "username_changed_at"
        private const val KEY_FOLLOWING_LIST = "following_list"
        private const val KEY_FOLLOWERS_LIST = "followers_list"
        private const val KEY_FRIENDS_LIST = "friends_list"
        private const val KEY_CLAIMED_USERNAMES = "claimed_usernames"
    }
}

fun loadProfileBitmap(photoPath: String): Bitmap? {
    if (photoPath.isBlank()) return null
    val file = File(photoPath)
    if (!file.exists()) return null
    return try {
        BitmapFactory.decodeFile(file.absolutePath)
    } catch (_: Exception) {
        null
    }
}
