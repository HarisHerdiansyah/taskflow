# Taskflow — Spesifikasi Kebutuhan & Desain Sistem

---

## 1. Ringkasan & Filosofi Proyek

**Taskflow** adalah aplikasi manajemen proyek dan *ticketing* (klon Jira) yang **minimalis, elegan, dan fungsional**. Fokus utama Taskflow terletak pada integritas relasi basis data yang kokoh dan pengalaman pengguna (*User Experience* / UX) yang intuitif, tanpa membebani pengguna dengan kompleksitas *enterprise bloat* (seperti query JQL yang rumit, pelacakan jam kerja berlebih, atau hirarki *epic* bertingkat).

### Filosofi Utama: Kolaborasi Tim yang Setara (*Peer Collaboration*)
- **`MAINTAINER` bukan atasan hierarki di tempat kerja:** Peran `MAINTAINER` dalam Taskflow murni bersifat **administratif proyek** (pembuat/pengelola proyek, pengatur anggota, dan penjaga konfigurasi ruang kerja).
- **Kebebasan & Tanggung Jawab Anggota:** Semua anggota tim (`MAINTAINER` maupun `MEMBER`) bekerja secara setara dalam aktivitas harian. Siapa pun dapat membuat tiket, memperbarui isi tiket, dan menggeser status tiket di papan kanban sesuai alur kerja.
- **Integritas Alur Kerja (*State Machine* Terjaga):** Fleksibilitas tetap diimbangi dengan disiplin alur tiket yang konsisten dan terarah untuk mencegah kekacauan data.

### Keputusan Kunci Arsitektur & Lingkup:
1. **Status Tiket Statis (6 Tahap):** `TODO` → `IN PROGRESS` → `DONE` → `IN REVIEW` → `REVIEWED` → `CLOSED`. Kolom kanban mencerminkan alur kerja pengembangan modern yang rapi.
2. **Model Hak Akses Ringkas (2 Role):**
   - **`MAINTAINER`:** Penanggung jawab administratif proyek. Proyek selalu memiliki tepat **satu** `MAINTAINER`. Memiliki hak mengelola proyek, mengundang/mengeluarkan anggota, transfer peran, dan membuka kembali (*reopen*) tiket yang telah ditutup.
   - **`MEMBER`:** Anggota proyek dengan akses operasional penuh: membuat tiket, mengubah status tiket, mengisi *deliverable data*, memberi komentar, dan dapat keluar secara mandiri (*Leave Project*).
3. **Arsitektur Monorepo TypeScript (3 Folder: `web`, `api`, `shared`):**
   - `web`: Next.js (App Router) + Shadcn UI + Tailwind CSS (theming terintegrasi via `tweakcn`).
   - `api`: Backend TypeScript (Express / Hono / NestJS) dengan relasi basis data relasional.
   - `shared`: Validasi skema Zod, definisi tipe TypeScript, dan enum bersama.
4. **Alur Undangan Lintas Pengguna:**
   - Mendukung pengiriman tautan undangan via email baik kepada pengguna yang sudah terdaftar maupun yang belum memiliki akun.

---

## 2. Kebutuhan Fungsional (Functional Requirements)

### Modul 1: Autentikasi & Akun Pengguna (*User Management*)

- **FR-01 (Registrasi Akun):** Pengguna dapat mendaftar dengan data: `First Name`, `Last Name`, `Nickname`, `Email`, dan `Password`.
- **FR-02 (Autentikasi Login):** Pengguna dapat masuk ke sistem menggunakan pasangan `Email` dan `Password`.
- **FR-03 (Lupa & Reset Kata Sandi):** Pengguna dapat meminta tautan reset kata sandi melalui email saat lupa kata sandi.
- **FR-04 (Profil & Pengaturan Akun):** Pengguna dapat memperbarui nama, nickname, avatar, serta mengganti kata sandi lama dengan kata sandi baru.
- **FR-05 (Manajemen Sesi / Multi-Perangkat):** Pengguna dapat memantau daftar perangkat/sesi yang sedang aktif login dan melakukan *revoke/logout* pada sesi lain.

### Modul 2: Manajemen Proyek (*Project Management*)

- **FR-06 (Pembuatan Proyek Baru):** Pengguna dapat membuat proyek baru dengan memasukkan `Project Name`, `Project Key` (kode prefix tiket, misal: `MEP`), dan `Description`.
- **FR-07 (Kepemilikan Otomatis):** Pengguna yang membuat proyek otomatis mendapatkan peran `MAINTAINER` pada proyek tersebut, dan tercatat permanen pada `creator_id`.
- **FR-08 (Metadata & Pengaturan Proyek):** Pengguna dengan peran `MAINTAINER` dapat memperbarui nama, deskripsi, status proyek (`ACTIVE`, `ON_HOLD`, `COMPLETED`), atau menghapus proyek.
- **FR-09 (Daftar Proyek di Dashboard):** Menampilkan seluruh proyek di mana pengguna tercatat sebagai anggota (baik sebagai `MAINTAINER` maupun `MEMBER`), lengkap dengan ringkasan jumlah tiket dan total anggota.

### Modul 3: Manajemen Anggota & Undangan (*Member & Invitation Management*)

- **FR-10 (Undang Anggota via Email):** `MAINTAINER` dapat mengirimkan undangan ke email calon anggota. Undangan dapat ditujukan ke email yang sudah terdaftar maupun yang belum memiliki akun.
- **FR-11 (Konfirmasi Undangan):** Penerima undangan dapat membuka tautan undangan, diarahkan untuk login/register terlebih dahulu bila belum login, lalu memilih untuk **Menerima (*Accept*)** atau **Menolak (*Decline*)** undangan.
- **FR-12 (Keluarkan Anggota - *Kick*):** `MAINTAINER` dapat mengeluarkan pengguna ber-role `MEMBER` dari proyek.
- **FR-13 (Keluar Mandiri - *Leave Project*):**
  - Pengguna dengan peran `MEMBER` dapat keluar dari proyek secara sukarela dan mandiri kapan saja.
  - Pengguna dengan peran `MAINTAINER` **tidak dapat keluar langsung** (*Leave*) dari proyek. Untuk keluar, `MAINTAINER` wajib mentransfer peran `MAINTAINER` ke anggota lain terlebih dahulu (FR-14), atau menghapus proyek apabila merupakan satu-satunya anggota.
- **FR-14 (Transfer Peran Maintainer):** `MAINTAINER` dapat menyerahkan peran kepemilikan administratif kepada salah satu `MEMBER`. Setelah transfer selesai, mantan maintainer otomatis berubah status menjadi `MEMBER`. Proyek selalu memiliki tepat satu `MAINTAINER`.
- **FR-15 (Daftar Anggota Proyek):** Halaman detail proyek menampilkan tabel anggota lengkap dengan avatar, nama lengkap, nickname, email, role, dan tanggal bergabung.

### Modul 4: Manajemen Tiket & Papan Kanban (*Ticket & Board*)

- **FR-16 (Papan Kanban 6 Kolom Status):** Setiap proyek memiliki papan Kanban visual dengan 6 status berurutan:
  1. `TODO`: Belum dikerjakan / tugas siap diambil.
  2. `IN PROGRESS`: Sedang dikerjakan secara aktif oleh *assignee*.
  3. `DONE`: Pengerjaan teknis telah selesai dilakukan.
  4. `IN REVIEW`: Sedang dalam tahap peninjauan hasil kerja.
  5. `REVIEWED`: Hasil kerja telah diperiksa dan disetujui oleh anggota tim / peninjau.
  6. `CLOSED`: Tiket selesai tuntas dan ditutup secara resmi.
- **FR-17 (Pembuatan Tiket Baru):** Semua anggota proyek (`MAINTAINER` maupun `MEMBER`) dapat membuat tiket baru dengan atribut:
  - Kode Tiket (Otomatis: misal `[MEP-101]`)
  - Title (Judul tiket)
  - Description (Mendukung format Markdown)
  - Assignee (Penerima tugas, dipilih dari anggota proyek)
  - Reporter (Pembuat tiket, otomatis terisi akun pengguna yang membuat)
  - Priority (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`)
  - Deadline / Due Date
  - Status Awal: Default `TODO`
- **FR-18 (Perpindahan Status Tiket & Aturan Transisi):**
  - Semua anggota proyek (`MAINTAINER` dan `MEMBER`) dapat memindahkan tiket antar-kolom di papan kanban (menggunakan *drag-and-drop* atau menu status).
  - Perpindahan tunduk pada aturan transisi *finite state machine* (divalidasi di sisi klien dan sisi backend):
    - **Maju (Progres Normal):** Wajib melangkah 1 tahap berurutan:  
      `TODO` → `IN PROGRESS` → `DONE` → `IN REVIEW` → `REVIEWED` → `CLOSED`.
    - **Mundur (Revisi / Perbaikan):** Diizinkan kembali hanya ke status `IN PROGRESS` (dapat dilakukan dari `DONE`, `IN REVIEW`, atau `REVIEWED`).
    - **Tiket `CLOSED`:** Terkunci permanen dan tidak dapat digeser lagi oleh anggota biasa. Hanya pengguna dengan peran `MAINTAINER` yang dapat membuka kembali (*reopen*) tiket `CLOSED`, dengan tujuan status kembali ke `IN PROGRESS`.
- **FR-19 (Deliverable Data Tiket - Opsional):**
  - Tiket menyediakan *field* `Deliverable Data` untuk menaruh tautan atau ringkasan hasil kerja (misal: Pull Request GitHub/GitLab, link Figma, Google Drive, atau catatan rilis).
  - Pengisian data ini bersifat **opsional**; anggota sangat dianjurkan melampirkannya saat mengajukan peninjauan (`IN REVIEW`), namun tidak memblokir pergeseran status tiket jika dibiarkan kosong.
- **FR-20 (Komentar & Diskusi Tiket):** Semua anggota proyek dapat saling bertukar komentar dan diskusi pada modal/halaman detail tiket.
- **FR-21 (Riwayat Perubahan Tiket / *Audit Trail*):** Sistem secara otomatis mencatat setiap perubahan penting pada tiket (perubahan status, pergantian *assignee*, perubahan prioritas, dsb.) ke dalam tabel riwayat yang dapat dilihat pada tab *History*.

---

## 3. Matriks Hak Akses (Role-Based Access Control / RBAC)

Sistem menggunakan model RBAC yang sederhana dan kolaboratif:

| Aksi / Kemampuan Fitur                                           |                    `MAINTAINER`                     |     `MEMBER`      | Non-Member / Tamu |
| ---------------------------------------------------------------- | :-------------------------------------------------: | :---------------: | :---------------: |
| **Melihat Papan Kanban & Detail Tiket**                          |                         Ya                          |        Ya         |       Tidak       |
| **Membuat Tiket Baru**                                           |                         Ya                          |        Ya         |       Tidak       |
| **Mengubah Status Tiket (Sesuai Aturan Transisi FR-18)**         |                         Ya                          |        Ya         |       Tidak       |
| **Memindahkan Tiket ke `REVIEWED` dan `CLOSED`**                 |                         Ya                          |        Ya         |       Tidak       |
| **Membuka Kembali Tiket `CLOSED` (*Reopen* ke `IN PROGRESS`)**   |                         Ya                          |       Tidak       |       Tidak       |
| **Mengisi & Mengedit Deliverable Data (Opsional)**               |                         Ya                          |        Ya         |       Tidak       |
| **Menulis Komentar & Diskusi pada Tiket**                        |                         Ya                          |        Ya         |       Tidak       |
| **Mengedit Metadata Proyek (Nama, Deskripsi, Status)**           |                         Ya                          | Tidak (Read-Only) |       Tidak       |
| **Mengirim Undangan Email ke Calon Anggota**                     |                         Ya                          |       Tidak       |       Tidak       |
| **Mengeluarkan Anggota (*Kick Member*)**                         |                         Ya                          |       Tidak       |       Tidak       |
| **Transfer Peran `MAINTAINER` ke Member Lain**                   |                         Ya                          |       Tidak       |       Tidak       |
| **Keluar Mandiri dari Proyek (*Leave Project*)**                 | Tidak (Wajib transfer peran dulu atau hapus proyek) |        Ya         |         -         |
| **Menghapus Proyek Secara Permanen**                             |                         Ya                          |       Tidak       |       Tidak       |

---

## 4. Perancangan Skema Basis Data Relasional

Skema basis data dirancang bersih dan sepenuhnya ternormalisasi tanpa tabel relasi status dinamis yang berlebihan, memastikan integritas relasional tinggi untuk implementasi PostgreSQL / MySQL:

```
+------------------+         +-------------------+
|      users       | <----+  |     projects      |
+------------------+      |  +-------------------+
| id (PK)          |      |  | id (PK)           |
| email (UQ)       |      |  | key (prefix, UQ)  |
| password_hash    |      |  | name              |
| first_name       |      |  | description       |
| last_name        |      |  | status            |
| nickname         |      |  | creator_id (FK) --+  (audit pembuat awal)
| avatar_url       |      |  | created_at        |
| created_at       |      |  +-------------------+
+------------------+      |           |
     |         |          |           |
     |         v          |           v
     |   +-------------------+  +-----------------------+
     |   |  project_members  |  |  project_invitations  |
     |   +-------------------+  +-----------------------+
     |   | id (PK)           |  | id (PK)               |
     |   | project_id (FK)   |  | project_id (FK)       |
     |   | user_id (FK)      |  | email                 |
     |   | role (ENUM)       |  | token (UQ)            |
     |   | joined_at         |  | status (ENUM)         |
     |   +-------------------+  | inviter_id (FK)       |
     |   [UQ: project, user]    | expires_at            |
     v                          +-----------------------+
+------------------+
|     tickets      | <---------------+
+------------------+                 |
| id (PK)          |                 |
| code (UQ)        |                 |
| project_id (FK)  |                 |
| title            |                 |
| description      |                 |
| status (ENUM)    |                 |
| priority (ENUM)  |                 |
| deliverable_data | (nullable)      |
| assignee_id (FK) |                 |
| reporter_id (FK) |                 |
| deadline         |                 |
| created_at       |                 |
+------------------+                 |
     |         |                     |
     v         v                     |
+-------------------+   +--------------------+
|  ticket_comments  |   |  ticket_histories  |
+-------------------+   +--------------------+
| id (PK)           |   | id (PK)            |
| ticket_id (FK)    |   | ticket_id (FK)     |
| user_id (FK)      |   | user_id (FK)       |
| content           |   | action             |
| created_at        |   | old_value          |
+-------------------+   | new_value          |
                        | created_at         |
                        +--------------------+
```

### Rincian Tipe ENUM & Catatan Relasi:

- **`project_members.role`:** `'MAINTAINER'`, `'MEMBER'`  
  *Catatan:* Penentu hak akses aktif saat ini didasarkan pada record `project_members` (tepat 1 record dengan role `'MAINTAINER'` per proyek).
- **`projects.creator_id`:** Menyimpan referensi user pembuat pertama proyek sebagai arsip audit historis yang tidak berubah meski peran maintainer berpindah tangan.
- **`project_invitations.status`:** `'PENDING'`, `'ACCEPTED'`, `'DECLINED'`, `'EXPIRED'`
- **`projects.status`:** `'ACTIVE'`, `'ON_HOLD'`, `'COMPLETED'`
- **`tickets.status`:** `'TODO'`, `'IN_PROGRESS'`, `'DONE'`, `'IN_REVIEW'`, `'REVIEWED'`, `'CLOSED'`
- **`tickets.priority`:** `'LOW'`, `'MEDIUM'`, `'HIGH'`, `'CRITICAL'`
- **`tickets.deliverable_data`:** Tipe teks nullable (opsional diisi tautan PR / deliverable hasil kerja).

---

## 5. Alur Kerja Sistem (*User Flows*)

### Flow 1: Alur Undangan Anggota (Termasuk Pengguna Baru / Belum Login)

```mermaid
sequenceDiagram
    autonumber
    actor Maintainer as MAINTAINER
    participant System as Sistem / Email Service
    actor Invitee as Calon Anggota (Email)
    participant UI as Halaman Web (/invitations/[token])
    participant DB as Basis Data

    Maintainer->>System: Input email calon anggota & klik 'Invite'
    System->>DB: Buat data project_invitations (token unik, status PENDING, exp: 7 hari)
    System-->>Invitee: Kirim email undangan berisi tautan /invitations/:token

    Invitee->>UI: Klik tautan undangan dari email

    alt Invitee Belum Memiliki Akun
        UI->>UI: Arahkan ke /auth?tab=register&token=:token&email=:email
        Invitee->>UI: Mengisi form registrasi (nama, nickname, password)
        UI->>DB: Buat user baru & buat sesi login otomatis
        UI->>UI: Redirect kembali ke /invitations/:token
    else Invitee Sudah Punya Akun, Belum Login
        UI->>UI: Arahkan ke /auth?tab=login&token=:token&email=:email
        Invitee->>UI: Masukkan password untuk masuk
        UI->>DB: Validasi kredensial login & aktifkan sesi
        UI->>UI: Redirect kembali ke /invitations/:token
    else Invitee Sudah Login
        UI->>UI: Tampilkan langsung halaman konfirmasi /invitations/:token
    end

    UI->>Invitee: Tampilkan Detail Undangan (Nama Proyek, Pengundang, Role: MEMBER)

    alt Invitee Memilih 'Accept Invitation'
        UI->>DB: Insert ke project_members (project_id, user_id, role='MEMBER')
        UI->>DB: Update project_invitations (status='ACCEPTED')
        UI->>Invitee: Redirect ke /projects/:projectId (Berhasil bergabung)
    else Invitee Memilih 'Decline Invitation'
        UI->>DB: Update project_invitations (status='DECLINED')
        UI->>Invitee: Redirect ke /dashboard (Undangan ditolak)
    end
```

---

### Flow 2: Siklus Hidup Tiket & Aturan Transisi Status

```mermaid
flowchart TD
    A["Anggota Tim Klik '+ Create Ticket'"] --> B["Input: Title, Description, Priority, Assignee, Deadline"]
    B --> C["Sistem Generate Kode Otomatis (misal: MEP-101)"]
    C --> D["Tiket Dibuat pada Kolom TODO"]

    D -->|"Maju (1 Langkah)"| E["Status: IN PROGRESS"]
    E -->|"Maju (Pengerjaan Tugas Selesai)"| F["Status: DONE"]

    F -->|"Maju (Deliverable Data Opsional)"| G["Status: IN REVIEW"]

    G -->|"Evaluasi Rekan / Peninjau"| H{"Keputusan Review"}
    H -->|"Perlu Perbaikan (Revisi)"| E
    H -->|"Disetujui"| I["Status: REVIEWED"]

    F -.->|"Dapat direvisi langsung"| E

    I -->|"Maju (Penyelesaian Akhir)"| J["Status: CLOSED"]
    I -.->|"Revisi sebelum ditutup"| E

    J -.->|"Hanya MAINTAINER: Reopen Tiket"| E

    subgraph AuditTrail ["Pencatatan Otomatis (Audit Trail)"]
        D -.-> K[("ticket_histories")]
        E -.-> K
        F -.-> K
        G -.-> K
        I -.-> K
        J -.-> K
    end
```

---

### Flow 3: Pembuatan Proyek & Hak Administratif

```mermaid
flowchart LR
    A["Dashboard: Klik 'Create Project'"] --> B["Isi: Nama Proyek, Key Prefix (misal 'MEP'), Deskripsi"]
    B --> C["Kirim Permintaan (Submit)"]
    C --> D["DB: Simpan record projects (creator_id = user saat ini)"]
    D --> E["DB: Simpan ke project_members dengan role 'MAINTAINER'"]
    E --> F["Navigasi langsung ke Papan Kanban Proyek"]
```

---

### Flow 4: Mekanisme Transfer Role & Keluar dari Proyek (*Leave Project*)

```mermaid
flowchart TD
    Start["User Memilih Menu Anggota Proyek"] --> CheckRole{"Apa Role Pengguna?"}

    CheckRole -->|"MEMBER"| MemberLeave["Klik 'Leave Project'"]
    MemberLeave --> ConfirmLeave{"Konfirmasi Keluar?"}
    ConfirmLeave -->|"Ya"| ExecMemberLeave["Hapus record user dari project_members"]
    ExecMemberLeave --> DashboardRedirect["Navigasi kembali ke Dashboard"]

    CheckRole -->|"MAINTAINER"| MaintainerExit{"Berapa Jumlah Anggota Proyek?"}
    
    MaintainerExit -->|"Hanya Sendirian (1 Orang)"| SoloMaintainer["Tombol 'Leave' Nonaktif"]
    SoloMaintainer --> DeleteOption["Opsi: 'Delete Project' bila ingin membubarkan proyek"]

    MaintainerExit -->|"Terdapat Anggota Lain"| HasOtherMembers["Tombol 'Leave' Nonaktif"]
    HasOtherMembers --> MustTransfer["Wajib pilih 'Transfer Maintainer' ke salah satu MEMBER"]
    MustTransfer --> TransferSuccess["DB: Update role penerima menjadi 'MAINTAINER' & role pemindah menjadi 'MEMBER'"]
    TransferSuccess --> NowMember["Pengguna kini berstatus MEMBER"]
    NowMember --> CanLeave["Sekarang pengguna dapat memilih 'Leave Project'"]
```

---

## 6. Rencana Arsitektur Monorepo & Theming

### Struktur Repositori (3 Folder):

```
taskflow/
├── web/                         # Next.js 15 (App Router) + Shadcn UI + Tailwind CSS
│   ├── app/                     # Halaman & rute antarmuka pengguna
│   ├── components/              # Komponen UI (Button, Modal, KanbanBoard, TicketCard, dsb.)
│   └── lib/                     # Utilitas klien & konfigurasi API fetcher
├── api/                         # Backend TypeScript (Express / Hono / NestJS)
│   └── src/
│       ├── modules/             # Modul: auth, projects, tickets, invitations
│       └── db/                  # Skema ORM/Query builder & migrasi
├── shared/                      # Kode & definisi yang dipakai bersama oleh web dan api
│   └── src/
│       ├── auth.ts              # DTO, skema Zod registrasi & login
│       ├── project.ts           # Tipe data proyek & hak akses
│       ├── ticket.ts            # Tipe status tiket, prioritas, & skema validasi
│       └── index.ts             # Entry point ekspor shared library
├── PROJECT_SPECIFICATION.md     # Dokumen spesifikasi teknis (sumber kebenaran proyek)
└── README.md                    # Dokumentasi umum repositori
```

### Panduan Theming & Tampilan (*Design System*):

- **Theming via `tweakcn`:** Variabel warna dan tokens desain pada `@theme` (`app/globals.css`) dapat disesuaikan langsung dengan skema palet dari `tweakcn`.
- **Indikator Warna 6 Status Kanban:**
  - `TODO`: **Slate / Zinc** (Netral, siap dikerjakan)
  - `IN PROGRESS`: **Blue** (Sedang aktif dikerjakan)
  - `DONE`: **Teal / Cyan** (Penyelesaian teknis selesai)
  - `IN REVIEW`: **Amber / Orange** (Menunggu peninjauan & evaluasi rekan)
  - `REVIEWED`: **Purple / Indigo** (Telah ditinjau dan disetujui)
  - `CLOSED`: **Emerald / Green** (Tuntas, terverifikasi, dan ditutup)

---

## 7. Catatan Keputusan Teknis & Desain (Architectural Decisions)

Bagian ini merangkum ketetapan teknis utama yang telah disepakati untuk menjadi pedoman mutlak dalam implementasi:

| ID | Topik & Pertanyaan | Ketetapan Desain (*Final Decision*) | Alasan & Landasan Pemikiran (*Rationale*) |
| :--- | :--- | :--- | :--- |
| **D-01** | **Hak Perubahan Status Tiket & Kesetaraan Tim**<br>*Siapa yang berhak memindahkan tiket hingga ke tahap REVIEWED dan CLOSED?* | **Semua anggota proyek (`MAINTAINER` dan `MEMBER`) dapat memindahkan tiket ke tahap mana pun** sesuai aturan transisi kanban. | `MAINTAINER` berfungsi sebagai pengelola administratif, bukan atasan hierarki di tempat kerja. Taskflow menganut model kolaborasi setara (*peer collaboration*) di mana sesama anggota tim memiliki otonomi untuk meninjau, menyetujui, dan menyelesaikan tiket tanpa perlu birokrasi otorisasi. |
| **D-02** | **Aturan Transisi Status Tiket (*State Machine*)**<br>*Apakah perpindahan kartu tiket bersifat bebas atau dibatasi?* | **Dibatasi secara struktural (*Finite State Machine*):**<br>1. **Maju:** Harus sekuensial satu langkah (`TODO` → `IN PROGRESS` → `DONE` → `IN REVIEW` → `REVIEWED` → `CLOSED`).<br>2. **Mundur (Revisi):** Hanya boleh kembali ke `IN PROGRESS` (dari `DONE`, `IN REVIEW`, atau `REVIEWED`).<br>3. **Tiket `CLOSED`:** Terkunci permanen; hanya `MAINTAINER` yang boleh membuka kembali (*reopen*) ke `IN PROGRESS`. | Menjaga disiplin siklus pengerjaan tugas agar riwayat tiket tetap teratur dan mencegah tiket melompat secara tidak wajar, sembari memberikan mekanisme revisi yang jelas saat peninjauan menemukan kendala. |
| **D-03** | **Kelengkapan Deliverable Data saat `IN REVIEW`**<br>*Apakah field Deliverable Data wajib diisi sebelum masuk kolom IN REVIEW?* | **Bersifat Opsional (*Optional*).** | Pengisian tautan hasil tugas (seperti tautan PR, desain, atau catatan rilis) sangat dianjurkan agar peninjau mudah mengevaluasi, namun sistem tidak memblokir pergeseran status jika field ini dikosongkan agar alur kerja tetap ringan dan tidak kaku. |
| **D-04** | **Ketentuan `MAINTAINER` Tunggal Keluar dari Proyek**<br>*Apa prosedur jika seorang MAINTAINER ingin keluar dari proyek?* | **Wajib mentransfer peran terlebih dahulu.**<br>`MAINTAINER` tidak memiliki tombol *Leave*. Bila ada anggota lain, ia harus menyerahkan peran `MAINTAINER` ke salah satu `MEMBER` terlebih dahulu; setelah menjadi `MEMBER`, ia baru dapat keluar. Bila ia adalah anggota satu-satunya, proyek harus dihapus (*Delete Project*). | Menjamin bahwa proyek tidak pernah mengalami kekosongan penanggung jawab administratif (*orphaned project*). Proyek selalu dijamin memiliki tepat satu `MAINTAINER` aktif. Data pembuat awal tetap tersimpan di `creator_id` untuk arsip audit. |
