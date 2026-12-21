# NEXUS Mobile Agent

An Android-first personal AI agent prototype designed to assist with tasks on the device through Android's user-granted accessibility capabilities.

## Current status

Version 0.1.0 establishes the native Android shell and an explicitly enabled, passive Accessibility Service. This first version does not yet use AI or perform automated taps, typing, or navigation.

## Build

The project uses Gradle and Android Gradle Plugin. The GitHub Actions workflow builds a debug APK on pushes and pull requests.

## Safety and privacy

- Accessibility access is optional and must be enabled by the device owner.
- The initial service is passive and does not perform actions.
- AI provider connections are not included yet.
- A ChatGPT subscription does not automatically provide API access to a separate app.
- Future task execution should require clear user instructions and confirmation for sensitive actions.
