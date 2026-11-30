package sjorsverhoef.bigbicep

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.jetbrains.jsonSchema.ide.JsonSchemaService
import sjorsverhoef.bigbicep.json.BicepConfigJsonSchemaProviderFactory.BicepConfigJsonSchemaFileProvider

class BicepConfigJsonSchemaTest : BasePlatformTestCase() {

    fun testSchemaIsAppliedToBicepConfig() {
        val config = myFixture.configureByText("bicepconfig.json", """{"analyzers": {"core": {"rules": {}}}}""").virtualFile
        val other = myFixture.configureByText("settings.json", "{}").virtualFile

        assertTrue(BicepConfigJsonSchemaFileProvider.isAvailable(config))
        assertFalse(BicepConfigJsonSchemaFileProvider.isAvailable(other))

        val service = JsonSchemaService.Impl.get(project)
        val schemas = service.getSchemaFilesForFile(config)
        assertTrue("schemas for bicepconfig.json: $schemas", schemas.any { it.name == "bicepconfig.schema.json" })
        assertTrue(service.getSchemaFilesForFile(other).none { it.name == "bicepconfig.schema.json" })
    }

    fun testSchemaCompletionOffersKnownProperties() {
        myFixture.configureByText("bicepconfig.json", """{"<caret>"}""")
        val lookups = myFixture.completeBasic()?.map { it.lookupString }.orEmpty()
        assertTrue("completion: $lookups", lookups.containsAll(listOf("analyzers", "moduleAliases", "cloud")))
    }
}
