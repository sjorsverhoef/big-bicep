package sjorsverhoef.bigbicep.lsp

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.editor.impl.DocumentMarkupModel
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.newvfs.impl.VfsRootAccess
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.redhat.devtools.lsp4ij.LanguageServerManager
import com.redhat.devtools.lsp4ij.ServerStatus
import com.redhat.devtools.lsp4ij.features.semanticTokens.viewProvider.LSPSemanticTokensFileViewProvider
import com.redhat.devtools.lsp4ij.installation.download.DownloadUtils
import sjorsverhoef.bigbicep.lsp.install.BicepLanguageServerDownloader
import sjorsverhoef.bigbicep.settings.BigBicepSettings
import java.nio.file.Files
import java.nio.file.Paths

/**
 * Drives the real language server through LSP4IJ inside the test IDE: opening a `.bicep` file must start
 * `Bicep.LangServer`, publish diagnostics that show up as error highlights, and provide semantic tokens from which
 * LSP4IJ builds word-level PSI elements (what Ctrl/Cmd+hover and highlight-usages operate on).
 *
 * Needs network access and a .NET runtime; enabled with `BIGBICEP_LS_SMOKE=1` like [BicepLanguageServerSmokeTest].
 * `BIGBICEP_LS_CACHE` may point to a directory to reuse the download between runs.
 */
class BicepLanguageServerIntegrationTest : BasePlatformTestCase() {

    private val enabled = System.getenv("BIGBICEP_LS_SMOKE") == "1"

    override fun setUp() {
        super.setUp()
        if (!enabled) return
        val root = System.getenv("BIGBICEP_LS_CACHE")?.let(Paths::get) ?: Files.createTempDirectory("bigbicep-it")
        val dll = BicepLanguageServerDownloader(BicepManagedPaths(root), DownloadUtils::download)
            .install(BicepReleases.DEFAULT_LANGUAGE_SERVER_VERSION, EmptyProgressIndicator())
        BigBicepSettings.getInstance().languageServerPath = dll.toString()
        System.setProperty(BicepClientFeatures.ENABLED_IN_TESTS_PROPERTY, "true")
    }

    override fun tearDown() {
        try {
            if (enabled) {
                System.clearProperty(BicepClientFeatures.ENABLED_IN_TESTS_PROPERTY)
                BigBicepSettings.getInstance().languageServerPath = ""
                LanguageServerManager.getInstance(project).stop("bicep")
            }
        } finally {
            super.tearDown()
        }
    }

    fun testDiagnosticsAndSemanticTokens() {
        if (!enabled) {
            println("Skipping ${javaClass.simpleName}: BIGBICEP_LS_SMOKE is not set")
            return
        }
        val text = """
            param location string = 1
            output loc string = location
        """.trimIndent()
        // A real file: the Bicep server resolves modules/bicepconfig.json relative to file:// URIs.
        val dir = Files.createTempDirectory("bigbicep-it-project").toRealPath()
        VfsRootAccess.allowRootAccess(testRootDisposable, dir.toString())
        val path = Files.writeString(dir.resolve("main.bicep"), text)
        val virtualFile = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(path)!!
        myFixture.openFileInEditor(virtualFile)
        assertEquals(text, myFixture.editor.document.text)

        val serverFuture = LanguageServerManager.getInstance(project).getLanguageServer("bicep", virtualFile)
        val server = waitForValue("language server to start", 180_000) { if (serverFuture.isDone) serverFuture.get() else null }
        assertNotNull("No language server for $virtualFile", server)
        assertEquals(ServerStatus.started, server.serverWrapper.serverStatus)

        val errors = waitForValue("error diagnostics", 90_000) {
            errorHighlights().takeIf { it.isNotEmpty() }
        }
        val typeError = errors.firstOrNull { it.description.orEmpty().contains("Expected a value of type \"string\"") }
        assertNotNull("Expected the Bicep type error among $errors", typeError)
        assertEquals(TextRange(text.indexOf("1"), text.indexOf("1") + 1), TextRange(typeError!!.startOffset, typeError.endOffset))

        val usageOffset = text.lastIndexOf("location")
        val element = waitForValue("semantic token PSI", 60_000) {
            val provider = myFixture.file.viewProvider as? LSPSemanticTokensFileViewProvider ?: return@waitForValue null
            if (!provider.isEnabled) return@waitForValue null
            myFixture.file.findElementAt(usageOffset)?.takeIf { it.textRange.length < text.length }
        }
        assertEquals("location", element.text)
        assertEquals(TextRange(usageOffset, usageOffset + "location".length), element.textRange)
    }

    /** Diagnostics arrive asynchronously; in tests LSP4IJ renders them through a highlighting pass. */
    private fun errorHighlights(): List<HighlightInfo> {
        val fromPass = myFixture.doHighlighting(HighlightSeverity.ERROR)
        val markup = DocumentMarkupModel.forDocument(myFixture.editor.document, project, false)
        val fromMarkup = markup?.allHighlighters.orEmpty().mapNotNull { HighlightInfo.fromRangeHighlighter(it) }
        return (fromPass + fromMarkup).filter { it.severity == HighlightSeverity.ERROR }.distinctBy { it.startOffset to it.description }
    }

    private fun <T : Any> waitForValue(what: String, timeoutMs: Long, supplier: () -> T?): T {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            supplier()?.let { return it }
            PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
            ApplicationManager.getApplication().invokeAndWait { }
            Thread.sleep(200)
        }
        throw AssertionError("Timed out waiting for $what")
    }
}
