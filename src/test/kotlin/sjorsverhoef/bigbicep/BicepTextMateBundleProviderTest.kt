package sjorsverhoef.bigbicep

import com.intellij.testFramework.fixtures.BasePlatformTestCase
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

    fun testBicepFilesGetHighlightedByTextMate() {
        val file = myFixture.configureByText(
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

        val highlighter = com.intellij.openapi.editor.highlighter.EditorHighlighterFactory.getInstance()
            .createEditorHighlighter(project, file.virtualFile)
        highlighter.setText(file.text)
        val iterator = highlighter.createIterator(0)
        val tokenTypes = mutableSetOf<String>()
        while (!iterator.atEnd()) {
            tokenTypes += iterator.tokenType.toString()
            iterator.advance()
        }

        assertTrue(
            "Expected TextMate tokens, got $tokenTypes",
            tokenTypes.any { it.contains("source.bicep") },
        )
    }
}
