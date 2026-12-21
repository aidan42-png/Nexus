# NEXUS Mobile Agent

NEXUS is an Android on-device command assistant. It uses Android's built-in speech recognition (when available) and the Accessibility Service explicitly enabled by the device owner to interpret a limited set of commands and interact with visible app interfaces.

## Current features
- Text command interface and system speech-recognition input.
- Launch an installed app by its launcher name.
- Read text exposed by the active accessibility tree.
- Tap a visible accessible control by its displayed text or content description.
- Scroll the active screen up or down.
- Enter text into the currently focused editable, non-password field.
- Android Back and Home actions.
- GitHub Actions builds a debug APK artifact on pushes to main.

## Commands
- `open Chrome` (or another installed app's launcher name)
- `read screen`
- `tap Settings` (uses visible accessible labels)
- `scroll down` / `scroll up`
- `type hello world` (first focus a text field in the target app)
- `back` / `home`

## AI and privacy limitations
This project does not contain GPT, Claude/Opus, or a general-purpose local language model. It uses a transparent, rule-based command interpreter. GPT/Claude model access from a separate app requires an authorized integration and credentials; a ChatGPT subscription is not an API credential. No API key is embedded in this app. Speech recognition may be handled by Android's installed recognition provider and may require network access.

Android limits access to secure windows, password fields, protected app content, and some system actions. Accessibility permissions are powerful: enable NEXUS only if you trust this source. Actions are initiated from the user's explicit command. The app does not run unattended or bypass Android permission prompts.

## Build
GitHub Actions runs `gradle assembleDebug` and uploads `app-debug.apk` as the `nexus-mobile-agent-debug` artifact.
