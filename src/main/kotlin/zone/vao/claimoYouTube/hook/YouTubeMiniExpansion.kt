package zone.vao.claimoYouTube.hook

import io.github.miniplaceholders.api.Expansion
import io.github.miniplaceholders.api.utils.Tags
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.tag.Tag
import org.bukkit.entity.Player
import zone.vao.claimoYouTube.ClaimoYouTubeAddon

@Suppress("UnstableApiUsage", "unused")
class YouTubeMiniExpansion(private val plugin: ClaimoYouTubeAddon) {

    fun register() {
        val builder = Expansion.builder("claimoyt")
            .author(plugin.pluginMeta.authors.firstOrNull() ?: "Naimad (dc: 4g0)")
            .version(plugin.pluginMeta.version)
        for (name in YouTubePlaceholders.GLOBAL) {
            builder.globalPlaceholder(name) { _, _ -> tag(YouTubePlaceholders.global(plugin, name)) }
        }
        for (name in YouTubePlaceholders.SIMPLE) {
            builder.audiencePlaceholder(Player::class.java, name) { audience, _, _ ->
                tag(YouTubePlaceholders.simple(plugin, audience, name))
            }
        }
        builder.build().register()
    }

    private fun tag(value: String?): Tag? =
        if (value == null) Tags.NULL_TAG else Tag.selfClosingInserting(Component.text(value))
}
