package sjorsverhoef.bigbicep.json

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.jetbrains.jsonSchema.extension.JsonSchemaFileProvider
import com.jetbrains.jsonSchema.extension.JsonSchemaProviderFactory
import com.jetbrains.jsonSchema.extension.SchemaType
import com.jetbrains.jsonSchema.impl.JsonSchemaVersion

/** Completion and validation for `bicepconfig.json` using the schema shipped with the Bicep VS Code extension. */
class BicepConfigJsonSchemaProviderFactory : JsonSchemaProviderFactory {
    override fun getProviders(project: Project): List<JsonSchemaFileProvider> = listOf(BicepConfigJsonSchemaFileProvider)

    object BicepConfigJsonSchemaFileProvider : JsonSchemaFileProvider {
        const val FILE_NAME = "bicepconfig.json"
        const val SCHEMA_RESOURCE = "/schemas/bicepconfig.schema.json"

        override fun isAvailable(file: VirtualFile): Boolean = file.name == FILE_NAME
        override fun getName(): String = "Bicep configuration"
        override fun getSchemaFile(): VirtualFile? = JsonSchemaProviderFactory.getResourceFile(BicepConfigJsonSchemaProviderFactory::class.java, SCHEMA_RESOURCE)
        override fun getSchemaType(): SchemaType = SchemaType.embeddedSchema
        override fun getSchemaVersion(): JsonSchemaVersion = JsonSchemaVersion.SCHEMA_7
        override fun getRemoteSource(): String = "https://github.com/Azure/bicep/blob/main/src/vscode-bicep/resources/configuration/bicepconfig.schema.json"
    }
}
