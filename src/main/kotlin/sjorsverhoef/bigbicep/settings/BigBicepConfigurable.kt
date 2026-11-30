package sjorsverhoef.bigbicep.settings

import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.BoundConfigurable
import com.intellij.openapi.ui.DialogPanel
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.bindText
import com.intellij.ui.dsl.builder.panel
import sjorsverhoef.bigbicep.BigBicepBundle
import sjorsverhoef.bigbicep.lsp.BicepManagedPaths
import sjorsverhoef.bigbicep.lsp.BicepReleases

class BigBicepConfigurable : BoundConfigurable(BigBicepBundle.message("settings.display.name")) {

    override fun createPanel(): DialogPanel {
        val settings = BigBicepSettings.getInstance()
        return panel {
            group(BigBicepBundle.message("settings.group.languageServer")) {
                row(BigBicepBundle.message("settings.languageServer.path")) {
                    textFieldWithBrowseButton(FileChooserDescriptorFactory.singleFile())
                        .bindText(settings::languageServerPath)
                        .align(AlignX.FILL)
                        .comment(BigBicepBundle.message("settings.languageServer.path.description"))
                }
                row(BigBicepBundle.message("settings.languageServer.version")) {
                    textField()
                        .bindText(settings::languageServerVersion)
                        .comment(BigBicepBundle.message("settings.languageServer.version.description", BicepReleases.DEFAULT_LANGUAGE_SERVER_VERSION))
                }
                row(BigBicepBundle.message("settings.dotnet.path")) {
                    textFieldWithBrowseButton(FileChooserDescriptorFactory.singleFile())
                        .bindText(settings::dotnetPath)
                        .align(AlignX.FILL)
                        .comment(BigBicepBundle.message("settings.dotnet.path.description"))
                }
                row {
                    checkBox(BigBicepBundle.message("settings.dotnet.autoInstall"))
                        .bindSelected(settings::autoInstallDotnet)
                        .comment(BigBicepBundle.message("settings.dotnet.autoInstall.description", BicepManagedPaths.default.root))
                }
            }
            group(BigBicepBundle.message("settings.group.tools")) {
                row(BigBicepBundle.message("settings.bicepCli.path")) {
                    textFieldWithBrowseButton(FileChooserDescriptorFactory.singleFile())
                        .bindText(settings::bicepCliPath)
                        .align(AlignX.FILL)
                        .comment(BigBicepBundle.message("settings.bicepCli.path.description"))
                }
                row(BigBicepBundle.message("settings.azCli.path")) {
                    textFieldWithBrowseButton(FileChooserDescriptorFactory.singleFile())
                        .bindText(settings::azCliPath)
                        .align(AlignX.FILL)
                        .comment(BigBicepBundle.message("settings.azCli.path.description"))
                }
            }
        }
    }
}
