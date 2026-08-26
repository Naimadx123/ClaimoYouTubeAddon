package zone.vao.claimoYouTube.hook

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.OfflinePlayer
import zone.vao.claimoYouTube.ClaimoYouTubeAddon
import zone.vao.claimoYouTube.youtube.LinkedChannel
import zone.vao.claimoYouTube.youtube.YouTubeAction
import zone.vao.claimoYouTube.youtube.YouTubeTargets
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object YouTubePlaceholders {

    val GLOBAL = listOf("verifier")
    val SIMPLE = listOf("linked", "verified", "handle", "channel_id", "channel_url", "status")

    private const val CACHE_MILLIS = 5_000L

    private val cache = ConcurrentHashMap<UUID, Cached>()

    fun resolve(plugin: ClaimoYouTubeAddon, player: OfflinePlayer?, params: String): String? =
        global(plugin, params) ?: simple(plugin, player, params)

    fun global(plugin: ClaimoYouTubeAddon, params: String): String? = when (params.lowercase()) {
        "verifier" -> plugin.youTubeConfig.verifierType.name.lowercase()
        else -> null
    }

    fun simple(plugin: ClaimoYouTubeAddon, player: OfflinePlayer?, params: String): String? {
        val uuid = player?.uniqueId ?: return null
        val channel = channel(plugin, uuid)
        return when (params.lowercase()) {
            "linked" -> bool(plugin, channel != null)
            "verified" -> bool(plugin, channel?.verified == true)
            "handle" -> channel?.handle ?: ""
            "channel_id" -> channel?.channelId ?: ""
            "channel_url" -> channel?.let { YouTubeTargets.link(YouTubeAction.SUBSCRIBE, it.handle).url } ?: ""
            "status" -> status(plugin, channel)
            else -> null
        }
    }

    private fun status(plugin: ClaimoYouTubeAddon, channel: LinkedChannel?): String {
        val key = when {
            channel == null -> "cmd-status-unlinked"
            channel.verified -> "cmd-status-verified"
            else -> "cmd-status-pending"
        }
        return PlainTextComponentSerializer.plainText().serialize(plugin.youTubeConfig.messages.line(key))
    }

    private fun channel(plugin: ClaimoYouTubeAddon, uuid: UUID): LinkedChannel? {
        val entry = cache[uuid]
        val now = System.currentTimeMillis()
        if (entry == null || now - entry.at > CACHE_MILLIS) {
            cache[uuid] = Cached(entry?.channel, now)
            plugin.ytExecutor.execute {
                val channel = runCatching { plugin.linkStorage.loadProfile(uuid).channel }.getOrElse { entry?.channel }
                cache[uuid] = Cached(channel, System.currentTimeMillis())
            }
        }
        return entry?.channel
    }

    private fun bool(plugin: ClaimoYouTubeAddon, value: Boolean): String =
        if (value) plugin.youTubeConfig.placeholderTrue else plugin.youTubeConfig.placeholderFalse

    private class Cached(val channel: LinkedChannel?, val at: Long)
}
