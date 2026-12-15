# Jadwal Greenline (Offline-First Android App & Widget)

Aplikasi Android ringan (*offline-first*, tanpa backend server) untuk memantau jadwal keberangkatan KRL Commuter Line **Green Line** dari **Stasiun Serpong (`SRP`)** dan **Stasiun Jurangmangu (`JMG`)** ke arah **Tanah Abang** dan **Rangkasbitung / Parung Panjang / Tigaraksa**, dilengkapi **Home Screen Widget (Jetpack Glance)** dan mekanisme pembaruan otomatis via **GitHub Actions + Raw JSON**.

## Struktur Proyek

```text
.
├── .github/workflows/update_jadwal.yml   # GitHub Actions (manual) untuk membangun ulang JSON dari GTFS
├── data/jadwal_serpong.json              # Data jadwal KRL (format v2, dibangun dari GTFS Gapeka)
├── scripts/build_schedule.py             # Pembangun jadwal dari feed GTFS KRL Jabodetabek (tanpa dependensi)
└── android/                              # Proyek Android (Kotlin, Compose, Glance, WorkManager)
    └── app/src/main/assets/jadwal_serpong.json
```

## Cara Mengganti URL GitHub Raw

Ada dua cara untuk mengarahkan aplikasi ke repository GitHub Anda:

1. **Lewat `BuildConfig` (permanen di APK)**  
   Buka [android/app/build.gradle.kts](android/app/build.gradle.kts) dan ubah `SCHEDULE_REMOTE_URL` pada blok `defaultConfig`:
   ```kotlin
   buildConfigField(
       "String",
       "SCHEDULE_REMOTE_URL",
       "\"https://raw.githubusercontent.com/<username>/<repo>/main/data/jadwal_serpong.json\""
   )
   ```
2. **Lewat Pengaturan di Dalam Aplikasi (tanpa rebuild)**  
   Buka aplikasi → ketuk ikon **Pengaturan (⚙)** di pojok kanan atas → masukkan URL Raw GitHub `data/jadwal_serpong.json` → **Simpan** → ketuk **Update dari GitHub**.

## Cara Mengaktifkan GitHub Actions

1. Push seluruh repository ini ke GitHub.
2. Buka tab **Settings → Actions → General** di repository GitHub Anda, lalu pada bagian **Workflow permissions** pilih **Read and write permissions** (agar workflow bisa melakukan `git commit` dan `git push`).
3. Buka tab **Actions → Update Jadwal KRL Serpong**:
   - Workflow dijalankan **manual** lewat tombol **Run workflow** dan meminta URL zip GTFS (tidak ada jadwal otomatis karena sumber GTFS tidak punya URL tetap).

## Sumber Data Jadwal

`data/jadwal_serpong.json` (format v2) dibangun dari feed GTFS **KRL Jabodetabek – GAPEKA 2026** (KP DJKA 116/2026, berlaku 1 Desember 2026), dikumpulkan oleh proyek pihak ketiga [teman-kereta](https://github.com/azizuzezo/teman-kereta). Catatan penting:

- Sumber tidak menyatakan lisensi pemakaian ulang; pastikan Anda berhak memakainya sebelum mendistribusikan aplikasi.
- GAPEKA tidak membedakan hari kerja dan akhir pekan, sehingga semua kereta dianggap berjalan setiap hari. KA fakultatif dikecualikan.
- Jam di stasiun antara (mis. Jurangmangu) berupa interpolasi pada sumbernya; hanya titik waktu tertentu (mis. Tanah Abang, Serpong) yang resmi.
- Data ini adalah jadwal statis, **bukan** data keterlambatan/real-time.

Format v2: tiap kereta satu baris `["<no KA>", "<TA|RK>", "<stasiun asal>", "<stasiun terakhir>", "HH:MM"]` (TA = menuju Tanah Abang, RK = menuju Rangkasbitung).

## Membangun Ulang Jadwal Secara Lokal

```bash
python3 scripts/build_schedule.py --gtfs krl-jabodetabek.zip       # atau URL https://...
python3 scripts/build_schedule.py --validate-only
python3 scripts/build_schedule.py --gtfs krl-jabodetabek.zip --print-offsets
```

Skrip menulis `data/jadwal_serpong.json` sekaligus menyalinnya ke `android/app/src/main/assets/`. Opsi `--print-offsets` mencetak menit dari Tanah Abang per stasiun untuk tabel `GreenLineRoute` di aplikasi.

## Build Aplikasi Android

Buka folder `android/` di **Android Studio** atau jalankan lewat terminal:

```bash
cd android
./gradlew assembleDebug
```
