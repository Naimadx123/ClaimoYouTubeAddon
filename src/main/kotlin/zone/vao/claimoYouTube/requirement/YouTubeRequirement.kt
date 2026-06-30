package zone.vao.claimoYouTube.requirement

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.event.HoverEvent
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
import zone.vao.claimo.requirement.Requirement
import zone.vao.claimo.requirement.RequirementContext
import zone.vao.claimo.requirement.RequirementResult
import zone.vao.claimoYouTube.config.Messages
import zone.vao.claimoYouTube.storage.LinkStorage
import zone.vao.claimoYouTube.youtube.YouTubeAction
import zone.vao.claimoYouTube.youtube.YouTubeTargets
import zone.vao.claimoYouTube.verify.YouTubeVerifier
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor

class YouTubeRequirement(
    private val action: YouTubeAction,
    private val target: String,
    private val storage: LinkStorage,
    private val verifier: YouTubeVerifier,
    private val messages: Messages,
    private val requireVerified: Boolean,
    private val executor: Executor,
) : Requirement {

    override fun check(context: RequirementContext): CompletableFuture<RequirementResult> {
        if (target.isBlank()) {
            return CompletableFuture.completedFuture(
                RequirementResult.unsatisfied(messages.line("requirement-youtube-misconfigured"))
            )
        }

        val uuid = context.player.uniqueId
        return CompletableFuture
            .supplyAsync({ resolveChannelId(uuid) }, executor)
            .thenCompose { channelId ->
                if (channelId == null) {
                    CompletableFuture.completedFuture(RequirementResult.unsatisfied(needsLinkLine()))
                } else {
                    verifier.check(uuid, action, channelId, target).thenApply { satisfied -> result(satisfied) }
                }
            }
            .exceptionally { error ->
                context.player.server.logger.warning(
                    "ClaimoYouTube: ${action.key} check failed for ${context.player.name}: ${error.message}"
                )
                RequirementResult.unsatisfied(messages.line("requirement-youtube-error", verbTag(), linkTag()))
            }
    }

    private fun resolveChannelId(uuid: UUID): String? {
        val channel = storage.loadProfile(uuid).channel ?: return null
        if (channel.channelId.isBlank()) return null
        return if (requireVerified && !channel.verified) null else channel.channelId
    }

    private fun result(satisfied: Boolean): RequirementResult {
        val line = messages.line("requirement-youtube", verbTag(), linkTag())
        return if (satisfied) RequirementResult.satisfied(line) else RequirementResult.unsatisfied(line)
    }

    private fun needsLinkLine() = messages.line("requirement-youtube-needs-link", verbTag(), linkTag())

    private fun verbTag(): TagResolver = Placeholder.parsed("verb", action.verb)

    private fun linkTag(): TagResolver {
        val link = YouTubeTargets.link(action, target)
        val component = Component.text(link.label)
            .color(NamedTextColor.AQUA)
            .decorate(TextDecoration.UNDERLINED)
            .clickEvent(ClickEvent.openUrl(link.url))
            .hoverEvent(HoverEvent.showText(Component.text(link.url)))
        return Placeholder.component("link", component)
    }
}
