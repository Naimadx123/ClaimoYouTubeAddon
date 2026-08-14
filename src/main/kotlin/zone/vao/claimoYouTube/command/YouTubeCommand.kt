package zone.vao.claimoYouTube.command

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.command.TabExecutor
import org.bukkit.entity.Player
import zone.vao.claimoYouTube.ClaimoYouTubeAddon
import zone.vao.claimoYouTube.config.VerifierType
import zone.vao.claimoYouTube.youtube.LinkedChannel
import zone.vao.claimoYouTube.youtube.YouTubeAction
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.CompletableFuture

class YouTubeCommand(private val plugin: ClaimoYouTubeAddon) : TabExecutor {

    private val random = SecureRandom()

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        when (args.getOrNull(0)?.lowercase()) {
            "link" -> handleLink(sender, args)
            "verify" -> handleVerify(sender)
            "unlink" -> handleUnlink(sender)
            "list" -> handleList(sender)
            "set" -> handleSet(sender, args)
            "approve" -> handleApprove(sender, args, approve = true)
            "revoke" -> handleApprove(sender, args, approve = false)
            "reload" -> handleReload(sender)
            else -> messages().send(sender, "cmd-usage")
        }
        return true
    }

    private fun handleLink(sender: CommandSender, args: Array<out String>) {
        val player = sender as? Player ?: return messages().send(sender, "cmd-players-only")
        val input = args.drop(1).joinToString(" ").trim()
        if (input.isEmpty()) return messages().send(sender, "cmd-link-usage")

        messages().send(sender, "cmd-link-resolving")
        verifier().resolveChannelId(input).whenComplete { channelId, error ->
            onMain {
                if (error != null || channelId.isNullOrBlank()) {
                    messages().send(sender, "cmd-link-unresolved", Placeholder.parsed("input", input))
                    return@onMain
                }
                val code = generateCode()
                runStorage {
                    val profile = storage().loadProfile(player.uniqueId)
                    storage().saveProfile(profile.copy(channel = LinkedChannel(input, channelId, verified = false, ownershipCode = code)))
                } then {
                    messages().send(
                        sender, "cmd-link-started",
                        Placeholder.parsed("handle", input),
                        Placeholder.parsed("channel_id", channelId),
                        Placeholder.parsed("code", code),
                    )
                    if (plugin.dialogsSupported) LinkCodeDialog.show(player, messages(), code, input)
                }
            }
        }
    }

    private fun handleVerify(sender: CommandSender) {
        val player = sender as? Player ?: return messages().send(sender, "cmd-players-only")
        runStorageResult { storage().loadProfile(player.uniqueId).channel } then { channel ->
            when {
                channel == null -> messages().send(sender, "cmd-verify-none")
                channel.verified -> messages().send(sender, "cmd-verify-already")
                else -> startOwnershipCheck(sender, player.uniqueId, channel)
            }
        }
    }

    private fun startOwnershipCheck(sender: CommandSender, uuid: UUID, channel: LinkedChannel) {
        messages().send(sender, "cmd-verify-checking")
        verifier().verifyOwnership(channel.channelId, channel.ownershipCode ?: "").whenComplete { verified, error ->
            onMain {
                if (error != null || verified != true) {
                    val key = if (plugin.youTubeConfig.verifierType == VerifierType.API) "cmd-verify-failed-api" else "cmd-verify-failed-manual"
                    messages().send(sender, key, Placeholder.parsed("code", channel.ownershipCode ?: ""))
                    return@onMain
                }
                runStorage {
                    val profile = storage().loadProfile(uuid)
                    val current = profile.channel ?: channel
                    storage().saveProfile(profile.copy(channel = current.copy(verified = true, ownershipCode = null)))
                } then {
                    messages().send(sender, "cmd-verify-success", Placeholder.parsed("handle", channel.handle))
                }
            }
        }
    }

    private fun handleUnlink(sender: CommandSender) {
        val player = sender as? Player ?: return messages().send(sender, "cmd-players-only")
        runStorageResult {
            val profile = storage().loadProfile(player.uniqueId)
            val had = profile.channel != null
            if (had) storage().saveProfile(profile.copy(channel = null))
            had
        } then { had ->
            messages().send(sender, if (had) "cmd-unlink-success" else "cmd-unlink-none")
        }
    }

    private fun handleList(sender: CommandSender) {
        val player = sender as? Player ?: return messages().send(sender, "cmd-players-only")
        runStorageResult { storage().loadProfile(player.uniqueId).channel } then { channel ->
            if (channel == null) {
                messages().send(sender, "cmd-list-empty")
                return@then
            }
            val statusKey = if (channel.verified) "cmd-status-verified" else "cmd-status-pending"
            sender.sendMessage(
                messages().component(
                    "cmd-list-entry",
                    Placeholder.parsed("handle", channel.handle),
                    Placeholder.parsed("channel_id", channel.channelId),
                    Placeholder.component("status", messages().line(statusKey)),
                )
            )
        }
    }

    private fun handleSet(sender: CommandSender, args: Array<out String>) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) return messages().send(sender, "cmd-no-permission")
        if (args.size < 3) return messages().send(sender, "cmd-set-usage")
        val uuid = resolveUuid(args[1]) ?: return messages().send(sender, "cmd-player-not-found", Placeholder.parsed("player", args[1]))
        val input = args.drop(2).joinToString(" ").trim()

        verifier().resolveChannelId(input).whenComplete { channelId, error ->
            onMain {
                if (error != null || channelId.isNullOrBlank()) {
                    messages().send(sender, "cmd-link-unresolved", Placeholder.parsed("input", input))
                    return@onMain
                }
                runStorage {
                    val profile = storage().loadProfile(uuid)
                    storage().saveProfile(profile.copy(channel = LinkedChannel(input, channelId, verified = true, ownershipCode = null)))
                } then {
                    messages().send(
                        sender, "cmd-set-success",
                        Placeholder.parsed("player", args[1]),
                        Placeholder.parsed("handle", input),
                        Placeholder.parsed("channel_id", channelId),
                    )
                }
            }
        }
    }

    private fun handleApprove(sender: CommandSender, args: Array<out String>, approve: Boolean) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) return messages().send(sender, "cmd-no-permission")
        if (args.size < 4) return messages().send(sender, "cmd-approve-usage")
        val uuid = resolveUuid(args[1]) ?: return messages().send(sender, "cmd-player-not-found", Placeholder.parsed("player", args[1]))
        val action = YouTubeAction.fromInput(args[2]) ?: return messages().send(sender, "cmd-unknown-action", Placeholder.parsed("action", args[2]))
        val target = args.drop(3).joinToString(" ").trim()

        runStorage {
            if (approve) storage().approve(uuid, action, target) else storage().revoke(uuid, action, target)
        } then {
            messages().send(
                sender, if (approve) "cmd-approve-success" else "cmd-revoke-success",
                Placeholder.parsed("player", args[1]),
                Placeholder.parsed("verb", action.verb),
                Placeholder.parsed("target", target),
            )
        }
    }

    private fun handleReload(sender: CommandSender) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) return messages().send(sender, "cmd-no-permission")
        runCatching { plugin.reloadConfiguration() }
            .onSuccess { messages().send(sender, "cmd-reloaded") }
            .onFailure { messages().send(sender, "cmd-reload-failed", Placeholder.parsed("error", it.message ?: "unknown")) }
    }

    override fun onTabComplete(sender: CommandSender, command: Command, label: String, args: Array<out String>): List<String> {
        val admin = sender.hasPermission(ADMIN_PERMISSION)
        return when (args.size) {
            1 -> (PLAYER_SUBS + if (admin) ADMIN_SUBS else emptyList()).filter { it.startsWith(args[0].lowercase()) }
            2 -> if (admin && args[0].lowercase() in ADMIN_PLAYER_SUBS) onlinePlayers(args[1]) else emptyList()
            3 -> if (admin && args[0].lowercase() in setOf("approve", "revoke")) {
                YouTubeAction.entries.map { it.key }.filter { it.startsWith(args[2].lowercase()) }
            } else emptyList()
            else -> emptyList()
        }
    }

    private fun onlinePlayers(prefix: String): List<String> =
        plugin.server.onlinePlayers.map { it.name }.filter { it.startsWith(prefix, ignoreCase = true) }

    private fun resolveUuid(name: String): UUID? {
        plugin.server.getPlayerExact(name)?.let { return it.uniqueId }
        return plugin.server.getOfflinePlayerIfCached(name)?.uniqueId
    }

    private fun generateCode(): String =
        "YT-" + (1..6).map { CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)] }.joinToString("")

    private fun messages() = plugin.youTubeConfig.messages
    private fun storage() = plugin.linkStorage
    private fun verifier() = plugin.verifier

    private fun onMain(block: () -> Unit) {
        if (Bukkit.isPrimaryThread()) block()
        else plugin.server.scheduler.runTask(plugin, Runnable { block() })
    }

    private fun runStorage(block: () -> Unit) = runStorageResult { block() }

    private fun <T> runStorageResult(block: () -> T): Pending<T> =
        Pending(CompletableFuture.supplyAsync({ block() }, plugin.ytExecutor))

    private inner class Pending<T>(private val future: CompletableFuture<T>) {
        infix fun then(block: (T) -> Unit) {
            future.whenComplete { value, error ->
                onMain {
                    if (error != null) plugin.logger.warning("ClaimoYouTube: command storage operation failed: ${error.message}")
                    else block(value)
                }
            }
        }
    }

    private companion object {
        const val ADMIN_PERMISSION = "claimoyt.admin"
        const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val PLAYER_SUBS = listOf("link", "verify", "unlink", "list")
        val ADMIN_SUBS = listOf("set", "approve", "revoke", "reload")
        val ADMIN_PLAYER_SUBS = setOf("set", "approve", "revoke")
    }
}
