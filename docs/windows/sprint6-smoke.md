# S6: experimental export and portable image

Status: initial implementation, CI and manual checks pending. Not a release or installer.

The headless experimental CLI decodes one **original, isolated PSD pixel layer** via the existing native PSD reader. It is not the displayed fitted canvas, full document composition, animation timeline, or a capture of GPU-only preview edits. It ignores layer position, groups, masks, blend mode and layer opacity; edits have no disk persistence. No UI integration or actual timeline extraction is claimed. Supported layer size is at most 4096 x 4096 and 16 million pixels. The general frame encoder accepts explicit equally sized images, at most 300 frames and 32 million total pixels; PNG takes one frame. Output must not already exist. Encoding writes a temporary file in the destination directory and then moves it; failures return an error, with best-effort temporary cleanup. This is not a crash-proof durability guarantee or a hardened defense against malicious filesystem races.

* PNG: single RGBA image, preserves transparency.
* ZIP: numbered PNG frames, no timeline manifest.
* GIF: ImageIO animation, quantized palette and binary transparency; supported FPS must divide 100 (centisecond delays), no looping extension is added.
* MOV: JCodec 0.2.3 BSD-2 QuickTime container with PNG video samples, fixed FPS, no audio. Alpha is composited against black. No H.264, MP4, audio or full video pipeline. Independently test player compatibility; a JCodec round trip alone is not proof of interoperability.

CLI examples (from PowerShell; physical record indices are zero-based, `first` selects the first nonempty pixel record):

```
.\VibeToonPreview.exe --export-isolated=png --psd=C:\path\image.psd --layer=first --out=C:\path\layer.png
```

Substitute `zip`, `gif` or `mov` and the matching extension. The current CLI always exports **one frame** at 10 FPS. Success is exit code 0; failure 2. Use paths without spaces for the initial smoke; verify quoting on clean Windows manually.

`tools/windows/package-portable.ps1` expects a Release native build and pinned vcpkg ANGLE install as in the existing workflow. It runs `:desktop:createDistributable`, adds the native DLL and ANGLE DLLs, application license, draft third-party notices and selected license texts. The app image contains a JVM and Compose runtime; it is an experimental portable directory, not a signed installer, not a release-ready distribution and not a completed dependency/license inventory. Microsoft runtime prerequisites, transitive ANGLE and JVM/Compose/Commons Compress licenses and notices need independent review. No artifact is advertised for redistribution before that review.

Windows CI adds JVM encoder round trips, PSD source test and packaged PNG process smoke, alongside existing rendering and pointer smokes. A CI pass does not establish clean-machine installation, external MOV compatibility, a physical GPU or pen. Manually verify PNG/ZIP/GIF/MOV and installation on clean Windows; physical NVIDIA/AMD/Intel, DPI 100/150/200%, window closure and 30-minute RAM/VRAM, Windows Ink pressure/tilt/eraser, real device loss remain open. Also open: pointer removal PostMessage failure, asset visual/contrast/click checks, ZIP junction/reparse/race/ACL/zip bomb hardening, PSD has_alpha and leak checks, Android API/R8/57 methods and runtime desktop i18n parity.
