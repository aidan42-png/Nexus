# NEXUS Mobile Agent

NEXUS is an Android accessibility-based device-control prototype.

## Included
- Explicit user-enabled Android Accessibility Service.
- Read visible, exposed screen text on demand.
- Tap at entered screen pixel coordinates.
- Swipe upward.
- Enter text into the currently focused, editable, non-password field.
- Back and Home system actions.
- Quick launch for browser and Android Settings.
- GitHub Actions builds a debug APK and uploads it as an artifact.

## Important limits
- This build does not contain or connect to GPT, Claude, or another AI model. ChatGPT subscriptions do not provide API access to third-party apps. Do not represent the current build as an autonomous AI agent.
- Android restricts access to secure windows, password fields, some app content, and protected system actions.
- Screen coordinates depend on device resolution and orientation.
- Accessibility access is powerful. Enable it only if you trust this app and understand that it can inspect and interact with visible UI.
- Actions are triggered by explicit taps in the NEXUS interface; there is no background autonomous execution.

## Build
GitHub Actions runs `gradle assembleDebug` on pushes to `main`. The debug APK is published as the `nexus-mobile-agent-debug` workflow artifact.
