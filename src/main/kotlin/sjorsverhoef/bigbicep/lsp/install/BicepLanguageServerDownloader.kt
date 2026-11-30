package sjorsverhoef.bigbicep.lsp.install

import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.util.io.NioFiles
import com.redhat.devtools.lsp4ij.installation.download.DownloadUtils
import sjorsverhoef.bigbicep.lsp.BicepManagedPaths
import sjorsverhoef.bigbicep.lsp.BicepReleases
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.zip.ZipInputStream

/**
 * Downloads `bicep-langserver.zip` of a given release into `<managed root>/langserver/<version>`.
 *
 * The archive is extracted into a sibling temp directory first and atomically moved into place, so a crashed
 * or cancelled download never leaves a half-extracted server that would later be mistaken for a complete one.
 */
class BicepLanguageServerDownloader(
    private val managedPaths: BicepManagedPaths,
    private val download: (url: String, target: Path, indicator: ProgressIndicator) -> Unit = DownloadUtils::download,
) {

    fun install(version: String, indicator: ProgressIndicator): Path {
        val targetDir = managedPaths.languageServerDir(version)
        val dll = managedPaths.languageServerDll(version)
        if (Files.isRegularFile(dll)) return dll

        Files.createDirectories(managedPaths.languageServersDir)
        val zip = Files.createTempFile(managedPaths.languageServersDir, "bicep-langserver-", ".zip")
        val staging = Files.createTempDirectory(managedPaths.languageServersDir, "$version-")
        try {
            val url = BicepReleases.languageServerZipUrl(version)
            indicator.text = "Downloading Bicep language server $version"
            LOG.info("Downloading $url")
            download(url, zip, indicator)

            indicator.text = "Extracting Bicep language server $version"
            indicator.isIndeterminate = true
            extractZip(zip, staging)
            if (!Files.isRegularFile(staging.resolve(BicepReleases.LANGUAGE_SERVER_DLL))) {
                throw IOException("$url does not contain ${BicepReleases.LANGUAGE_SERVER_DLL}")
            }

            NioFiles.deleteRecursively(targetDir)
            try {
                Files.move(staging, targetDir, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: IOException) {
                Files.move(staging, targetDir)
            }
            LOG.info("Installed Bicep language server $version into $targetDir")
            return dll
        } finally {
            Files.deleteIfExists(zip)
            NioFiles.deleteRecursively(staging)
        }
    }

    companion object {
        private val LOG = logger<BicepLanguageServerDownloader>()

        fun extractZip(zip: Path, targetDir: Path) {
            val root = targetDir.toAbsolutePath().normalize()
            Files.createDirectories(root)
            ZipInputStream(Files.newInputStream(zip).buffered()).use { input ->
                generateSequence { input.nextEntry }.forEach { entry ->
                    val target = root.resolve(entry.name).normalize()
                    if (!target.startsWith(root)) throw IOException("Refusing to extract '${entry.name}' outside of $root")
                    if (entry.isDirectory) {
                        Files.createDirectories(target)
                    } else {
                        Files.createDirectories(target.parent)
                        Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING)
                    }
                    input.closeEntry()
                }
            }
        }
    }
}
