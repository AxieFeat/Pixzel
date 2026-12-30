# Suspended positional input

Pixzel uses one host metrics observation for each ordered input delivery. A
positive logical window size does not mean that geometry can receive pointer
or wheel input: a minimized or zero-framebuffer host is not drawable.

Capture withdrawal on suspension is part of the existing input lifecycle.
Cancellation happens before the new raw pointer observation, even when the
host drains events directly outside a frame. While the exact newly observed
host is non-drawable, positional events cannot place geometry or recreate a
gesture. Raw pointer observation and existing non-geometric ordered input,
including focus-loss cleanup, retain their prior behavior. A later drawable
observation can place and route fresh input; it does not reactivate an old
gesture.

The regression uses the public TestHost, an ordinary button and real ordered
frame/direct host dispatch: positive logical size and zero framebuffer,
capture cancellation, queued down/up/wheel events, repeated suspended frames,
raw-pointer hover reprojection, key/focus cleanup and an actual fresh resume
click. These are source fixtures until the ordinary CI test tasks execute;
this is not a native backend claim.
