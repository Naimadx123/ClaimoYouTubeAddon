package zone.vao.claimoYouTube.hook

import me.clip.placeholderapi.expansion.PlaceholderExpansion
import org.bukkit.OfflinePlayer
import zone.vao.claimoYouTube.ClaimoYouTubeAddon

@Suppress("unused")
class YouTubeExpansion(private val plugin: ClaimoYouTubeAddon) : PlaceholderExpansion() {

    override fun getIdentifier(): String = "claimoyt"

    override fun getAuthor(): String = plugin.pluginMeta.authors.firstOrNull() ?: "Naimad (dc: 4g0)"

    override fun getVersion(): String = plugin.pluginMeta.version

    override fun persist(): Boolean = true

    override fun onRequest(player: OfflinePlayer?, params: String): String? =
        YouTubePlaceholders.resolve(plugin, player, params)
}
