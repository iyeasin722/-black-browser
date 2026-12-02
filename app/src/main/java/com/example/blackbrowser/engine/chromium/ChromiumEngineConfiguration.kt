package com.example.blackbrowser.engine.chromium

/**
 * Configuration blueprint for Phase 2+ Independent Chromium Integration.
 *
 * NOT IMPLEMENTED IN PHASE 1.
 *
 * Future requirements before activating this configuration:
 * - Chromium source checkout pinned to a security-maintained Android milestone
 * - GN and Ninja build configuration targeting arm64-v8a / armeabi-v7a / x86_64
 * - Android NDK toolchain & native shared library packaging (libblackchromium.so)
 * - Isolated multi-process Browser / Renderer / GPU service declarations in AndroidManifest.xml
 */
data class ChromiumEngineConfiguration(
    val enableHardwareAcceleratedCompositor: Boolean = true, // Phase 3 roadmap
    val enableCustomProtocolHandlers: Boolean = false,       // Phase 3 roadmap
    val enableNativeAdBlockerEngine: Boolean = false,        // Phase 4 roadmap
    val multiProcessRendererSandbox: Boolean = true,
    val remoteDebuggingPort: Int? = null,                    // Must remain null in release builds
)
