package app.onyx.plugin

import java.io.File
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** One directory per plugin: package.onyxp and state.properties. Damaged entries are skipped. */
class FilePluginStore(private val root: File) : PluginStore {
    override fun all() = root.listFiles().orEmpty().sortedBy { it.name }.mapNotNull { load(it) }

    override fun get(id: String) = all().find { it.pkg.manifest.id == id }

    override fun put(plugin: InstalledPlugin) {
        val m = plugin.pkg.manifest
        val dir = File(root, m.id).apply { mkdirs() }
        val manifest = Properties().apply {
            setProperty("id", m.id)
            setProperty("name", m.name)
            setProperty("description", m.description)
            setProperty("version", m.version.toString())
            setProperty("minApi", m.minApi.toString())
            setProperty("permissions", m.permissions.joinToString(",") { it.name })
        }
        ZipOutputStream(File(dir, PACKAGE).outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.properties"))
            manifest.store(zip, null)
            zip.putNextEntry(ZipEntry("main.js"))
            zip.write(plugin.pkg.script.toByteArray())
        }
        val state = Properties().apply {
            setProperty("enabled", plugin.enabled.toString())
            setProperty("granted", plugin.granted.joinToString(",") { it.name })
            setProperty("failures", plugin.failures.toString())
        }
        File(dir, STATE).outputStream().use { state.store(it, null) }
    }

    override fun remove(id: String) {
        get(id)?.let { File(root, it.pkg.manifest.id).deleteRecursively() }
    }

    private fun load(dir: File): InstalledPlugin? = runCatching {
        val pkg = File(dir, PACKAGE).inputStream().use { PluginPackage.read(it) }
        val state = Properties().apply { File(dir, STATE).inputStream().use { load(it) } }
        val granted = state.getProperty("granted", "").split(',').filter { it.isNotEmpty() }
            .map { Permission.valueOf(it) }.toSet()
        InstalledPlugin(
            pkg, state.getProperty("enabled").toBoolean(), granted,
            state.getProperty("failures", "0").toInt()
        )
    }.getOrNull()

    private companion object {
        const val PACKAGE = "package.onyxp"
        const val STATE = "state.properties"
    }
}
