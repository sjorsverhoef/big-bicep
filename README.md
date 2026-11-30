# Big Bicep

[![Build](https://github.com/sjorsverhoef/big-bicep/actions/workflows/build.yml/badge.svg)](https://github.com/sjorsverhoef/big-bicep/actions/workflows/build.yml)
[![Version](https://img.shields.io/jetbrains/plugin/v/36632-big-bicep.svg)](https://plugins.jetbrains.com/plugin/36632-big-bicep)
[![Downloads](https://img.shields.io/jetbrains/plugin/d/36632-big-bicep.svg)](https://plugins.jetbrains.com/plugin/36632-big-bicep)

<!-- Plugin description -->
**Big Bicep** brings [Azure Bicep](https://github.com/Azure/bicep) to every JetBrains IDE – including Rider and the
free IDEs – by integrating the official Bicep language server through [LSP4IJ](https://github.com/redhat-developer/lsp4ij).

Features:

- Syntax highlighting for `.bicep` and `.bicepparam` files using the official Bicep TextMate grammar,
  enriched with semantic tokens from the language server
- Diagnostics, completion, hover, go to definition, find usages, rename, document symbols, formatting,
  code actions and code lenses, all provided by Bicep.LangServer
- Zero setup: the language server is downloaded on first use and, if no .NET 10 runtime is found, a private
  copy of the runtime is installed for the plugin (both can be overridden in the settings)
- Completion and validation for `bicepconfig.json`
- Planned: `bicep build` / `decompile` / `format` / `lint` actions, linter configuration helpers, and
  `az deployment what-if` integration
<!-- Plugin description end -->

## Installation

- **JetBrains Marketplace**: <kbd>Settings</kbd> › <kbd>Plugins</kbd> › <kbd>Marketplace</kbd> › search for
  "Big Bicep" › <kbd>Install</kbd>, or install from the
  [plugin page](https://plugins.jetbrains.com/plugin/36632-big-bicep).
- **Manually**: download the zip from the [latest release](https://github.com/sjorsverhoef/big-bicep/releases/latest)
  and use <kbd>Settings</kbd> › <kbd>Plugins</kbd> › <kbd>⚙️</kbd> › <kbd>Install plugin from disk…</kbd>.

Then open any `.bicep` or `.bicepparam` file; the language server is downloaded on first use.

## Status

Early access (0.x). See [CHANGELOG.md](CHANGELOG.md); bugs and ideas go to the
[issue tracker](https://github.com/sjorsverhoef/big-bicep/issues).

## Requirements

- A JetBrains IDE 2026.1 or newer (IntelliJ IDEA, Rider, PyCharm, WebStorm, GoLand, CLion, …)
- The [LSP4IJ](https://plugins.jetbrains.com/plugin/23257-lsp4ij) plugin (installed automatically as a dependency)
- Network access on first use: the plugin downloads `bicep-langserver.zip` from the
  [Bicep releases](https://github.com/Azure/bicep/releases) (about 65 MB) and, when no `dotnet` with the
  .NET 10 runtime is found on the machine, the runtime via Microsoft's
  [dotnet-install script](https://learn.microsoft.com/dotnet/core/tools/dotnet-install-script).
  Everything lands in `<IDE system directory>/big-bicep`.

Offline or locked-down machines can point the plugin to an existing `Bicep.LangServer.dll` and `dotnet` under
**Settings | Languages & Frameworks | Big Bicep**; the automatic .NET installation can be disabled there as well.
**Tools | Big Bicep** offers actions to restart or reinstall the language server; the LSP4IJ console
(**View | Tool Windows | Language Servers**) shows installation output and the LSP traffic.

## Development

```bash
./gradlew buildPlugin      # build the plugin zip into build/distributions
./gradlew check            # run tests (set BIGBICEP_LS_SMOKE=1 to also download the real language server and run an LSP handshake)
./gradlew verifyPlugin     # run the IntelliJ Plugin Verifier against the recommended IDEs and Rider
./gradlew runIde           # start a sandbox IntelliJ IDEA with the plugin installed
./gradlew runRider         # same for Rider; add -PriderLocalPath=/path/to/Rider.app to reuse an installed Rider
```

The project uses the [IntelliJ Platform Gradle Plugin](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html)
and follows the layout of the [IntelliJ Platform Plugin Template](https://github.com/JetBrains/intellij-platform-plugin-template).
A JDK 21 is resolved automatically through the Foojay toolchain resolver.

### Layout

| Path | Purpose |
|---|---|
| `src/main/kotlin/sjorsverhoef/bigbicep/lang` | `Bicep` / `Bicep Parameters` file types, marker language, minimal PSI and commenter |
| `src/main/kotlin/sjorsverhoef/bigbicep/lsp` | LSP4IJ server factory, connection provider, language client and toolchain resolution |
| `src/main/kotlin/sjorsverhoef/bigbicep/lsp/install` | LSP4IJ `ServerInstaller`: language server download and .NET runtime installation |
| `src/main/kotlin/sjorsverhoef/bigbicep/json` | `bicepconfig.json` JSON schema provider (schema in `src/main/resources/schemas`) |
| `src/main/kotlin/sjorsverhoef/bigbicep/settings` | Persistent settings and the settings page |
| `src/main/kotlin/sjorsverhoef/bigbicep/textmate` | Registers the TextMate bundle |
| `src/main/textmate/bicep` | The Bicep TextMate bundle (grammar copied from Azure/bicep, MIT) |
| `src/main/resources/META-INF/plugin.xml` | Plugin descriptor |

## License

MIT – see [LICENSE](LICENSE). The bundled Bicep grammar, `bicepconfig.json` schema and the Bicep logo/file icons are
© Microsoft Corporation, MIT licensed (`src/main/textmate/bicep/LICENSE.bicep.txt`).
