<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# Big Bicep Changelog

## [Unreleased]

### Added

- Ctrl/Cmd+click (Go to Declaration) on a declared name, such as a parameter, variable or resource, now goes to its
  usage, or lists the usages to choose from when there are several.

### Fixed

- Installing or updating the plugin now asks for an IDE restart. Without one the language server did not start, so
  completion, diagnostics and navigation were missing until the IDE was restarted.

## [0.1.3] - 2026-12-10

### Fixed

- Ctrl/Cmd+hover could underline the whole file, keywords or comments, and Ctrl/Cmd+click could jump to the start of
  the file with "It's the only usage". Hover now underlines only the word the language server links, whether or not
  semantic tokens are loaded, and no longer leaves the previous symbol underlined when the pointer moves on.
- Files that were already open when the language server started (e.g. restored at IDE startup) got no semantic token
  colouring until they were edited.

## [0.1.2] - 2026-12-09

### Fixed

- Ctrl/Cmd+hover no longer highlights keywords or unresolved references, or falls back to a whole-file highlight
  when a semantic token is unavailable.

## [0.1.1] - 2026-12-09

### Fixed

- Ctrl/Cmd+hover, highlight usages and word selection now operate on the identifier under the cursor instead of the
  whole file (LSP4IJ semantic-tokens view provider is registered for the Bicep language)
- `Bicep` and `Bicep Parameters` file types had the same display name
- The language server failed to start when the project directory did not exist (e.g. LightEdit); it now falls back
  to the server's own directory
- The language server is no longer started (or downloaded) while running unit tests

## [0.1.0] - 2026-11-30

### Added

- Project scaffold based on the IntelliJ Platform Plugin Template
- Syntax highlighting for `.bicep` and `.bicepparam` files via the official Bicep TextMate grammar
- Bicep language server integration through LSP4IJ (`dotnet Bicep.LangServer.dll --stdio`)
- Automatic download of the Bicep language server (pinned release, overridable in the settings)
- .NET runtime detection (`dotnet --list-runtimes`) with optional private installation of the required runtime via Microsoft's `dotnet-install` script
- Settings page for the language server version/path, dotnet path and auto-install, bicep CLI and az CLI paths
- `Tools | Big Bicep` actions to restart or reinstall the language server
- JSON schema for `bicepconfig.json` (completion and validation)
- Dedicated `Bicep` and `Bicep Parameters` file types (icons use the official Bicep logo) with line/block
  commenting; TextMate colouring is kept and the IDE no longer advertises other Bicep plugins for these files

[Unreleased]: https://github.com/sjorsverhoef/big-bicep/compare/v0.1.3...HEAD
[0.1.3]: https://github.com/sjorsverhoef/big-bicep/compare/v0.1.2...v0.1.3
[0.1.2]: https://github.com/sjorsverhoef/big-bicep/compare/v0.1.1...v0.1.2
[0.1.1]: https://github.com/sjorsverhoef/big-bicep/compare/v0.1.0...v0.1.1
[0.1.0]: https://github.com/sjorsverhoef/big-bicep/commits/v0.1.0
