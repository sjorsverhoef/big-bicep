# Big Bicep

[![Build](https://github.com/sjorsverhoef/big-bicep/actions/workflows/build.yml/badge.svg)](https://github.com/sjorsverhoef/big-bicep/actions/workflows/build.yml)

<!-- Plugin description -->
**Big Bicep** brings [Azure Bicep](https://github.com/Azure/bicep) to every JetBrains IDE – including Rider and the
free IDEs – by integrating the official Bicep language server through [LSP4IJ](https://github.com/redhat-developer/lsp4ij).

Features:

- Syntax highlighting for `.bicep` and `.bicepparam` files using the official Bicep TextMate grammar,
  enriched with semantic tokens from the language server
- Diagnostics, completion, hover, go to definition, find usages, rename, document symbols, formatting,
  code actions and code lenses, all provided by Bicep.LangServer
- Planned: automatic download of the language server and the .NET runtime, `bicep build` / `decompile` /
  `format` / `lint` actions, linter configuration helpers, and `az deployment what-if` integration
<!-- Plugin description end -->

## Status

Early development (Phase 0 scaffold). See [CHANGELOG.md](CHANGELOG.md).

## Requirements

- A JetBrains IDE 2026.1 or newer (IntelliJ IDEA, Rider, PyCharm, WebStorm, GoLand, CLion, …)
- The [LSP4IJ](https://plugins.jetbrains.com/plugin/23257-lsp4ij) plugin (installed automatically as a dependency)
- The [.NET 10 runtime](https://dotnet.microsoft.com/download/dotnet/10.0)
- `bicep-langserver.zip` from a [Bicep release](https://github.com/Azure/bicep/releases), extracted somewhere on disk
  (automatic download is planned)

Configure the paths under **Settings | Languages & Frameworks | Big Bicep**.

## Development

```bash
./gradlew buildPlugin      # build the plugin zip into build/distributions
./gradlew check            # run tests
./gradlew verifyPlugin     # run the IntelliJ Plugin Verifier against the recommended IDEs and Rider
./gradlew runIde           # start a sandbox IDE with the plugin installed
```

The project uses the [IntelliJ Platform Gradle Plugin](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html)
and follows the layout of the [IntelliJ Platform Plugin Template](https://github.com/JetBrains/intellij-platform-plugin-template).
A JDK 21 is resolved automatically through the Foojay toolchain resolver.

### Layout

| Path | Purpose |
|---|---|
| `src/main/kotlin/sjorsverhoef/bigbicep/lsp` | LSP4IJ server factory, connection provider and language client |
| `src/main/kotlin/sjorsverhoef/bigbicep/settings` | Persistent settings and the settings page |
| `src/main/kotlin/sjorsverhoef/bigbicep/textmate` | Registers the TextMate bundle |
| `src/main/textmate/bicep` | The Bicep TextMate bundle (grammar copied from Azure/bicep, MIT) |
| `src/main/resources/META-INF/plugin.xml` | Plugin descriptor |

## License

MIT – see [LICENSE](LICENSE). The bundled Bicep grammar and the Bicep logo/file icons are
© Microsoft Corporation, MIT licensed (`src/main/textmate/bicep/LICENSE.bicep.txt`).
