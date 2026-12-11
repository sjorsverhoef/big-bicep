package sjorsverhoef.bigbicep.lsp

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.codeInsight.navigation.CtrlMouseHandler2
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.navigation.NavigationItem
import com.intellij.openapi.actionSystem.IdeActions
import com.intellij.openapi.actionSystem.MouseShortcut
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.editor.EditorMouseHoverPopupManager
import com.intellij.openapi.editor.event.EditorMouseEvent
import com.intellij.openapi.editor.event.EditorMouseEventArea
import com.intellij.openapi.editor.impl.DocumentMarkupModel
import com.intellij.openapi.editor.markup.HighlighterLayer
import com.intellij.openapi.keymap.KeymapManager
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.newvfs.impl.VfsRootAccess
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.TestApplicationManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.redhat.devtools.lsp4ij.LanguageServerManager
import com.redhat.devtools.lsp4ij.ServerStatus
import com.redhat.devtools.lsp4ij.installation.download.DownloadUtils
import sjorsverhoef.bigbicep.lang.BicepGotoDeclarationHandler
import sjorsverhoef.bigbicep.lsp.install.BicepLanguageServerDownloader
import sjorsverhoef.bigbicep.settings.BigBicepSettings
import java.awt.event.MouseEvent
import java.nio.file.Files
import java.nio.file.Paths

/**
 * Drives the real language server through LSP4IJ inside the test IDE: opening a `.bicep` file must start
 * `Bicep.LangServer`, publish diagnostics that show up as error highlights, colour the file with semantic tokens, and
 * make Ctrl/Cmd+hover and go to declaration work on the symbol under the pointer.
 *
 * Needs network access and a .NET runtime; enabled with `BIGBICEP_LS_SMOKE=1` like [BicepLanguageServerSmokeTest].
 * `BIGBICEP_LS_CACHE` may point to a directory to reuse the download between runs.
 */
class BicepLanguageServerIntegrationTest : BasePlatformTestCase() {

    private val enabled = System.getenv("BIGBICEP_LS_SMOKE") == "1"

    override fun setUp() {
        if (enabled) {
            TestApplicationManager.getInstance()
            EditorMouseHoverPopupManager.getInstance()
        }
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
            @description('Deployment location') // trailing comment
            param location string = 1
            param tags object
            output loc string = location
            output unresolved string = missingSymbol
            output first object = tags
            output second object = tags
        """.trimIndent()
        // A real file: the Bicep server resolves modules/bicepconfig.json relative to file:// URIs.
        val dir = Files.createTempDirectory("bigbicep-it-project").toRealPath()
        VfsRootAccess.allowRootAccess(testRootDisposable, dir.toString())
        val path = Files.writeString(dir.resolve("main.bicep"), text)
        val virtualFile = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(path)!!
        myFixture.openFileInEditor(virtualFile)
        assertEquals(text, myFixture.editor.document.text)
        // As for a file restored at IDE startup: highlighted, and so asked for its semantic tokens, before the server
        // has registered them.
        myFixture.doHighlighting()

        val serverFuture = LanguageServerManager.getInstance(project).getLanguageServer("bicep", virtualFile)
        val server = waitForValue("language server to start", 180_000) { if (serverFuture.isDone) serverFuture.get() else null }
        assertNotNull("No language server for $virtualFile", server)
        assertEquals(ServerStatus.started, server.serverWrapper.serverStatus)

        // No semantic tokens are loaded at this point; hover and navigation must not need them.
        val declaration = TextRange.from(text.indexOf("location string"), "location".length)
        val usage = TextRange.from(text.lastIndexOf("location"), "location".length)
        assertEquals(usage, myFixture.file.findElementAt(usage.startOffset)!!.textRange)

        // The server answers for the keyword and the comment too, with the declared name as the origin of the answer.
        // Twice each: an answer must not turn the text into a link for the next hover.
        for (word in listOf("param", "trailing", "output", "missingSymbol")) {
            repeat(2) { assertEmpty("Hover on '$word'", hoverRanges(text.indexOf(word) + 1)) }
        }
        // A declared name leads to its usages, if it has any.
        assertEquals(listOf(declaration), hoverRanges(declaration.startOffset + 1))
        assertEmpty(hoverRanges(text.indexOf("loc string") + 1))
        assertEquals(listOf(usage), hoverRanges(usage.startOffset + 1))
        // Moving on to text that links nowhere drops the underline again, whether or not the server answers for it.
        assertEmpty(hoverRanges(text.indexOf("missingSymbol") + 1))
        assertEquals(listOf(usage), hoverRanges(usage.startOffset + 1))
        assertEmpty(hoverRanges(text.indexOf("output") + 1))

        // From a usage to the declaration, and from the declaration to its only usage.
        assertEquals(declaration.startOffset, goToDeclarationFrom(usage.startOffset + 1))
        assertEquals(usage.startOffset, goToDeclarationFrom(declaration.startOffset + 1))
        // From the keyword to the declared name, as LSP4IJ does on its own.
        assertEquals(declaration.startOffset, goToDeclarationFrom(text.indexOf("param") + 1))
        // Several usages are offered to choose from, told apart by their line of code and position.
        val tags = text.indexOf("tags object")
        val usages = BicepGotoDeclarationHandler().getGotoDeclarationTargets(myFixture.file.findElementAt(tags), tags, myFixture.editor)
        assertEquals(
            listOf("output first object = tags (main.bicep:6)", "output second object = tags (main.bicep:7)"),
            usages.orEmpty().map { (it as NavigationItem).presentation!!.run { "$presentableText ($locationString)" } },
        )
        assertEquals(listOf(text.indexOf("tags", tags + 1), text.lastIndexOf("tags")), usages.orEmpty().map { it!!.textOffset })

        val errors = waitForValue("error diagnostics", 90_000) {
            errorHighlights().takeIf { it.isNotEmpty() }
        }
        val typeError = errors.firstOrNull { it.description.orEmpty().contains("Expected a value of type \"string\"") }
        assertNotNull("Expected the Bicep type error among $errors", typeError)
        assertEquals(TextRange(text.indexOf("1"), text.indexOf("1") + 1), TextRange(typeError!!.startOffset, typeError.endOffset))

        waitForValue("semantic token colouring", 60_000) {
            myFixture.doHighlighting(HighlightSeverity.INFORMATION)
                .firstOrNull { it.severity == HighlightSeverity.INFORMATION && TextRange(it.startOffset, it.endOffset) == usage }
        }
    }

    private fun goToDeclarationFrom(offset: Int): Int {
        myFixture.editor.caretModel.moveToOffset(offset)
        myFixture.performEditorAction(IdeActions.ACTION_GOTO_DECLARATION)
        PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
        return myFixture.editor.caretModel.offset
    }

    private fun hoverRanges(offset: Int): List<TextRange> {
        val editor = myFixture.editor
        val modifiers = KeymapManager.getInstance().activeKeymap.getShortcuts(IdeActions.ACTION_GOTO_DECLARATION)
            .filterIsInstance<MouseShortcut>()
            .first { it.button == MouseEvent.BUTTON1 && it.clickCount == 1 }.modifiers
        val position = editor.offsetToLogicalPosition(offset)
        val point = editor.logicalPositionToXY(position)
        val mouse = MouseEvent(
            editor.contentComponent, MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), modifiers,
            point.x, point.y, point.x, point.y, 0, false, MouseEvent.NOBUTTON,
        )
        val handler = project.getService(CtrlMouseHandler2::class.java)
        handler.mouseMoved(
            EditorMouseEvent(
                editor, mouse, EditorMouseEventArea.EDITING_AREA, offset, position,
                editor.offsetToVisualPosition(offset), true, null, null, null,
            ),
        )
        val job = checkNotNull(handler.handlerJob())
        PlatformTestUtil.waitWithEventsDispatching("Bicep hover highlighting", { job.isCompleted }, 10)
        PlatformTestUtil.dispatchAllEventsInIdeEventQueue()
        return editor.markupModel.allHighlighters.filter { it.layer == HighlighterLayer.HYPERLINK }.map { it.textRange }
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
