# NEXUS Mobile Agent

NEXUS is an Android phone agent with a locally running **Qwen3.5-4B** language model. It does not call GPT, Claude, Gemini, or a paid hosted AI API.

## Local AI brain

- Model: `Qwen/Qwen3.5-4B`, distributed as a compatible LiteRT-LM model by `litert-community/Qwen3.5-4B`.
- Quantized model file: `Qwen3.5-4B_mixed_int4.litertlm` (about 2.75 GB).
- Runtime: LiteRT-LM Android 0.16.1. LiteRT-LM is only the inference engine; **Qwen3.5-4B is the AI model**.
- Backend: Android GPU.
- The app offers an in-app download over Wi-Fi or import of a compatible `.litertlm` file.
- After the model is downloaded, chat inference runs locally and does not require an API key or an internet connection.

The model is large. The phone needs several GB of free storage and sufficient available memory. Speed and whether GPU initialization succeeds depend on the device and Android GPU driver. The app must be tested on the target phone before claiming full compatibility.

## Phone actions

With the NEXUS Accessibility Service explicitly enabled by the device owner, the current command layer can:
- Launch an installed app by its launcher name.
- Read text exposed by the active accessibility tree.
- Tap a visible accessible control by its displayed text or content description.
- Scroll the active screen up or down.
- Enter text into the currently focused editable, non-password field.
- Perform Android Back and Home actions.
- Accept speech through Android's installed speech-recognition provider.

## Current limitations

The Qwen model is connected for general chat. The current phone-control layer still uses explicit command parsing for actions; it is **not yet a fully autonomous multi-step computer-use agent**. It does not yet give Qwen a verified tool-calling loop that plans, executes, observes, and retries tasks. Screen reading is limited to accessibility-exposed text; secure windows and protected app content remain inaccessible.

Accessibility permissions are powerful. Enable NEXUS only if you trust this source. The app does not bypass Android permission prompts or access password fields.

## Build

GitHub Actions runs `gradle assembleDebug` and uploads `app-debug.apk` as the `nexus-mobile-agent-debug` artifact.
