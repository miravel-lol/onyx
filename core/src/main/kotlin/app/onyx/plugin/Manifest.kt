package app.onyx.plugin

import java.util.Properties

/** Plugin API version provided by this build of ONYX. */
const val API_VERSION = 1

/** Everything a plugin may ever request. No permission exposes history, the session or secrets. */
enum class Permission(val userText: String) {
    UI_SETTINGS("Добавлять свои настройки"),
    UI_SCREENS("Показывать свои экраны"),
    MESSAGE_ACTIONS("Получать текст сообщения, когда вы сами выбираете действие плагина"),
    COMPOSE_TEXT("Вставлять текст в поле ввода (без отправки)")
}

data class Version(val major: Int, val minor: Int, val patch: Int) : Comparable<Version> {
    override fun compareTo(other: Version) =
        compareValuesBy(this, other, Version::major, Version::minor, Version::patch)
    override fun toString() = "$major.$minor.$patch"

    companion object {
        fun parse(s: String): Version {
            val m = Regex("""(\d{1,6})\.(\d{1,6})\.(\d{1,6})""").matchEntire(s)
                ?: throw PluginException("Неверная версия: $s")
            val (a, b, c) = m.destructured
            return Version(a.toInt(), b.toInt(), c.toInt())
        }
    }
}

class PluginException(message: String) : Exception(message)

data class Manifest(
    val id: String,
    val name: String,
    val description: String,
    val version: Version,
    val minApi: Int,
    val permissions: Set<Permission>
) {
    val compatible get() = minApi <= API_VERSION

    companion object {
        private val ID = Regex("""[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+""")

        fun parse(text: String): Manifest {
            val p = Properties().apply { load(text.reader()) }
            fun need(key: String) = p.getProperty(key)?.trim()?.takeIf { it.isNotEmpty() }
                ?: throw PluginException("В манифесте нет поля $key")
            val id = need("id")
            if (id.length > 100 || !ID.matches(id)) throw PluginException("Неверный id: $id")
            val permissions = p.getProperty("permissions", "").split(',')
                .map { it.trim() }.filter { it.isNotEmpty() }
                .map { name ->
                    Permission.entries.find { it.name == name }
                        ?: throw PluginException("Неизвестное разрешение: $name")
                }.toSet()
            return Manifest(
                id, need("name"), p.getProperty("description", ""),
                Version.parse(need("version")),
                need("minApi").toIntOrNull() ?: throw PluginException("minApi должен быть числом"),
                permissions
            )
        }
    }
}
