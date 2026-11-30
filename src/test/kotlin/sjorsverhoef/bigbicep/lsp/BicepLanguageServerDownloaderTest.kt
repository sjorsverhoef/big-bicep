package sjorsverhoef.bigbicep.lsp

import com.intellij.openapi.progress.EmptyProgressIndicator
import junit.framework.TestCase
import sjorsverhoef.bigbicep.lsp.install.BicepLanguageServerDownloader
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BicepLanguageServerDownloaderTest : TestCase() {

    private lateinit var root: Path

    override fun setUp() {
        super.setUp()
        root = Files.createTempDirectory("bigbicep-dl")
    }

    fun testReleaseUrl() {
        assertEquals(
            "https://github.com/Azure/bicep/releases/download/v0.49.2/bicep-langserver.zip",
            BicepReleases.languageServerZipUrl("v0.49.2"),
        )
    }

    fun testInstallExtractsZipIntoVersionDirectory() {
        val managed = BicepManagedPaths(root.resolve("managed"))
        val downloader = BicepLanguageServerDownloader(managed) { url, target, _ ->
            assertEquals(BicepReleases.languageServerZipUrl("0.49.2"), url)
            writeZip(target, "Bicep.LangServer.dll" to "dll", "lib/dep.dll" to "dep")
        }

        val dll = downloader.install("0.49.2", EmptyProgressIndicator())

        assertEquals(managed.languageServerDll("0.49.2"), dll)
        assertEquals("dll", Files.readString(dll))
        assertEquals("dep", Files.readString(dll.resolveSibling("lib/dep.dll")))
        assertEquals(listOf("0.49.2"), Files.list(managed.languageServersDir).map { it.fileName.toString() }.toList())
    }

    fun testInstallIsSkippedWhenAlreadyPresent() {
        val managed = BicepManagedPaths(root.resolve("managed"))
        val dll = managed.languageServerDll("0.49.2")
        Files.createDirectories(dll.parent)
        Files.createFile(dll)

        val result = BicepLanguageServerDownloader(managed) { _, _, _ -> fail("must not download") }.install("0.49.2", EmptyProgressIndicator())

        assertEquals(dll, result)
    }

    fun testZipWithoutServerDllIsRejectedAndCleanedUp() {
        val managed = BicepManagedPaths(root.resolve("managed"))
        val downloader = BicepLanguageServerDownloader(managed) { _, target, _ -> writeZip(target, "readme.txt" to "x") }

        try {
            downloader.install("0.49.2", EmptyProgressIndicator())
            fail("expected failure")
        } catch (e: IOException) {
            assertTrue(e.message, e.message!!.contains("Bicep.LangServer.dll"))
        }
        assertFalse(Files.exists(managed.languageServerDir("0.49.2")))
        assertEquals(0, Files.list(managed.languageServersDir).count())
    }

    fun testZipSlipIsRejected() {
        val zip = root.resolve("evil.zip")
        writeZip(zip, "../evil.txt" to "x")

        try {
            BicepLanguageServerDownloader.extractZip(zip, root.resolve("out"))
            fail("expected failure")
        } catch (e: IOException) {
            assertTrue(e.message, e.message!!.contains("outside"))
        }
        assertFalse(Files.exists(root.resolve("evil.txt")))
    }

    private fun writeZip(target: Path, vararg entries: Pair<String, String>) {
        ZipOutputStream(Files.newOutputStream(target)).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
    }
}
