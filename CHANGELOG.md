# Changelog

## [Unreleased] - Stage 1 & 2 (Crash Audit + Sensitivity Engine)
### Fixed
- Prevented `MainActivity` recreation crashes when connecting/disconnecting USB/Bluetooth mice and keyboards (`android:configChanges`).
- Fixed `FloatingOverlayService.onStartCommand()` overwriting the DeX `WindowManager` instance.
- Fixed `Choreographer` and `InputInjector.onTouchVisual` callback leaks in `onDestroy()`.
- Removed per-frame `SharedPreferences` reads from `cursorView.onDraw()`.

### Added
- `SensitivityPrefs.kt`: Persistent X/Y sensitivity (1–200), pointer speed (1–100), acceleration toggle & curve, smooth movement toggle, and reset-to-default.
- `DeviceMonitor.kt`: Real-time Android `InputManager` scanner for connected external USB/Bluetooth mice and keyboards.
- DPI/resolution-normalized coordinate scaling in `FloatingOverlayService` for consistent aim across phone screens and Samsung DeX monitors.

## [Unreleased] - Stage 3 (Premium Gaming UI Redesign + Sensitivity & Devices)
### Fixed
- Resolved missing field declarations (`cachedCursorStyle`, `cachedSensCfg`, `cachedDpiScale`) in `FloatingOverlayService.kt`.

### Added
- Redesigned `Theme.kt` with `#101426` Midnight background, `#287BFF` Electric Blue, `#8B5CF6` Neon Purple, `#20D9FF` Cyan, and `#20D6A0` Gaming Green.
- Added dedicated `SensitivityScreen.kt` with X/Y (1–200), Pointer Speed (1–100), Acceleration curve, Smooth Movement toggle, Reset button, and interactive Live Sensitivity Test Pad.
- Upgraded `DevicesAndActivationScreen.kt` with live USB/Bluetooth Mouse & Keyboard detection and Reconnect/Disconnect controls.

## [Unreleased] - Stage 3 Part 2 & Stage 4 (Dashboard, Settings & Unit Tests)
### Added
- Redesigned `HomeScreen.kt` with Premium Gaming Dashboard header, live mouse/keyboard status chips, quick sensitivity summary, gradient Add Game CTA, and modern game library cards.
- Redesigned `SettingsScreen.kt` with Dark Theme toggle, Haptic Feedback, Show Touch Points, Support link, Privacy Policy, App Info, and Reset App Settings.
- Added JUnit 4 unit test suite (`NexusEngineUnitTest.kt`) covering sensitivity configuration defaults and device connection state.
