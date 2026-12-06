# KontenKu

KontenKu adalah aplikasi Android untuk mencatat ide konten, mengatur jadwal unggah,
dan memantau proses produksi. Pengguna dapat melihat konten yang masih berupa ide,
sedang diproses, siap diunggah, atau sudah terbit.

## Fitur

- **Akun pengguna** — Daftar dan masuk dengan email dan password. Sesi pengguna tersimpan sampai pengguna keluar dari akun.
- **Beranda** — Lihat jumlah seluruh konten dan ringkasan berdasarkan status produksi.
- **Pengelolaan konten** — Tambah rencana konten, buka detailnya, edit informasi, dan hapus konten melalui dialog konfirmasi.
- **Pencarian dan filter** — Cari konten dengan kata kunci atau tampilkan konten berdasarkan status produksi.
- **Pengingat jadwal unggah** — Aktifkan “Ingatkan saya” dan pilih jam pengingat pada tanggal unggah. Ketuk notifikasi untuk membuka detail konten terkait. Pengingat mengikuti perubahan jadwal dan dibatalkan saat konten dihapus atau ditandai Terbit.
- **Gambar referensi** — Pilih gambar dari perangkat sebagai acuan saat membuat konten. Referensi dapat dilepas tanpa menghapus gambar asli.
- **Profil** — Lihat informasi akun, alamat email, dan tanggal bergabung.

## Teknologi

- Java dan Android Studio
- Layout XML dan komponen Material Design
- Firebase Authentication untuk registrasi dan login
- Cloud Firestore untuk penyimpanan data konten

## Struktur data

Setiap pengguna memiliki koleksi konten sendiri di Cloud Firestore:

`users/{uid}/contents/{contentId}`

Setiap konten menyimpan judul, platform, kategori, status produksi,
tanggal unggah, dan catatan. Gambar referensi diakses dari perangkat
tempat pengguna memilih gambar tersebut.

## Cara menjalankan proyek

1. Unduh atau clone repository KontenKu.
2. Buka folder proyek di Android Studio.
3. Tunggu proses Gradle Sync selesai.
4. Pilih emulator atau perangkat Android, lalu klik Run.
5. Daftar atau masuk, kemudian pilih Tambah konten untuk membuat rencana pertama.

## Identitas mahasiswa

- Nama: Fiqri Alwan
- NIM: 240170153
- Mata kuliah: Pemrograman Mobile A5
- Jenis tugas: Proyek Ujian Akhir Semester
