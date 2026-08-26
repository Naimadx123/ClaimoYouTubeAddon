package zone.vao.claimoYouTube.config

import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.plugin.java.JavaPlugin
import zone.vao.claimoYouTube.storage.StorageConfig
import zone.vao.claimoYouTube.storage.StorageType
import java.io.File

class ConfigLoader(private val plugin: JavaPlugin) {

    fun load(): YouTubeConfig {
        saveDefault("config.yml")
        saveDefault("messages.yml")

        val main = YamlConfiguration.loadConfiguration(file("config.yml"))
        val messages = YamlConfiguration.loadConfiguration(file("messages.yml"))
        val verifier = main.getConfigurationSection("verifier")

        val apiKey = verifier?.getString("api-key")?.trim() ?: ""
        return YouTubeConfig(
            storage = parseStorage(main.getConfigurationSection("storage")),
            verifierType = parseVerifierType(verifier?.getString("type"), apiKey),
            apiKey = apiKey,
            commentMaxPages = (verifier?.getInt("comment-max-pages", 5) ?: 5).coerceIn(1, 50),
            requireVerifiedOwnership = verifier?.getBoolean("require-verified-ownership", true) ?: true,
            autoVerifyOwnership = verifier?.getBoolean("manual.auto-verify-ownership", false) ?: false,
            placeholderTrue = main.getString("placeholders.true-value") ?: "true",
            placeholderFalse = main.getString("placeholders.false-value") ?: "false",
            messages = parseMessages(messages),
        )
    }

    private fun parseStorage(section: ConfigurationSection?): StorageConfig = StorageConfig(
        type = parseStorageType(section?.getString("type")),
        host = section?.getString("host") ?: "localhost",
        port = section?.getInt("port", 3306) ?: 3306,
        database = section?.getString("database") ?: "claimoyt",
        username = section?.getString("username") ?: "",
        password = section?.getString("password") ?: "",
        tablePrefix = section?.getString("table-prefix") ?: "claimoyt_",
        poolSize = (section?.getInt("pool-size", 10) ?: 10).coerceAtLeast(1),
    )

    private fun parseStorageType(value: String?): StorageType = when (value?.trim()?.lowercase()) {
        "sqlite" -> StorageType.SQLITE
        "mysql" -> StorageType.MYSQL
        "mariadb" -> StorageType.MARIADB
        "postgresql", "postgres" -> StorageType.POSTGRESQL
        else -> StorageType.YAML
    }

    private fun parseVerifierType(value: String?, apiKey: String): VerifierType = when (value?.trim()?.lowercase()) {
        "api" -> VerifierType.API
        "manual" -> VerifierType.MANUAL
        else -> if (apiKey.isNotBlank()) VerifierType.API else VerifierType.MANUAL
    }

    private fun parseMessages(section: ConfigurationSection?): Messages {
        val prefix = section?.getString("prefix") ?: ""
        val raw = buildMap {
            section?.getKeys(false)
                ?.filter { it != "prefix" }
                ?.forEach { key -> section.getString(key)?.let { put(key, it) } }
        }
        return Messages(prefix, raw)
    }

    private fun saveDefault(name: String) {
        if (!file(name).exists()) plugin.saveResource(name, false)
    }

    private fun file(name: String) = File(plugin.dataFolder, name)
}
