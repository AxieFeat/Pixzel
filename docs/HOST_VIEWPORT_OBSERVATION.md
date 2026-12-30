# Coherent host viewport observations

The Pixzel runtime places and submits one immutable host observation with one
local UI scale and text scale. This follows the Arc safe-area and pointer-observation
integration without changing the public host, backend or render-session APIs.

## Runtime invariants

- The frame owner captures before input draining and after it; a delivered
  input event has a fresh observation boundary, including delivery outside a
  frame. Nested direct queries share that event's observation; recursive event
  delivery, delivery during layout or paint, and a frame started from an input
  callback are rejected before routing. Layout and built-in components consume the selected observation rather than
  re-reading host metrics.
- Root dimensions, safe padding, layout-policy available root, portal fallback,
  and final framebuffer scale are derived together. A local scale or layout
  invalidation during a callback must settle (at most the existing 16 passes)
  before a placed observation is committed. A measurement cache key includes
  its root dimensions and selected text scale, and callback invalidations are
  not silently discarded. All text-shape requests for a layout pass share its
  selected text scale, even if a callback temporarily changes settings.
- Routed host coordinates are converted using actually placed geometry. Hover
  retains the raw last host pointer and reprojects on a scale-only change;
  a hover callback causing a new layout recomputes hover before routing. Wheel
  events retain their existing hover behavior. Direct hit-test positions
  remain UI coordinates. IME carets are sent only for coherent placed geometry.
- A final fresh observation and backend resource-generation check fence render
  submission. A mismatch skips submission rather than constructing a frame
  from different observed generations. The next frame independently settles
  its own selected observation; this does not add an event-specific geometry
  history or make cross-owner sampling atomic.

## Ownership

One viewport owner retains the observation, placed geometry and input/frame
scope while the UI performs actual layout. Ordered input tracks consumed key
identity; spatial hover, pointer captures and each actual event route have
separate focused owners. Mandatory cleanup preserves the first failure and
later distinct suppressed errors without skipping remaining cleanup.

## Verification

The source regression fixture uses the public host/input/layout/frame APIs and
the real recording backend for changing host observations, raw-pointer
reprojection, direct fresh hit tests, a scale change inside a layout callback,
fixed-child cache invalidation, host/renderer change while painting, and IME
caret reprojection. Direct host-delivery tests verify one observation through
nested queries and retargeted hover, and a transient text-scale mutation in a
layout callback that cannot leak into a child's text request. The input guard
refuses deliveries attempted from actual layout and paint callbacks. Source verification is distinct from execution of the
JVM/Arc test suite; dependency selection and publication are unchanged.
