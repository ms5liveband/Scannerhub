# F03 Duplicate Barcode Scanner
One-shot multi-barcode scan. Only barcode values beginning with `F03` are included. Press SCAN, point at a group of labels for 2.5 seconds, then the app shows each matching value and count. Identical barcode values detected together are counted as separate labels; repeated camera frames do not inflate the count. The camera preview flashes green for a repeated value and red when a different value is detected. When a duplicate is detected, an alert offers “Alert Pass” to stop scanning and keep the results visible.

Open in Android Studio, sync Gradle, then Build -> Build APK(s).
APK: app/build/outputs/apk/debug/app-debug.apk (installs as a separate app beside older builds)

Supports Code 128, Code 39, Code 93, Codabar, Data Matrix, EAN-13/8, ITF, QR, UPC-A/E, PDF417 and Aztec.
