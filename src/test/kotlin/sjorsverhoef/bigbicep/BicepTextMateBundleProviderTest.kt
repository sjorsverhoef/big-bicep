package sjorsverhoef.bigbicep

import com.intellij.openapi.editor.highlighter.EditorHighlighterFactory
import com.intellij.openapi.fileTypes.PlainTextLikeFileType
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import sjorsverhoef.bigbicep.lang.BicepFileType
import sjorsverhoef.bigbicep.lang.BicepLanguage
import sjorsverhoef.bigbicep.lang.BicepParamFileType
import sjorsverhoef.bigbicep.textmate.BicepTextMateBundleProvider
import java.nio.file.Files

class BicepTextMateBundleProviderTest : BasePlatformTestCase() {

    fun testBundleIsResolvedFromSourceTree() {
        val bundles = BicepTextMateBundleProvider().getBundles()

        assertSize(1, bundles)
        val bundle = bundles.single()
        assertEquals(BicepTextMateBundleProvider.BUNDLE_NAME, bundle.name)
        assertTrue(Files.isRegularFile(bundle.path.resolve("package.json")))
        assertTrue(Files.isRegularFile(bundle.path.resolve("bicep.tmlanguage")))
        assertTrue(Files.isRegularFile(bundle.path.resolve("language-configuration.json")))
    }

    fun testBicepFilesHaveDedicatedFileTypes() {
        val bicep = myFixture.configureByText("main.bicep", "param x string").virtualFile
        val params = myFixture.configureByText("main.bicepparam", "using 'main.bicep'").virtualFile

        // Plain-text-like types make the IDE advertise other Bicep plugins on every opened file.
        assertSame(BicepFileType, bicep.fileType)
        assertSame(BicepParamFileType, params.fileType)
        assertFalse(bicep.fileType is PlainTextLikeFileType)
        assertFalse(params.fileType is PlainTextLikeFileType)
        assertSame(BicepLanguage, BicepFileType.language)
        assertSame(BicepLanguage, BicepParamFileType.language)
        assertSame(BicepLanguage, myFixture.psiManager.findFile(bicep)!!.language)
        assertSame(BicepLanguage, myFixture.psiManager.findFile(params)!!.language)
        assertSame(BicepParamFileType, myFixture.psiManager.findFile(params)!!.fileType)
    }

    fun testBicepFilesGetHighlightedByTextMate() {
        assertHighlightedByTextMate(
            "main.bicep",
            """
            // comment
            param location string = resourceGroup().location
            resource sa 'Microsoft.Storage/storageAccounts@2023-01-01' = {
              name: 'st${'$'}{uniqueString(resourceGroup().id)}'
              location: location
            }
            """.trimIndent(),
        )
        assertHighlightedByTextMate(
            "main.bicepparam",
            """
            using 'main.bicep'
            param location = 'westeurope'
            """.trimIndent(),
        )
    }

    fun testLineComment() {
        myFixture.configureByText("main.bicep", "param <caret>location string")
        myFixture.performEditorAction("CommentByLineComment")
        // Whether a space follows the prefix depends on the code style, so only check the prefix itself.
        assertEquals("// param location string", myFixture.editor.document.text.replaceFirst(Regex("^//\\s*"), "// "))
    }

    private fun assertHighlightedByTextMate(fileName: String, text: String) {
        val file = myFixture.configureByText(fileName, text)
        val highlighter = EditorHighlighterFactory.getInstance().createEditorHighlighter(project, file.virtualFile)
        highlighter.setText(file.text)
        val iterator = highlighter.createIterator(0)
        val tokenTypes = mutableSetOf<String>()
        while (!iterator.atEnd()) {
            tokenTypes += iterator.tokenType.toString()
            iterator.advance()
        }
        assertTrue("Expected TextMate tokens for $fileName, got $tokenTypes", tokenTypes.any { it.contains("source.bicep") })
    }
}
