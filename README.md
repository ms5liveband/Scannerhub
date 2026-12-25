# F03 Flash Scanner
One-shot multi-barcode scan. Only barcode values beginning with `F03` are included. Press SCAN, point at a group of labels for 2.5 seconds, then the app shows each matching value and count. When the same value is detected more than once in a scan, the preview turns green and scanning stops immediately. A different value turns the preview red. The color stays until SCAN is pressed again. This build installs as a separate app.

Open in Android Studio, sync Gradle, then Build -> Build APK(s).
APK: app/build/outputs/apk/debug/app-debug.apk (installs as a separate app beside older builds)

Supports Code 128, Code 39, Code 93, Codabar, Data Matrix, EAN-13/8, ITF, QR, UPC-A/E, PDF417 and Aztec.
