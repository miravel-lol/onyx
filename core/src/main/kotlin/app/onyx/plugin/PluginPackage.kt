package app.onyx.plugin

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/** A .onyxp file: a zip with exactly manifest.properties and main.js. Read into memory only. */
data class PluginPackage(val manifest: Manifest, val script: String) {
    companion object {
        private const val MANIFEST = "manifest.properties"
        private const val SCRIPT = "main.js"
        const val MAX_ENTRY_BYTES = 512 * 1024

        fun read(input: InputStream): PluginPackage {
            val files = mutableMapOf<String, String>()
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.name != MANIFEST && entry.name != SCRIPT)
                        throw PluginException("Лишний файл в пакете: ${entry.name}")
                    if (entry.name in files) throw PluginException("Файл повторяется: ${entry.name}")
                    files[entry.name] = readLimited(zip).toString(Charsets.UTF_8)
                }
            }
            return PluginPackage(
                Manifest.parse(files[MANIFEST] ?: throw PluginException("Нет $MANIFEST")),
                files[SCRIPT] ?: throw PluginException("Нет $SCRIPT")
            )
        }

        private fun readLimited(input: InputStream): ByteArray {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) return out.toByteArray()
                if (out.size() + n > MAX_ENTRY_BYTES) throw PluginException("Файл плагина слишком большой")
                out.write(buffer, 0, n)
            }
        }
    }
}
