# Milton

Android design research and identity assets. Open Milton.pdf or the editable Milton.html. The links in the study lead to the original sources. No app or APK is included.

## Identity

Use only the black Newsreader capital M on white as the launcher icon. The full wordmark in icons/wordmark.svg is reserved for branding. Both use weight 580 and optical size 32. The fonts in fonts/ are from Google Fonts with the included SIL licenses.

## Icon alignment

Use the middle Newsreader M in Milton-comparison.png. Its visible bounds are centered at (54, 54) on the 108 dp canvas. Apply no horizontal or vertical offset. The right-hand version is retained only as a comparison. The launcher preview matches comparison/geometric.svg byte for byte.

## Android assets

The icons/Newsreader folder contains an unmasked 512 px Google Play PNG, an outlined store SVG, a transparent foreground SVG, a mask preview and adaptive resources. Copy only the mipmap directories into a future Android resource tree and reference @mipmap/milton. The v26 XML provides the default layers, and v33 adds monochrome for themed icons. A launcher may change the mask or colors. A separate legacy icon would be needed for API levels below 26.

The M is 50 dp wide on the 108 dp layer. All nontransparent foreground pixels fall within the 33 dp safe radius at five densities. AAPT2 resource compilation and document layout were checked. Physical launcher testing remains open.

## Design skill

The Android skill is included in .agents/skills/mobile-android-design with its MIT license. Source is https://github.com/wshobson/agents/tree/6bd882757248cbe78282d8625b61fec169bf3045/plugins/ui-design/skills/mobile-android-design . Treat code samples as references and consult the linked Android documentation before choosing dependency versions.
