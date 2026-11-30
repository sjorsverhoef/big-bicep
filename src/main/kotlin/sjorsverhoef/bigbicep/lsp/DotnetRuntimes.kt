package sjorsverhoef.bigbicep.lsp

import com.google.gson.JsonParser
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.util.ExecUtil
import com.intellij.openapi.diagnostic.logger
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

/** One line of `dotnet --list-runtimes`, e.g. `Microsoft.NETCore.App 10.0.7 [/usr/share/dotnet/shared/Microsoft.NETCore.App]`. */
data class DotnetRuntime(val name: String, val version: String, val location: String?) {
    val majorVersion: Int get() = version.substringBefore('.').toIntOrNull() ?: -1
}

/**
 * Queries installed .NET runtimes through `dotnet --list-runtimes`. Results are cached per executable because the
 * query spawns a process and is repeated on every language server start.
 */
object DotnetRuntimes {
    const val NETCORE_APP = "Microsoft.NETCore.App"
    private const val TIMEOUT_MS = 15_000
    private val LOG = logger<DotnetRuntimes>()
    private val cache = ConcurrentHashMap<Path, List<DotnetRuntime>>()

    fun listRuntimes(dotnet: Path): List<DotnetRuntime> = cache.computeIfAbsent(dotnet.toAbsolutePath()) { exe ->
        try {
            val output = ExecUtil.execAndGetOutput(GeneralCommandLine(exe.toString(), "--list-runtimes"), TIMEOUT_MS)
            if (output.exitCode != 0) {
                LOG.info("$exe --list-runtimes exited with ${output.exitCode}: ${output.stderr.trim()}")
            }
            parseListRuntimes(output.stdout)
        } catch (e: Exception) {
            LOG.info("Cannot query runtimes of $exe", e)
            emptyList()
        }
    }

    fun hasNetCoreApp(dotnet: Path, majorVersion: Int): Boolean =
        listRuntimes(dotnet).any { it.name == NETCORE_APP && it.majorVersion == majorVersion }

    fun invalidate() = cache.clear()

    fun parseListRuntimes(output: String): List<DotnetRuntime> = output.lineSequence()
        .map(String::trim)
        .mapNotNull { line ->
            LINE.matchEntire(line)?.let { m -> DotnetRuntime(m.groupValues[1], m.groupValues[2], m.groups[3]?.value) }
        }
        .toList()

    /** Reads the `Microsoft.NETCore.App` major version a framework-dependent app was built for. */
    fun requiredMajorVersion(runtimeConfig: Path): Int? {
        if (!Files.isRegularFile(runtimeConfig)) return null
        return try {
            parseRequiredMajorVersion(Files.readString(runtimeConfig))
        } catch (e: Exception) {
            LOG.info("Cannot parse $runtimeConfig", e)
            null
        }
    }

    fun parseRequiredMajorVersion(runtimeConfigJson: String): Int? {
        val options = JsonParser.parseString(runtimeConfigJson).asJsonObject.getAsJsonObject("runtimeOptions") ?: return null
        val frameworks = buildList {
            options.getAsJsonObject("framework")?.let(::add)
            options.getAsJsonArray("frameworks")?.forEach { add(it.asJsonObject) }
        }
        return frameworks.firstOrNull { it.get("name")?.asString == NETCORE_APP }
            ?.get("version")?.asString?.substringBefore('.')?.toIntOrNull()
    }

    private val LINE = Regex("""^(\S+)\s+(\d+\.\d+\.\d+\S*)(?:\s+\[(.+)])?$""")
}
