# Taskflow

> **Status Proyek: On Going (Active Development)**  
> Taskflow masih aktif dikembangkan secara bertahap. Fitur inti (Auth, Manajemen Proyek, Anggota & Undangan, Workflow, Sprint, Tiket, Kanban Board, All Tickets Table + Advance Filter, Dashboard, dan notifikasi email asinkron) sudah berjalan, sementara beberapa peningkatan lanjutan masih dalam proses perancangan/pengembangan.

**Taskflow** adalah aplikasi manajemen proyek dan pelacakan tiket (_minimal Jira-like issue tracker_) dalam bentuk monorepo full-stack yang menggabungkan backend **Spring Boot** dan frontend **Next.js**.

---

## Tech Stack

### Backend (`taskflowapi/`)

- **Java 21** & **Spring Boot 4.2.0** (Maven)
- **PostgreSQL 17** + **Spring Data JPA** + **Flyway** migrations
- **Redis 7** (manajemen sesi multi-perangkat, refresh token rotation, token verifikasi email & reset password, cooldown anti-spam)
- **Spring Security** + **JWT** (`jjwt 0.12.6`)
- **Spring Mail** (pengiriman email asinkron via **Mailpit** di lokal)
- **SpringDoc OpenAPI 3.1.1** (Code-First API spec di `/v3/api-docs`)

### Frontend (`web/`)

- **Next.js 15** (App Router) & **React 19** (`pnpm`)
- **TypeScript 5** (`strict: true`)
- **Tailwind CSS v4**, **shadcn/ui** (Radix UI), **Lucide Icons**, **Sonner**
- **TanStack Query v5** + **@hey-api/openapi-ts** (`types`, `sdk`, `zod` v3, dan hooks `@tanstack/react-query`)
- **React Hook Form** + **Zod**, **@dnd-kit/core** (drag-and-drop Kanban), **Tiptap** & **React Markdown**, **date-fns** & **react-day-picker**

---

## Fitur yang Sudah Tersedia

### Autentikasi & Profil

- Registrasi akun, verifikasi email via token (Redis TTL), dan _resend_ verifikasi dengan batas _cooldown_.
- Login multi-perangkat dengan _Access Token_ (JWT) dan _Refresh Token rotation_ (HttpOnly cookie).
- Daftar sesi aktif per perangkat, _logout_ / cabut sesi per perangkat, serta _revoke all sessions_.
- Lupa kata sandi (_forgot/reset password_) via token sekali pakai (Redis TTL) dan pembaruan profil / password (`/profile`).

### Proyek, Anggota & Undangan

- Pembuatan proyek baru dengan prefix kode tiket unik (`code_prefix`) dan pembuatan otomatis 3 stage workflow awal (`TODO`, `IN PROGRESS`, `DONE`).
- Manajemen metadata dan status proyek (`on_going`, `on_hold`, `done`, `archived`) beserta mode _read-only_ untuk proyek berstatus `archived`.
- Sistem peran berbasis proyek (**ADMIN**, **MAINTAINER**, **MEMBER**): atur peran, transfer kepemilikan ADMIN, keluarkan anggota (_kick_), dan keluar mandiri (_leave_). Saat anggota keluar/dikeluarkan, relasi tiket (`assignee`, `assigned_at`, `reporter`) otomatis dibersihkan.
- Undangan anggota via email (`project_invitations` dengan status `pending`/`declined`, _lazy expiration_, terima/tolak/batalkan undangan).

### Workflow, Sprint & Ticketing

- Manajemen stage workflow kustom per proyek: tambah, ubah nama/`color_hex`/`is_done`, ubah urutan (_reorder_), dan hapus stage dengan pemindahan tiket aktif.
- Manajemen **Sprint** (`planned`, `active`, `completed`) untuk ADMIN & MAINTAINER dengan validasi judul unik, rentang tanggal valid, dan maksimal **1 sprint `active`** per proyek. Menghapus sprint mengembalikan tiket terkait ke `BACKLOG`.
- Pembuatan & pembaruan tiket lengkap dengan penomoran otomatis per proyek, deskripsi Markdown/rich text, `priority` 4 tingkat (`low`, `medium`, `high`, `critical`), `assignee`, `due_date`, dan penugasan sprint (`planned`/`active` atau `BACKLOG`).
- Kontrol visibilitas tiket (_soft-delete_) melalui flag `is_visible_to_member` (khusus ADMIN & MAINTAINER).

### Project Board, Table View & Dashboard

- Tampilan proyek berbasis **Tabs**:
  - **Kanban Board**: menampilkan tiket pada sprint `active`, _drag-and-drop_ antar kolom dengan **Optimistic Locking** (`version` / `409 Conflict`), sorting prioritas, banner sprint aktif, dan empty state saat belum ada sprint aktif.
  - **All Tickets Table**: menampilkan seluruh tiket proyek termasuk `BACKLOG` dengan badge status ber-`color_hex`, paginasi **Spring `Pageable` + TanStack Query** (`keepPreviousData`), selector ukuran halaman (`10`, `25`, `40`, `50`), **Advance Filter** (`sprintId`, `statusId`, `priority`, rentang `dueFrom`–`dueTo`), dan sinkronisasi state di URL query params (1-indexed `page`).
- **Dashboard**: daftar proyek _compact_ (dengan paginasi client) dan tabel **My Active Tickets** (`GET /api/tickets/me`) berisi tiket aktif (`is_done = false`, proyek non-archived) terurut `priority DESC` dengan paginasi server.
- **Notifikasi Email Asinkron**: pengiriman email `AFTER_COMMIT` untuk verifikasi akun, reset password, undangan proyek, dan _assignment_ tiket (mengecualikan _self-assign_ dan tiket tersembunyi bagi `MEMBER`).
- **UI Shell Notifikasi Navbar**: komponen `NotificationPopover` di Navbar sudah disiapkan sebagai kerangka awal _(saat ini masih memakai data mock sampai backend notifikasi in-app selesai)_.

---

## Roadmap / On Going

Pengembangan lanjutan yang masih berjalan atau direncanakan berikutnya:

- [x] **Advance Search lanjutan**: pencarian teks bebas (`q` pada `code`/`title`) dan filter tambahan (mis. `assignee` / khusus `BACKLOG`) pada All Tickets Table.
- [ ] **Komentar + `@mention`**: komentar _flat_ pada tiket dengan fitur `@user` mention (`react-mentions-ts`) dan _cooldown_ Redis anti-spam.
- [ ] **Attachment**: lampiran multi-cakupan (`project`, `sprint`, `ticket`) untuk kategori `link`, `image`, `video`, `document`, dan `audio` menggunakan Object Storage S3-compatible (_Presigned URL_: Cloudflare R2 / MinIO lokal).
- [ ] **In-App Notifications**: integrasi backend _event-driven_ untuk menggabungkan notifikasi in-app (_coalesced unread_) dan email dari seluruh _domain event_.
- [ ] **Performance Testing & Indexing**: evaluasi bottleneck query menggunakan `EXPLAIN ANALYZE` dan penambahan read-index strategis.

---

## Struktur Repositori

```text
taskflow/
├── .github/workflows/
│   ├── api-ci.yml            # CI terpisah untuk taskflowapi/
│   └── web-ci.yml            # CI terpisah untuk web/
├── taskflowapi/              # Backend Spring Boot 4.2 (Java 21, Maven)
├── web/                      # Frontend Next.js 15 (React 19, TypeScript, pnpm)
├── docker-compose.yml        # Infra lokal (postgres, redis, mailpit) + profile full
└── Makefile                  # Command harian terpadu
```

> Catatan: folder `docs/` bersifat dokumentasi lokal (tidak di-track di Git).

---

## Menjalankan Proyek Secara Lokal

### 1. Prasyarat

- Java 21
- Node.js & `pnpm`
- Docker & Docker Compose

### 2. Nyalakan Infrastruktur Lokal

```bash
make infra-up
```

Layanan yang berjalan:

- **PostgreSQL 17**: `localhost:5432`
- **Redis 7**: `localhost:6379`
- **Mailpit SMTP**: `localhost:1025` | **Web UI**: `http://localhost:8025`

_(Opsional: jalankan seluruh stack lewat Docker dengan `docker compose --profile full up --build`.)_

### 3. Jalankan Backend & Frontend

Buka dua terminal terpisah:

```bash
make dev-api   # Spring Boot API di http://localhost:8080
make dev-web   # Next.js web app di http://localhost:3000
```

> Pastikan variabel environment (mis. pada file `.env` lokal) sudah disesuaikan jika tidak memakai nilai default di `taskflowapi/src/main/resources/application.yaml` dan `docker-compose.yml`.

---

## Daftar Command (`Makefile`)

| Command                                                  | Fungsi                                                                                       |
| -------------------------------------------------------- | -------------------------------------------------------------------------------------------- |
| `make infra-up` / `make infra-down` / `make infra-reset` | Menyalakan, menghentikan, atau mereset volume PostgreSQL, Redis, & Mailpit                   |
| `make dev-api`                                           | Menjalankan backend Spring Boot (`taskflowapi/`)                                             |
| `make dev-web`                                           | Menjalankan frontend Next.js (`web/`)                                                        |
| `make api-sync`                                          | Mengambil `/v3/api-docs` ke `web/lib/api/openapi.json` dan menjalankan `@hey-api/openapi-ts` |
| `make test-api`                                          | Menjalankan seluruh unit & integration test backend (`./mvnw test`)                          |
| `make new-migration name=<nama>`                         | Membuat file migrasi Flyway baru ber-timestamp                                               |
| `make lint-web`                                          | Menjalankan ESLint dan `tsc --noEmit` pada `web/`                                            |
| `make build-web`                                         | Menjalankan production build Next.js                                                         |

---

## Alur Kontrak API (Code-First)

Backend Java (`taskflowapi/`) merupakan _single source of truth_ untuk kontrak API:

```text
Spring Boot DTO (record) & @RestController
   └── springdoc-openapi -> /v3/api-docs
         └── web/lib/api/openapi.json
               └── make api-sync (@hey-api/openapi-ts)
                     └── web/lib/api/generated/
                           ├── types.gen.ts
                           ├── sdk.gen.ts
                           ├── zod.gen.ts
                           └── @tanstack/react-query.gen.ts
```

Setiap kali ada perubahan endpoint atau DTO di backend, jalankan `make api-sync` (saat API lokal aktif di `:8080`) lalu verifikasi frontend dengan `make lint-web`.

---

## CI/CD

Workflow GitHub Actions dipisahkan berdasarkan direktori perubahan (_path filter_):

- `.github/workflows/api-ci.yml` — untuk perubahan di `taskflowapi/`
- `.github/workflows/web-ci.yml` — untuk perubahan di `web/`
