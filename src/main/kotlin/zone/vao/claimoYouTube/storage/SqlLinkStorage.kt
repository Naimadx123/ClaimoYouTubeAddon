package zone.vao.claimoYouTube.storage

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import zone.vao.claimoYouTube.youtube.LinkedChannel
import zone.vao.claimoYouTube.youtube.YouTubeAction
import zone.vao.claimoYouTube.youtube.YouTubeProfile
import java.security.MessageDigest
import java.util.UUID

class SqlLinkStorage(hikariConfig: HikariConfig, tablePrefix: String) : LinkStorage {

    private val channelsTable = "${tablePrefix}channels"
    private val approvalsTable = "${tablePrefix}approvals"
    private val dataSource = HikariDataSource(hikariConfig)

    init {
        dataSource.connection.use { conn ->
            conn.createStatement().use { st ->
                st.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS $channelsTable " +
                        "(uuid VARCHAR(36) PRIMARY KEY, handle VARCHAR(190) NOT NULL, " +
                        "channel_id VARCHAR(64) NOT NULL, verified INT NOT NULL, code VARCHAR(64))"
                )
                st.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS $approvalsTable " +
                        "(uuid VARCHAR(36) NOT NULL, action VARCHAR(16) NOT NULL, " +
                        "target_hash CHAR(64) NOT NULL, target VARCHAR(512) NOT NULL, " +
                        "PRIMARY KEY (uuid, action, target_hash))"
                )
            }
        }
    }

    override fun loadProfile(uuid: UUID): YouTubeProfile {
        dataSource.connection.use { conn ->
            conn.prepareStatement(
                "SELECT handle, channel_id, verified, code FROM $channelsTable WHERE uuid = ?"
            ).use { ps ->
                ps.setString(1, uuid.toString())
                ps.executeQuery().use { rs ->
                    if (!rs.next()) return YouTubeProfile(uuid)
                    return YouTubeProfile(
                        uuid,
                        LinkedChannel(
                            handle = rs.getString(1),
                            channelId = rs.getString(2),
                            verified = rs.getInt(3) != 0,
                            ownershipCode = rs.getString(4),
                        ),
                    )
                }
            }
        }
    }

    override fun saveProfile(profile: YouTubeProfile) {
        dataSource.connection.use { conn ->
            conn.prepareStatement("DELETE FROM $channelsTable WHERE uuid = ?").use { ps ->
                ps.setString(1, profile.uuid.toString())
                ps.executeUpdate()
            }
            val channel = profile.channel ?: return
            conn.prepareStatement(
                "INSERT INTO $channelsTable (uuid, handle, channel_id, verified, code) VALUES (?, ?, ?, ?, ?)"
            ).use { ps ->
                ps.setString(1, profile.uuid.toString())
                ps.setString(2, channel.handle)
                ps.setString(3, channel.channelId)
                ps.setInt(4, if (channel.verified) 1 else 0)
                ps.setString(5, channel.ownershipCode)
                ps.executeUpdate()
            }
        }
    }

    override fun isApproved(uuid: UUID, action: YouTubeAction, target: String): Boolean {
        dataSource.connection.use { conn ->
            conn.prepareStatement(
                "SELECT 1 FROM $approvalsTable WHERE uuid = ? AND action = ? AND target_hash = ?"
            ).use { ps ->
                ps.setString(1, uuid.toString())
                ps.setString(2, action.key)
                ps.setString(3, hash(target))
                ps.executeQuery().use { rs -> return rs.next() }
            }
        }
    }

    override fun approve(uuid: UUID, action: YouTubeAction, target: String) {
        if (isApproved(uuid, action, target)) return
        dataSource.connection.use { conn ->
            conn.prepareStatement(
                "INSERT INTO $approvalsTable (uuid, action, target_hash, target) VALUES (?, ?, ?, ?)"
            ).use { ps ->
                ps.setString(1, uuid.toString())
                ps.setString(2, action.key)
                ps.setString(3, hash(target))
                ps.setString(4, LinkStorage.normalizeTarget(target).take(512))
                ps.executeUpdate()
            }
        }
    }

    override fun revoke(uuid: UUID, action: YouTubeAction, target: String) {
        dataSource.connection.use { conn ->
            conn.prepareStatement(
                "DELETE FROM $approvalsTable WHERE uuid = ? AND action = ? AND target_hash = ?"
            ).use { ps ->
                ps.setString(1, uuid.toString())
                ps.setString(2, action.key)
                ps.setString(3, hash(target))
                ps.executeUpdate()
            }
        }
    }

    override fun close() {
        dataSource.close()
    }

    private fun hash(target: String): String {
        val normalized = LinkStorage.normalizeTarget(target)
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
