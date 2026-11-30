package sjorsverhoef.bigbicep.settings

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.util.xmlb.XmlSerializerUtil

/**
 * Application-level settings. All paths are optional overrides; empty means "resolve automatically".
 */
@State(name = "BigBicepSettings", storages = [Storage("bigBicep.xml")])
class BigBicepSettings : PersistentStateComponent<BigBicepSettings.State> {

    class State {
        /** Path to `Bicep.LangServer.dll`. */
        var languageServerPath: String = ""

        /** Bicep release to download when [languageServerPath] is empty; empty means the plugin default. */
        var languageServerVersion: String = ""

        /** Download a private .NET runtime when no suitable `dotnet` is found. */
        var autoInstallDotnet: Boolean = true

        /** Path to the `dotnet` host executable. */
        var dotnetPath: String = ""

        /** Path to the `bicep` CLI executable. */
        var bicepCliPath: String = ""

        /** Path to the `az` CLI executable. */
        var azCliPath: String = ""
    }

    private var state = State()

    override fun getState(): State = state

    override fun loadState(state: State) {
        XmlSerializerUtil.copyBean(state, this.state)
    }

    var languageServerPath: String
        get() = state.languageServerPath
        set(value) { state.languageServerPath = value.trim() }

    var languageServerVersion: String
        get() = state.languageServerVersion
        set(value) { state.languageServerVersion = value.trim().removePrefix("v") }

    var autoInstallDotnet: Boolean
        get() = state.autoInstallDotnet
        set(value) { state.autoInstallDotnet = value }

    var dotnetPath: String
        get() = state.dotnetPath
        set(value) { state.dotnetPath = value.trim() }

    var bicepCliPath: String
        get() = state.bicepCliPath
        set(value) { state.bicepCliPath = value.trim() }

    var azCliPath: String
        get() = state.azCliPath
        set(value) { state.azCliPath = value.trim() }

    companion object {
        fun getInstance(): BigBicepSettings = ApplicationManager.getApplication().getService(BigBicepSettings::class.java)
    }
}
