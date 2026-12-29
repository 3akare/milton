# Milton

Android design research and identity assets. Open Milton.pdf or the editable Milton.html. The links in the study lead to the original sources. No app or APK is included.

## Identity

Use only the black Newsreader capital M on white as the launcher icon. The full wordmark in icons/wordmark.svg is reserved for branding. Both use weight 580 and optical size 32. The fonts in fonts/ are from Google Fonts with the included SIL licenses.

## Optical alignment

Open Milton-comparison.png for the old Bodoni M, geometrically centered Newsreader M and recommended optical placement. The rounded masks are previews only. The exported files are unmasked.

Geometric centering places the midpoint of the visible glyph bounds at (54, 54) on the 108 dp adaptive canvas. At 50 dp wide, the Newsreader M’s ink centroid then falls near (55.10, 54.00). This is a measurement of the silhouette with antialiasing, not a measurement of human gaze. The right stem draws more attention. A full correction would give the thin side less whitespace than necessary.

The recommended outline center is (53.15, 53.65). The 0.85 dp shift left balances the thick stem and the 0.35 dp lift gives the feet a little breathing room. These decisions were reviewed visually at 48, 32 and 24 logical pixels. Apply the offset once in artwork, never again in layout. The Play image uses the same proportional correction at its own scale. The separate full wordmark has a small rightward and upward correction because more ink sits to the left and below its geometric center.

Reference [optical alignment for icons](https://developer.apple.com/design/human-interface-guidelines/icons) and [Android adaptive icon geometry](https://developer.android.com/develop/ui/views/launch/icon_design_adaptive).

## Android assets

The icons/Newsreader folder contains an unmasked 512 px Google Play PNG, an outlined store SVG, a transparent foreground SVG, a mask preview and adaptive resources. Copy only the mipmap directories into a future Android resource tree and reference @mipmap/milton. The v26 XML provides the default layers, and v33 adds monochrome for themed icons. A launcher may change the mask or colors. A separate legacy icon would be needed for API levels below 26.

The M is 50 dp wide on the 108 dp layer. All nontransparent foreground pixels fall within the 33 dp safe radius at five densities. AAPT2 resource compilation and document layout were checked. Physical launcher testing remains open.

## Design skill

The Android skill is included in .agents/skills/mobile-android-design with its MIT license. Source is https://github.com/wshobson/agents/tree/6bd882757248cbe78282d8625b61fec169bf3045/plugins/ui-design/skills/mobile-android-design . Treat code samples as references and consult the linked Android documentation before choosing dependency versions.
