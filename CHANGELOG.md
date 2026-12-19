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
