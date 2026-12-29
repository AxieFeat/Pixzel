# Preserve Arc safe-area metrics in the Pixzel host adapter (2026-12-29 UTC)

- Pixzel master 7715d482 mapped Arc public WindowMetrics to HostMetrics but omitted safeArea, silently replacing legitimate host insets with zero. The public Arc SafeArea contract in the selected Arc source 5c73abad defines unusable edges in logical display units.
- Copy all four finite logical inset values directly into public Pixzel Insets from the same borrowed immutable window observation. No scaling, backend accessor, dependency, module, publication or default configuration change. Pixzel root layout remains responsible for its own UI scale.
- Added two actual adapter source controls using the public Window metrics port: asymmetric fractional insets and nonuniform framebuffer scale, exact generation/status, zero/replaced insets and immutable previous observation while minimized.
- Source preflight and independent review only; JVM/physical native window qualification separately. No version/pin or remote publication workflow change.
