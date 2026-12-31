package app.onyx.plugin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PluginTest {
    private val id = "app.demo.translate"

    private fun manifest(version: String = "1.0.0", perms: String = "UI_SETTINGS", api: Int = 1) =
        "id=$id\nname=Demo\nversion=$version\nminApi=$api\npermissions=$perms"

    private fun zip(vararg files: Pair<String, String>): PluginPackage {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { z ->
            files.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() }
        }
        return PluginPackage.read(bytes.toByteArray().inputStream())
    }

    private fun pkg(m: String = manifest()) = zip("manifest.properties" to m, "main.js" to "// demo")
    private fun manager() = PluginManager(MemoryPluginStore()).apply { install(pkg()) }
    private fun fails(block: () -> Unit) { assertThrows(PluginException::class.java) { block() } }

    @Test fun installedPluginStartsDisabledWithoutAccess() {
        val m = manager()
        assertFalse(m.installed().single().enabled)
        fails { m.check(id, Permission.UI_SETTINGS) }
    }

    @Test fun enableNeedsFullConsent() {
        val m = manager()
        fails { m.enable(id, emptySet()) }
        m.enable(id, setOf(Permission.UI_SETTINGS))
        m.check(id, Permission.UI_SETTINGS)
        fails { m.check(id, Permission.MESSAGE_ACTIONS) }
        m.disable(id)
        fails { m.check(id, Permission.UI_SETTINGS) }
    }

    @Test fun updateAskingForMoreIsSwitchedOff() {
        val m = manager()
        m.enable(id, setOf(Permission.UI_SETTINGS))
        m.install(pkg(manifest("1.1.0", "UI_SETTINGS,MESSAGE_ACTIONS")))
        assertFalse(m.installed().single().enabled)
        fails { m.check(id, Permission.MESSAGE_ACTIONS) }
    }

    @Test fun updateWithSamePermissionsStaysOn() {
        val m = manager()
        m.enable(id, setOf(Permission.UI_SETTINGS))
        m.install(pkg(manifest("1.0.1")))
        assertTrue(m.installed().single().enabled)
    }

    @Test fun rejectsDowngradeAndNewerApi() {
        val m = manager()
        fails { m.install(pkg(manifest("0.9.0"))) }
        fails { m.install(pkg(manifest("2.0.0", api = 99))) }
        assertEquals("1.0.0", m.installed().single().pkg.manifest.version.toString())
    }

    @Test fun rejectsBadPackages() {
        fails { pkg(manifest(perms = "READ_ALL_CHATS")) }
        fails { zip("../evil" to "x") }
        fails { zip("manifest.properties" to manifest()) }
        fails { zip("manifest.properties" to manifest(), "main.js" to "a".repeat(PluginPackage.MAX_ENTRY_BYTES + 1)) }
    }

    @Test fun repeatedFailuresDisableAndUninstallRemoves() {
        val m = manager()
        m.enable(id, setOf(Permission.UI_SETTINGS))
        repeat(PluginManager.MAX_FAILURES) { m.reportFailure(id) }
        assertFalse(m.installed().single().enabled)
        m.uninstall(id)
        assertTrue(m.installed().isEmpty())
    }

    @Test fun stateSurvivesRestart() {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        PluginManager(FilePluginStore(dir)).apply {
            install(pkg())
            enable(id, setOf(Permission.UI_SETTINGS))
        }
        val again = PluginManager(FilePluginStore(dir))
        again.check(id, Permission.UI_SETTINGS)
        again.uninstall(id)
        assertTrue(PluginManager(FilePluginStore(dir)).installed().isEmpty())
        dir.deleteRecursively()
    }
}
