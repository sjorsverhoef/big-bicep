<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# Big Bicep Changelog

## [Unreleased]

### Added

- Project scaffold based on the IntelliJ Platform Plugin Template
- Syntax highlighting for `.bicep` and `.bicepparam` files via the official Bicep TextMate grammar
- Bicep language server integration through LSP4IJ (`dotnet Bicep.LangServer.dll --stdio`)
- Automatic download of the Bicep language server (pinned release, overridable in the settings)
- .NET runtime detection (`dotnet --list-runtimes`) with optional private installation of the required runtime via Microsoft's `dotnet-install` script
- Settings page for the language server version/path, dotnet path and auto-install, bicep CLI and az CLI paths
- `Tools | Big Bicep` actions to restart or reinstall the language server
- JSON schema for `bicepconfig.json` (completion and validation)
- File icons for Bicep files using the official Bicep logo
