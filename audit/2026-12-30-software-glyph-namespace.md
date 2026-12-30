# Explicit software glyph provider namespace

The software reference renderer already selects a supported text layout provider and includes its providerId, face, glyph, size and raster scale in its cache key. The former provider-less raster method and default provider-aware forwarding overload lost that namespace at the provider boundary.

Remove the legacy overload outright. Every SoftwareGlyphProvider implements the single provider-aware rasterize method. The bitmap preview fixture explicitly accepts only its actual fixed test provider and rejects foreign namespaces before interpreting a glyph. It is still the same deterministic preview fixture; it is not a production font shaper or new renderer. The software renderer's existing support check, exact cache key, budget and submission behavior are unchanged. No published core/common/Arc API, layout semantics, semantic aliases or legitimate backend support changes. This test/support module is not a published runtime coordinate.

The real reference fixtures now forward the exact provider ID. Their cache-hit, byte-budget and cleanup assertions remain, with the related checks in a focused helper. Separate actual software tests exercise direct foreign-provider refusal, identical glyph/face in two supported namespaces with distinct pixels and raster cache entries, repeat submissions without another raster, unsupported layout refusal before a new image or raster, and final cache cleanup. One concrete namespace boundary, no deprecated forwarding path or retained compatibility method.

Source-only feature checkpoint: no local Gradle/native execution or publication. The ordinary repository no-publication workflow will qualify the independent stock modules; Arc/native remains a separate exact producer/consumer gate.
