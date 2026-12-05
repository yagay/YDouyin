# YCommonUI

Common source library derived from the Xhongguo test presentation components.
The shared module contains generic UI only. Do not add app-specific Hook code,
settings keys, business rules or diagnostics. YDouyin compiles the sources
directly. Xhongguo can opt in via -PuseSharedUi=true and a pinned, verified
source overlay. The original Xhongguo implementation remains in place and
its default build remains unchanged. No shared build needs access to a
private repository or any secret.

Both apps can use the same theme, palette, metrics, icon, switch, dialog,
card, row, toolbar and Material navigation implementation. This is a
source library, not a published AAR. Business-specific screens and policies
remain in the apps. Build and visual compatibility are separate requirements.
