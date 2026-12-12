package com.example.data

import android.content.Context
import android.content.SharedPreferences

/**
 * On-device content safety rules and ban state for TikDay.
 *
 * Checks captions/text against explicit adult terms and records
 * permanent bans / strikes when a user violates sexual-content policy.
 */
object ContentModeration {
    private val EXPLICIT_KEYWORDS = listOf(
        "porn", "porno", "pornography", "xxx", "nsfw", "sex video", "sexvideo",
        "nude", "nudes", "nudity", "naked", "hentai", "onlyfans", "boobs",
        "pussy", "dick", "cock", "fuck", "fucking", "blowjob", "handjob",
        "strip", "stripper", "camgirl", "escort", "erotic", "explicit",
        "adult video", "18+ sex", "hot sex", "bhabhi sex", "desi sex",
        "chudai", "lund", "chut", "gand", "randi", "mms leak"
    )

    private val EXPLICIT_REGEX: Regex by lazy {
        val pattern = EXPLICIT_KEYWORDS.joinToString("|") { Regex.escape(it) }
        Regex("\\b($pattern)\\b", RegexOption.IGNORE_CASE)
    }

    fun containsExplicitContent(text: String): Boolean {
        if (text.isBlank()) return false
        return EXPLICIT_REGEX.containsMatchIn(text)
    }

    fun isCreatorBanned(store: ModerationStore, creatorName: String, username: String = ""): Boolean {
        if (store.isAccountBanned()) return true
        val normalizedCreator = creatorName.trim().lowercase()
        val normalizedUsername = username.trim().lowercase().removePrefix("@")
        val banned = store.getBannedIds()
        return (normalizedCreator.isNotEmpty() && normalizedCreator in banned) ||
            (normalizedUsername.isNotEmpty() && normalizedUsername in banned)
    }
}

data class ModerationState(
    val isAccountBanned: Boolean = false,
    val banReason: String = "",
    val bannedAtMillis: Long = 0L,
    val deletedCount: Int = 0
)

class ModerationStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadState(): ModerationState = ModerationState(
        isAccountBanned = prefs.getBoolean(KEY_IS_BANNED, false),
        banReason = prefs.getString(KEY_BAN_REASON, "") ?: "",
        bannedAtMillis = prefs.getLong(KEY_BANNED_AT, 0L),
        deletedCount = prefs.getInt(KEY_DELETED_COUNT, 0)
    )

    fun isAccountBanned(): Boolean = prefs.getBoolean(KEY_IS_BANNED, false)

    fun getBannedIds(): Set<String> =
        prefs.getStringSet(KEY_BANNED_IDS, emptySet())?.toSet() ?: emptySet()

    fun banAccount(reason: String, creatorId: String = "", username: String = "") {
        val updatedIds = getBannedIds().toMutableSet()
        if (creatorId.isNotBlank()) updatedIds.add(creatorId.trim().lowercase())
        if (username.isNotBlank()) updatedIds.add(username.trim().lowercase().removePrefix("@"))
        val currentDeleted = prefs.getInt(KEY_DELETED_COUNT, 0)
        prefs.edit()
            .putBoolean(KEY_IS_BANNED, true)
            .putString(KEY_BAN_REASON, reason)
            .putLong(KEY_BANNED_AT, System.currentTimeMillis())
            .putStringSet(KEY_BANNED_IDS, updatedIds)
            .putInt(KEY_DELETED_COUNT, currentDeleted + 1)
            .apply()
    }

    fun recordViolationForCreator(creatorName: String, reason: String) {
        val updatedIds = getBannedIds().toMutableSet()
        if (creatorName.isNotBlank()) updatedIds.add(creatorName.trim().lowercase())
        val currentDeleted = prefs.getInt(KEY_DELETED_COUNT, 0)
        prefs.edit()
            .putStringSet(KEY_BANNED_IDS, updatedIds)
            .putInt(KEY_DELETED_COUNT, currentDeleted + 1)
            .putString(KEY_LAST_ACTION, reason)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "tikday_moderation_prefs"
        private const val KEY_IS_BANNED = "is_account_banned"
        private const val KEY_BAN_REASON = "ban_reason"
        private const val KEY_BANNED_AT = "banned_at"
        private const val KEY_BANNED_IDS = "banned_ids"
        private const val KEY_DELETED_COUNT = "deleted_count"
        private const val KEY_LAST_ACTION = "last_action"
    }
}
