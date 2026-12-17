# Zimba — Green Game Space & Performance Optimizer

Zimba adalah aplikasi Game Space dan optimasi performa Android berbasis **Kotlin + Jetpack Compose** dengan tema hijau (`#00C853` / `#69F0AE`) dan integrasi **Shizuku API (`13.1.5`)** untuk eksekusi tuning sistem secara legal dan terdokumentasi.

## Fitur Utama

1. **Game Space (`com.zimba.gamespace`)**
   - Deteksi otomatis game yang terpasang (`CATEGORY_GAME` dan paket dikenal seperti `com.dts.freefiremax`) serta dukungan pin aplikasi kustom.
   - Pengaturan per-game tersimpan lokal:
     - **Refresh Rate**: `60Hz` / `90Hz` / `120Hz` (`settings put system peak_refresh_rate` & `min_refresh_rate`)
     - **FPS Limit**: `30` / `45` / `60` / `90` / `Unlimited` (`settings put global fps_limit`)
     - **Resolution Scale**: `0.5x` / `0.75x` / `1.0x` (`wm size` & `wm density`)
     - **Color Mode**: `Natural` / `Vivid` / `Game` (`settings put secure color_mode`)
   - **Auto-Restore**: Snapshot nilai display asli disimpan sebelum boost diterapkan dan dipulihkan otomatis saat game ditutup.

2. **Panel Mengambang Dalam Game (`com.zimba.service.FloatingService`)**
   - Tombol bulat hijau mengambang yang dapat digeser dan menempel otomatis ke tepi layar.
   - Panel HUD monospace real-time: **FPS**, **Suhu (°C)**, **Ping ke `8.8.8.8`**, **Heat Alert (> 42°C)**, **Kill Background (`am force-stop`)**, **DND (`zen_mode`)**, **Crosshair Hijau (`+`)**, **Game Timer**, dan **Screenshot (`/sdcard/Pictures/Zimba/`)**.

3. **Performance Monitor (`com.zimba.monitor.PerformanceMonitor`)**
   - Loop coroutine ber-overhead rendah (`delay(1000)`) membaca `SurfaceFlinger` / `dumpsys gfxinfo` (fallback `Choreographer`), `/sys/class/thermal/thermal_zone*/temp` / `dumpsys battery`, dan `ping -c 1 8.8.8.8`.

4. **Game Lab (`com.zimba.lab.TouchTestActivity`)**
   - Kanvas uji sentuh + koordinat, uji Dead Zone (grid 8×10), Detektor Ghost Touch, Multi-Touch counter, estimator Sampling Rate (Hz), dan penyimpanan profil sentuh per game.

5. **Fitur Beta & Keamanan**
   - **Light Texture (Beta)** menggunakan penulisan file `localConfig.json` berbasis Shizuku tanpa membaca memori (`/proc/<pid>/mem`) maupun injeksi native.
   - **5-Band Sound Equalizer (Beta)** via `AudioEffect.Equalizer`.

---

## Cara Aktivasi via Shizuku & Wireless Debugging (Tanpa Root)

1. Pasang aplikasi **Shizuku** di perangkat Android Anda (Android 11+ direkomendasikan untuk Wireless Debugging tanpa PC).
2. Buka **Pengaturan → Tentang Ponsel** lalu ketuk **Nomor Bentukan (Build Number)** sebanyak **7 kali** untuk mengaktifkan **Opsi Pengembang (Developer Options)**.
3. Masuk ke **Pengaturan → Sistem → Opsi Pengembang**, lalu aktifkan **Debugging Nirkabel (Wireless Debugging)**.
4. Buka aplikasi **Shizuku** → pilih **Mulai melalui Debugging Nirkabel** → ketuk **Penyandingan (Pairing)** → masukkan kode pairing 6 digit dari notifikasi sistem.
5. Setelah tersambung, ketuk **Mulai (Start)** di Shizuku hingga status Shizuku aktif.
6. Buka **Zimba**, ketuk **Grant Shizuku** pada layar Onboarding atau tab **Settings**, dan izinkan akses untuk Zimba (`Shizuku.requestPermission(0)`).
7. Pastikan indikator **Connection Status** di pojok atas Zimba berubah menjadi **titik hijau (Connected)**.
8. Untuk panel mengambang dan deteksi keluar game otomatis, aktifkan juga izin **Tampilkan di atas aplikasi lain** (`SYSTEM_ALERT_WINDOW`) dan **Akses Penggunaan** (`PACKAGE_USAGE_STATS`) di layar **Settings**.

> **Catatan:** Jika perangkat sudah di-root (Magisk / KernelSU), Anda juga dapat mengaktifkan opsi **Root Fallback (`su`)** di halaman Onboarding atau Settings.
