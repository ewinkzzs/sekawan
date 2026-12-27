<div align="center">
  <img src="docs/sekawan-logo.svg" width="140" alt="Logo Sekawan" />
  <h1>Sekawan</h1>
  <p><strong>Banyak akun muse.ai di satu HP Android, tiap akun dengan login terpisah.</strong></p>
</div>

## Unduh

APK terbaru ada di [halaman rilis](https://github.com/ewinkzzs/sekawan/releases/latest). Setelah terpasang, versi berikutnya bisa dipasang dari **Setelan**, **Periksa pembaruan**.

Pasang pembaruan di atas versi lama. Mencopot aplikasi menghapus semua login.

## Tampilan

| Akun | Mode gelap | Grup | Kantor virtual |
| :---: | :---: | :---: | :---: |
| ![Akun](docs/home_light.png) | ![Gelap](docs/home_dark.png) | ![Grup](docs/group.png) | ![Kantor virtual](docs/office.png) |

Gambar dirender oleh tes dengan data contoh.

## Cara pakai

| Aksi | Cara |
| :--- | :--- |
| Buka akun | Ketuk barisnya |
| Pakai akun dengan token terbanyak | Tombol **Buka** di kartu paling atas |
| Lihat token, ganti nama, foto, hapus | Ketuk **⋮** atau tekan lama barisnya |
| Pindah akun saat chat | Ketuk nama akun di bar atas |
| Hemat RAM tanpa logout | Tab **Sesi**, lalu **Tutup** |
| Tanya beberapa akun sekaligus | Tab **Grup**, ketik `@` |
| Buka Muse Network sebuah akun | Tab **Network**, ketuk akunnya |
| Terima undangan Muse Network | Salin tautannya, lalu tab **Network**, **Tempel undangan**. Bisa juga bagikan tautannya ke Sekawan |
| Jadikan satu akun SPV yang membagi tugas ke akun lain | Tab **Network**, **Jadikan satu akun SPV** |
| Beri tugas lewat SPV, atau tanya semua akun | Tab **Grup**, nyalakan atau matikan **Lewat SPV** |
| Lihat akun bekerja di mejanya | Tab **Sesi**, **Kantor**. Bisa dimatikan di **Setelan** |
| Balas, salin, atau hapus pesan grup | Ketuk pesannya |
| Belajar memakai Network, SPV, atau Grup | Tab **Setelan**, **Panduan** |
| Ganti bahasa, tema, atau notifikasi | Tab **Setelan** |
| Kunci dengan sidik jari atau PIN HP | Tab **Setelan**, **Kunci sidik jari** |

## Pemasangan

Perlu Android 8.0 atau lebih baru. ID aplikasinya `com.musemulti.next`, jadi versi baru menimpa versi 2.x sebelumnya tanpa menghapus login.

## Notifikasi

muse.ai hanya bisa mengirim push ke aplikasi resmi Meta, jadi aplikasi ini memantau sendiri:

- Akun yang terbuka di memori dipantau terus, juga saat aplikasi di latar.
- Akun lain yang sudah login dicek bergiliran tiap 15 menit.
- Selama memantau, Android menampilkan notifikasi tetap "Memantau balasan Muse".
- Percakapan yang baru pertama kali dilihat hanya dicatat, tidak diumumkan.

Akun yang token weekly-nya habis diberi satu alarm pada waktu reset yang dibaca dari muse.ai. Android boleh menundanya beberapa menit. Kalau muse.ai tidak menyebut waktunya, kabar muncul saat token terbaca lagi.

Kalau notifikasi telat, buka **Setelan**, **Izinkan jalan di latar**. Pembaca balasan bergantung pada struktur halaman muse.ai dan bisa perlu diperbarui kalau Meta mengubahnya.

## Muse Network

Koneksi, percakapan antar-Muse, dan izin berbagi tetap diatur di halaman Network muse.ai. Aplikasi ini membuka halaman itu per akun dan meneruskan undangan ke akun yang kamu pilih.

SPV adalah peran yang diatur aplikasi ini, bukan fitur Meta. Aplikasi meminta Muse akun SPV membuat undangan, mengetes koneksi, dan membagi tugas lewat chat. Persetujuan koneksi selalu kamu tekan sendiri di muse.ai. Status anggota tim berasal dari laporan SPV.

## Data

- Login tiap akun disimpan di profil WebView terpisah dan tidak ikut dicadangkan ke cloud.
- Obrolan grup disimpan di HP. Pesannya hanya dikirim ke muse.ai lewat akun yang dipilih. Server Cloudflare hanya dipakai kalau kamu mengisi konfigurasinya sendiri saat build.
- Skrip yang membaca kuota dan balasan hanya aktif di alamat muse.ai.

## Build

Butuh JDK 17 dan Android SDK 34.

```bash
./gradlew testDebugUnitTest   # tes dan screenshot, hasil di app/build/shots
./gradlew assembleRelease
```

Tanpa `keystore.properties`, APK ditandatangani dengan kunci debug milik komputer yang membangunnya. APK dari komputer lain tidak bisa menimpa rilis di sini, karena kuncinya berbeda.

Tombol pembaruan membaca rilis dari `updateRepo` di `gradle.properties`. Kalau kamu membuat turunan, ganti dengan repo sendiri.

## Lisensi

MIT, lihat [LICENSE](LICENSE). Font Plus Jakarta Sans memakai [SIL Open Font License 1.1](app/src/main/assets/licenses/PlusJakartaSans-OFL.txt).
