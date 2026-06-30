package zone.vao.claimoYouTube.storage

import org.bukkit.configuration.file.YamlConfiguration
import zone.vao.claimoYouTube.youtube.LinkedChannel
import zone.vao.claimoYouTube.youtube.YouTubeAction
import zone.vao.claimoYouTube.youtube.YouTubeProfile
import java.io.File
import java.util.UUID

class YamlLinkStorage(private val file: File) : LinkStorage {

    private val lock = Any()
    private val yaml: YamlConfiguration

    init {
        file.parentFile?.mkdirs()
        if (!file.exists()) file.createNewFile()
        yaml = YamlConfiguration.loadConfiguration(file)
    }

    override fun loadProfile(uuid: UUID): YouTubeProfile = synchronized(lock) {
        val section = yaml.getConfigurationSection("players.$uuid") ?: return YouTubeProfile(uuid)
        val handle = section.getString("handle") ?: return YouTubeProfile(uuid)
        YouTubeProfile(
            uuid,
            LinkedChannel(
                handle = handle,
                channelId = section.getString("channel-id") ?: "",
                verified = section.getBoolean("verified", false),
                ownershipCode = section.getString("code"),
            ),
        )
    }

    override fun saveProfile(profile: YouTubeProfile): Unit = synchronized(lock) {
        val path = "players.${profile.uuid}"
        yaml.set(path, null)
        profile.channel?.let { channel ->
            yaml.set("$path.handle", channel.handle)
            yaml.set("$path.channel-id", channel.channelId)
            yaml.set("$path.verified", channel.verified)
            yaml.set("$path.code", channel.ownershipCode)
        }
        save()
    }

    override fun isApproved(uuid: UUID, action: YouTubeAction, target: String): Boolean =
        synchronized(lock) { approvalsFor(uuid).contains(approvalKey(action, target)) }

    override fun approve(uuid: UUID, action: YouTubeAction, target: String): Unit = synchronized(lock) {
        val current = approvalsFor(uuid)
        if (current.add(approvalKey(action, target))) {
            yaml.set("approvals.$uuid", current.toList())
            save()
        }
    }

    override fun revoke(uuid: UUID, action: YouTubeAction, target: String): Unit = synchronized(lock) {
        val current = approvalsFor(uuid)
        if (current.remove(approvalKey(action, target))) {
            yaml.set("approvals.$uuid", current.toList())
            save()
        }
    }

    override fun close() = synchronized(lock) { save() }

    private fun approvalsFor(uuid: UUID): MutableSet<String> =
        yaml.getStringList("approvals.$uuid").toMutableSet()

    private fun approvalKey(action: YouTubeAction, target: String): String =
        "${action.key}|${LinkStorage.normalizeTarget(target)}"

    private fun save() {
        runCatching { yaml.save(file) }
    }
}
