package sjorsverhoef.bigbicep.lsp

import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.redhat.devtools.lsp4ij.installation.download.DownloadUtils
import sjorsverhoef.bigbicep.lsp.install.BicepLanguageServerDownloader
import sjorsverhoef.bigbicep.settings.BigBicepSettings
import java.nio.file.Files
import java.nio.file.Paths

/**
 * End-to-end check of the real toolchain: downloads the pinned language server, resolves a `dotnet` host with the
 * required runtime and performs an LSP `initialize`/`shutdown` handshake over stdio.
 *
 * Needs network access and a .NET runtime; enabled by setting `BIGBICEP_LS_SMOKE=1` (CI does this on Linux).
 * `BIGBICEP_LS_CACHE` may point to a directory to reuse the download between runs.
 */
class BicepLanguageServerSmokeTest : BasePlatformTestCase() {

    fun testInitializeHandshake() {
        if (System.getenv("BIGBICEP_LS_SMOKE") != "1") {
            println("Skipping ${javaClass.simpleName}: BIGBICEP_LS_SMOKE is not set")
            return
        }
        val root = System.getenv("BIGBICEP_LS_CACHE")?.let(Paths::get) ?: Files.createTempDirectory("bigbicep-smoke")
        val managed = BicepManagedPaths(root)
        val settings = BigBicepSettings()

        BicepLanguageServerDownloader(managed, DownloadUtils::download)
            .install(BicepReleases.DEFAULT_LANGUAGE_SERVER_VERSION, EmptyProgressIndicator())

        val resolution = BicepToolchainResolver(managed).resolve(settings)
        assertTrue("$resolution", resolution is BicepToolchainResolution.Ready)
        val toolchain = (resolution as BicepToolchainResolution.Ready).toolchain

        val process = ProcessBuilder(toolchain.command).redirectErrorStream(false).start()
        try {
            val out = process.outputStream
            val input = process.inputStream.buffered()
            fun send(json: String) {
                val bytes = json.toByteArray()
                out.write("Content-Length: ${bytes.size}\r\n\r\n".toByteArray())
                out.write(bytes)
                out.flush()
            }
            fun receive(): String {
                var length = -1
                while (true) {
                    val line = StringBuilder()
                    while (true) {
                        val c = input.read()
                        if (c < 0) error("server closed stdout")
                        if (c == '\n'.code) break
                        line.append(c.toChar())
                    }
                    val header = line.toString().trim()
                    if (header.isEmpty()) break
                    if (header.startsWith("Content-Length:")) length = header.substringAfter(':').trim().toInt()
                }
                return String(input.readNBytes(length))
            }

            send("""{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"processId":null,"rootUri":null,"capabilities":{},"initializationOptions":{"enableRegistryContent":true}}}""")
            var response: String
            do {
                response = receive()
            } while (!response.contains("\"id\":1"))
            assertTrue(response, response.contains("\"capabilities\""))

            send("""{"jsonrpc":"2.0","method":"initialized","params":{}}""")
            send("""{"jsonrpc":"2.0","id":2,"method":"shutdown","params":null}""")
            do {
                response = receive()
            } while (!response.contains("\"id\":2"))
            send("""{"jsonrpc":"2.0","method":"exit","params":null}""")
            assertTrue("server did not exit", process.waitFor(30, java.util.concurrent.TimeUnit.SECONDS))
            assertEquals(0, process.exitValue())
        } finally {
            process.destroyForcibly()
        }
    }
}
