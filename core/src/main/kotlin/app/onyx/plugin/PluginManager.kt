package app.onyx.plugin

data class InstalledPlugin(
    val pkg: PluginPackage,
    val enabled: Boolean = false,
    val granted: Set<Permission> = emptySet(),
    val failures: Int = 0
)

/** Persistence; the Android app supplies a file or database implementation. */
interface PluginStore {
    fun all(): List<InstalledPlugin>
    fun get(id: String): InstalledPlugin?
    fun put(plugin: InstalledPlugin)
    fun remove(id: String)
}

class MemoryPluginStore : PluginStore {
    private val items = linkedMapOf<String, InstalledPlugin>()
    override fun all() = items.values.toList()
    override fun get(id: String) = items[id]
    override fun put(plugin: InstalledPlugin) { items[plugin.pkg.manifest.id] = plugin }
    override fun remove(id: String) { items.remove(id) }
}

class PluginManager(private val store: PluginStore) {
    fun installed() = store.all()

    /** Installs or updates. A new plugin is always disabled. */
    @Synchronized
    fun install(pkg: PluginPackage) {
        val next = pkg.manifest
        if (!next.compatible) throw PluginException("Нужна более новая версия ONYX")
        val old = store.get(next.id)
        if (old == null) return store.put(InstalledPlugin(pkg))
        if (next.version <= old.pkg.manifest.version) throw PluginException("Эта или более новая версия уже установлена")
        // An update that asks for more stays off until the user agrees again.
        val needsConsent = !old.granted.containsAll(next.permissions)
        store.put(
            InstalledPlugin(
                pkg,
                enabled = old.enabled && !needsConsent,
                granted = old.granted intersect next.permissions
            )
        )
    }

    /** [consent] is what the user approved on screen; it must cover the whole request. */
    @Synchronized
    fun enable(id: String, consent: Set<Permission>) {
        val p = require(id)
        val wanted = p.pkg.manifest.permissions
        if (!p.pkg.manifest.compatible) throw PluginException("Плагин несовместим")
        if (!consent.containsAll(wanted)) throw PluginException("Не все разрешения подтверждены")
        store.put(p.copy(enabled = true, granted = wanted, failures = 0))
    }

    @Synchronized
    fun disable(id: String) = store.put(require(id).copy(enabled = false))

    @Synchronized
    fun uninstall(id: String) = store.remove(id)

    /** Every host API call from a plugin must pass through here. */
    @Synchronized
    fun check(id: String, permission: Permission) {
        val p = require(id)
        if (!p.enabled || permission !in p.granted) throw PluginException("Доступ запрещён: $permission")
    }

    @Synchronized
    fun reportFailure(id: String) {
        val p = require(id)
        val failures = p.failures + 1
        store.put(p.copy(failures = failures, enabled = p.enabled && failures < MAX_FAILURES))
    }

    private fun require(id: String) = store.get(id) ?: throw PluginException("Плагин не установлен: $id")

    companion object { const val MAX_FAILURES = 3 }
}
