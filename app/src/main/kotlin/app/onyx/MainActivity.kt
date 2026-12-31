package app.onyx

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.onyx.plugin.*
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val OnyxColors = darkColorScheme(
    primary = Color(0xFFB7A6FF),
    background = Color(0xFF0B0B0F),
    surface = Color(0xFF0B0B0F),
    surfaceVariant = Color(0xFF16161D)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val manager = PluginManager(FilePluginStore(File(filesDir, "plugins")))
        val read = { uri: Uri ->
            contentResolver.openInputStream(uri)?.use { PluginPackage.read(it) }
                ?: throw PluginException("Не удалось открыть файл")
        }
        setContent {
            MaterialTheme(colorScheme = OnyxColors) {
                Surface(Modifier.fillMaxSize()) { PluginCenter(manager, read) }
            }
        }
    }
}

@Composable
private fun PluginCenter(manager: PluginManager, read: (Uri) -> PluginPackage) {
    var plugins by remember { mutableStateOf(manager.installed()) }
    var error by remember { mutableStateOf<String?>(null) }
    var asking by remember { mutableStateOf<InstalledPlugin?>(null) }

    fun act(block: () -> Unit) {
        error = try { block(); null } catch (e: Exception) { e.message ?: "Ошибка" }
        plugins = manager.installed()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) act { manager.install(read(uri)) }
    }

    Column(Modifier.safeDrawingPadding().padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Text("Plugin Center", style = MaterialTheme.typography.headlineMedium)
        val tdlib by produceState("TDLib: проверка…") {
            value = withContext(Dispatchers.IO) {
                runCatching { "TDLib ${tdlibVersion()}. Вход в Telegram ещё не сделан" }
                    .getOrElse { "TDLib не загрузился" }
            }
        }
        Text(tdlib, style = MaterialTheme.typography.bodySmall)
        Button(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Установить из файла") }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (plugins.isEmpty()) Text("Расширений пока нет")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(plugins, key = { it.pkg.manifest.id }) { plugin ->
                val m = plugin.pkg.manifest
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
                        Text("${m.name} ${m.version}", style = MaterialTheme.typography.titleMedium)
                        if (m.description.isNotEmpty()) Text(m.description)
                        Text(if (m.compatible) "Совместим" else "Несовместим")
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Switch(
                                checked = plugin.enabled,
                                onCheckedChange = { on ->
                                    if (on) asking = plugin else act { manager.disable(m.id) }
                                }
                            )
                            TextButton(onClick = { act { manager.uninstall(m.id) } }) { Text("Удалить") }
                        }
                    }
                }
            }
        }
    }

    asking?.let { plugin ->
        val m = plugin.pkg.manifest
        AlertDialog(
            onDismissRequest = { asking = null },
            title = { Text("Разрешения: ${m.name}") },
            text = {
                Text(m.permissions.joinToString("\n") { "• ${it.userText}" }.ifEmpty { "Разрешения не нужны" })
            },
            confirmButton = {
                TextButton(onClick = { act { manager.enable(m.id, m.permissions) }; asking = null }) { Text("Включить") }
            },
            dismissButton = { TextButton(onClick = { asking = null }) { Text("Отмена") } }
        )
    }
}
