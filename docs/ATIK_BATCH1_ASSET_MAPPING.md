# ATIK BATCH 1 — ASSET MAPPING DOCUMENTATION

Dokumen ini memetakan seluruh resource aset yang telah dipasang dari `ATIK_Mentahan_Desain_Batch1` ke `app/src/main/res/` untuk 15 layar utama ATIK.

---

## DOKUMENTASI NAMA & STATUS LENGKAP ASET (95 FILE TOTAL)

- **Values XML (2 file)**:
  - `app/src/main/res/values/atik_pz_colors.xml`
  - `app/src/main/res/values/atik_pz_dimens.xml`

- **Drawable Vector XML (68 file)**:
  - `atik_pz_ic_eye.xml`, `atik_pz_ic_map.xml`, `atik_pz_ic_pin.xml`, `atik_pz_bg_card.xml`, `atik_pz_bg_page.xml`
  - `atik_pz_ic_bank.xml`, `atik_pz_ic_bell.xml`, `atik_pz_ic_copy.xml`, `atik_pz_ic_dots.xml`, `atik_pz_ic_edit.xml`
  - `atik_pz_ic_help.xml`, `atik_pz_ic_home.xml`, `atik_pz_ic_list.xml`, `atik_pz_ic_lock.xml`, `atik_pz_ic_mail.xml`
  - `atik_pz_ic_plus.xml`, `atik_pz_ic_scan.xml`, `atik_pz_ic_user.xml`, `atik_pz_ic_alert.xml`, `atik_pz_ic_chart.xml`
  - `atik_pz_ic_clock.xml`, `atik_pz_ic_flash.xml`, `atik_pz_ic_heart.xml`, `atik_pz_ic_photo.xml`, `atik_pz_ic_route.xml`
  - `atik_pz_ic_share.xml`, `atik_pz_ic_users.xml`, `atik_pz_bg_search.xml`, `atik_pz_ic_camera.xml`, `atik_pz_ic_filter.xml`
  - `atik_pz_ic_logout.xml`, `atik_pz_ic_search.xml`, `atik_pz_ic_shield.xml`, `atik_pz_ic_ticket.xml`, `atik_pz_ic_wallet.xml`
  - `atik_pz_bg_divider.xml`, `atik_pz_ic_history.xml`, `atik_pz_ic_id_card.xml`, `atik_pz_ic_receipt.xml`, `atik_pz_ic_refresh.xml`
  - `atik_pz_ic_voucher.xml`, `atik_pz_bg_skeleton.xml`, `atik_pz_ic_building.xml`, `atik_pz_ic_calendar.xml`, `atik_pz_ic_download.xml`
  - `atik_pz_ic_settings.xml`, `atik_pz_bg_card_soft.xml`, `atik_pz_bg_tile_icon.xml`, `atik_pz_ic_file_text.xml`, `atik_pz_ic_megaphone.xml`
  - `atik_pz_ic_arrow_left.xml`, `atik_pz_ic_scan_white.xml`, `atik_pz_bg_checkin_fab.xml`, `atik_pz_bg_map_surface.xml`, `atik_pz_bg_nav_surface.xml`
  - `atik_pz_bg_pill_active.xml`, `atik_pz_ic_badge_check.xml`, `atik_pz_ic_credit_card.xml`, `atik_pz_ic_list_filter.xml`, `atik_pz_ic_check_circle.xml`
  - `atik_pz_ic_chevron_down.xml`, `atik_pz_bg_pill_inactive.xml`, `atik_pz_bg_status_danger.xml`, `atik_pz_ic_chevron_right.xml`, `atik_pz_ic_file_download.xml`
  - `atik_pz_bg_circle_primary.xml`, `atik_pz_bg_outline_button.xml`, `atik_pz_bg_primary_button.xml`, `atik_pz_bg_status_success.xml`, `atik_pz_bg_status_warning.xml`
  - `atik_pz_bg_ticket_surface.xml`, `atik_pz_bg_camera_viewport.xml`, `atik_pz_bg_gallery_thumbnail.xml`

- **Drawable-nodpi PNG (25 file)**:
  - `atik_pz_latar_wave.png`, `atik_pz_wave_strip.png`, `atik_pz_avatar_biru.png`, `atik_pz_lockup_navy.png`, `atik_pz_lockup_putih.png`
  - `atik_pz_footer_ornamen.png`, `atik_pz_header_eo_base.png`, `atik_pz_logo_asli_putih.png`, `atik_pz_tile_ikon_kosong.png`, `atik_pz_logo_asli_primary.png`
  - `atik_pz_state_tanpa_acara.png`, `atik_pz_header_eo_dekorasi.png`, `atik_pz_tiket_kartu_kosong.png`, `atik_pz_header_pembeli_base.png`, `atik_pz_peta_belum_tersedia.png`
  - `atik_pz_scan_corner_overlay.png`, `atik_pz_state_tanpa_pesanan.png`, `atik_pz_ornamen_kawung_halus.png`, `atik_pz_poster_senja_preview.png`, `atik_pz_nav_eo_5_posisi_final.png`
  - `atik_pz_foto_venue_placeholder.png`, `atik_pz_header_pembeli_dekorasi.png`, `atik_pz_poster_senja_alt_preview.png`, `atik_pz_poster_design_lab_preview.png`, `atik_pz_poster_ruang_rasa_preview.png`
  - `atik_pz_poster_coffee_promo_preview.png`, `atik_pz_poster_ruang_purple_preview.png`, `atik_pz_poster_design_lab_alt_preview.png`, `atik_pz_poster_festival_promo_preview.png`

---

## PEMETAAN METADATA ASET KE 15 HALAMAN BATCH 1

### 01. Akun Pembeli
- **Referensi PNG**: `REFERENSI_15_HALAMAN/01_Akun_Pembeli_REFERENSI.png`
- **Header**: `atik_pz_header_pembeli_dekorasi.png`
- **Background & Card**: `atik_pz_bg_page.xml`, `atik_pz_bg_card.xml`, `atik_pz_avatar_biru.png`
- **Ikon**: `atik_pz_ic_ticket.xml`, `atik_pz_ic_history.xml`, `atik_pz_ic_heart.xml`, `atik_pz_ic_voucher.xml`, `atik_pz_ic_user.xml`, `atik_pz_ic_credit_card.xml`, `atik_pz_ic_shield.xml`, `atik_pz_ic_help.xml`, `atik_pz_ic_logout.xml`
- **Activity/Fragment**: `AccountActivity.kt` / `activity_account.xml`
- **Status Kesiapan**: SIAP (Resource Ready)

### 02. Tiket Saya
- **Referensi PNG**: `REFERENSI_15_HALAMAN/02_Tiket_Saya_REFERENSI.png`
- **Header**: `atik_pz_header_pembeli_dekorasi.png`
- **Background & Card**: `atik_pz_bg_pill_active.xml`, `atik_pz_bg_pill_inactive.xml`, `atik_pz_bg_status_success.xml`, `atik_pz_state_tanpa_pesanan.png`
- **Ikon**: `atik_pz_ic_ticket.xml`, `atik_pz_ic_calendar.xml`, `atik_pz_ic_pin.xml`
- **Activity/Fragment**: `CheckoutActivity.kt` (`MY_TICKETS`)
- **Status Kesiapan**: SIAP (Resource Ready)

### 03. Riwayat Pesanan
- **Referensi PNG**: `REFERENSI_15_HALAMAN/03_Riwayat_Pesanan_REFERENSI.png`
- **Header**: `atik_pz_header_pembeli_dekorasi.png`
- **Background & Card**: `atik_pz_bg_search.xml`, `atik_pz_bg_status_success.xml`, `atik_pz_bg_status_warning.xml`, `atik_pz_bg_status_danger.xml`
- **Ikon**: `atik_pz_ic_search.xml`, `atik_pz_ic_history.xml`, `atik_pz_ic_ticket.xml`
- **Activity/Fragment**: `CheckoutActivity.kt` (`ORDER_HISTORY`)
- **Status Kesiapan**: SIAP (Resource Ready)

### 04. Detail Pesanan Pembeli
- **Referensi PNG**: `REFERENSI_15_HALAMAN/04_Detail_Pesanan_Pembeli_REFERENSI.png`
- **Header**: `atik_pz_header_pembeli_dekorasi.png`
- **Background & Card**: `atik_pz_bg_card.xml`, `atik_pz_bg_status_success.xml`, `atik_pz_bg_outline_button.xml`
- **Ikon**: `atik_pz_ic_check_circle.xml`, `atik_pz_ic_file_download.xml`, `atik_pz_ic_ticket.xml`
- **Activity/Fragment**: `CheckoutActivity.kt` (`showOrderDetail`)
- **Status Kesiapan**: SIAP (Resource Ready)

### 05. E-Tiket & QR
- **Referensi PNG**: `REFERENSI_15_HALAMAN/05_E_Tiket_QR_REFERENSI.png`
- **Header**: `atik_pz_header_pembeli_dekorasi.png`
- **Background & Card**: `atik_pz_bg_ticket_surface.xml`, `atik_pz_bg_card.xml`, `atik_pz_bg_status_success.xml`
- **Ikon**: `atik_pz_ic_clock.xml`, `atik_pz_ic_copy.xml`, `atik_pz_ic_share.xml`, `atik_pz_ic_download.xml`
- **Activity/Fragment**: `CheckoutActivity.kt` (`loadTickets`)
- **Status Kesiapan**: SIAP (Resource Ready)

### 06. Detail Acara Pembeli
- **Referensi PNG**: `REFERENSI_15_HALAMAN/06_Detail_Acara_Pembeli_REFERENSI.png`
- **Header**: Hero Banner / `atik_pz_header_pembeli_dekorasi.png`
- **Background & Card**: `atik_pz_bg_map_surface.xml`, `atik_pz_peta_belum_tersedia.png`, `atik_pz_foto_venue_placeholder.png`
- **Ikon**: `atik_pz_ic_heart.xml`, `atik_pz_ic_pin.xml`, `atik_pz_ic_calendar.xml`, `atik_pz_ic_map.xml`, `atik_pz_ic_route.xml`
- **Activity/Fragment**: `DetailEventActivity.kt` / `TEMPLATE_LAYOUT_XML/06_Detail_Acara_Pembeli.xml`
- **Status Kesiapan**: SIAP (Resource Ready)

### 07. Dashboard EO
- **Referensi PNG**: `REFERENSI_15_HALAMAN/07_Dashboard_EO_REFERENSI.png`
- **Header**: `atik_pz_header_eo_dekorasi.png`
- **Background & Card**: `atik_pz_bg_card.xml`, `atik_pz_bg_tile_icon.xml`, `atik_pz_bg_primary_button.xml`
- **Ikon**: `atik_pz_ic_chart.xml`, `atik_pz_ic_wallet.xml`, `atik_pz_ic_scan.xml`, `atik_pz_ic_plus.xml`
- **Activity/Fragment**: `AccountActivity.kt` (EO mode)
- **Status Kesiapan**: SIAP (Resource Ready)

### 08. Acara Saya EO
- **Referensi PNG**: `REFERENSI_15_HALAMAN/08_Acara_Saya_EO_REFERENSI.png`
- **Header**: `atik_pz_header_eo_dekorasi.png`
- **Background & Card**: `atik_pz_bg_search.xml`, `atik_pz_bg_pill_active.xml`, `atik_pz_state_tanpa_acara.png`
- **Ikon**: `atik_pz_ic_search.xml`, `atik_pz_ic_plus.xml`, `atik_pz_ic_megaphone.xml`, `atik_pz_ic_settings.xml`
- **Activity/Fragment**: `EoRegistrationActivity.kt`
- **Status Kesiapan**: SIAP (Resource Ready)

### 09. Detail Pengelolaan Acara EO
- **Referensi PNG**: `REFERENSI_15_HALAMAN/09_Detail_Pengelolaan_Acara_EO_REFERENSI.png`
- **Header**: `atik_pz_header_eo_dekorasi.png`
- **Background & Card**: `atik_pz_bg_card.xml`, `atik_pz_bg_tile_icon.xml`
- **Ikon**: `atik_pz_ic_settings.xml`, `atik_pz_ic_ticket.xml`, `atik_pz_ic_users.xml`, `atik_pz_ic_megaphone.xml`, `atik_pz_ic_file_text.xml`
- **Activity/Fragment**: `TEMPLATE_LAYOUT_XML/09_Detail_Pengelolaan_Acara_EO.xml`
- **Status Kesiapan**: SIAP (Resource Ready)

### 10. Promosi & Kampanye EO (Submenu Acara)
- **Referensi PNG**: `REFERENSI_15_HALAMAN/10_Promosi_Kampanye_EO_REFERENSI.png`
- **Header**: `atik_pz_header_eo_dekorasi.png`
- **Background & Card**: `atik_pz_bg_card.xml`, `atik_pz_bg_status_success.xml`
- **Ikon**: `atik_pz_ic_megaphone.xml`, `atik_pz_ic_chart.xml`, `atik_pz_ic_plus.xml`
- **Activity/Fragment**: EO Submenu Layout
- **Status Kesiapan**: SIAP (Resource Ready)

### 11. Pilih Acara Check-in EO
- **Referensi PNG**: `REFERENSI_15_HALAMAN/11_Pilih_Acara_Checkin_EO_REFERENSI.png`
- **Header**: `atik_pz_header_eo_dekorasi.png`
- **Background & Card**: `atik_pz_bg_search.xml`, `atik_pz_bg_card.xml`
- **Ikon**: `atik_pz_ic_scan.xml`, `atik_pz_ic_search.xml`, `atik_pz_ic_calendar.xml`
- **Activity/Fragment**: `TEMPLATE_LAYOUT_XML/11_Pilih_Acara_Checkin.xml`
- **Status Kesiapan**: SIAP (Resource Ready)

### 12. Scanner QR EO
- **Referensi PNG**: `REFERENSI_15_HALAMAN/12_Scanner_QR_EO_REFERENSI.png`
- **Header**: Header Kamera / `atik_pz_bg_nav_surface.xml`
- **Background & Card**: `atik_pz_bg_camera_viewport.xml`, `atik_pz_scan_corner_overlay.png`
- **Ikon**: `atik_pz_ic_flash.xml`, `atik_pz_ic_id_card.xml`, `atik_pz_ic_scan_white.xml`
- **Activity/Fragment**: `TEMPLATE_LAYOUT_XML/12_Scanner_QR_EO.xml`
- **Status Kesiapan**: SIAP (Resource Ready)

### 13. Pesanan EO
- **Referensi PNG**: `REFERENSI_15_HALAMAN/13_Pesanan_EO_REFERENSI.png`
- **Header**: `atik_pz_header_eo_dekorasi.png`
- **Background & Card**: `atik_pz_bg_search.xml`, `atik_pz_bg_card.xml`
- **Ikon**: `atik_pz_ic_receipt.xml`, `atik_pz_ic_search.xml`, `atik_pz_ic_list_filter.xml`
- **Activity/Fragment**: `TEMPLATE_LAYOUT_XML/13_Pesanan_EO.xml`
- **Status Kesiapan**: SIAP (Resource Ready)

### 14. Detail Pesanan EO
- **Referensi PNG**: `REFERENSI_15_HALAMAN/14_Detail_Pesanan_EO_REFERENSI.png`
- **Header**: `atik_pz_header_eo_dekorasi.png`
- **Background & Card**: `atik_pz_bg_card.xml`, `atik_pz_bg_status_success.xml`
- **Ikon**: `atik_pz_ic_user.xml`, `atik_pz_ic_mail.xml`, `atik_pz_ic_ticket.xml`
- **Activity/Fragment**: `TEMPLATE_LAYOUT_XML/14_Detail_Pesanan_EO.xml`
- **Status Kesiapan**: SIAP (Resource Ready)

### 15. Profil EO
- **Referensi PNG**: `REFERENSI_15_HALAMAN/15_Profil_EO_REFERENSI.png`
- **Header**: `atik_pz_header_eo_dekorasi.png`
- **Background & Card**: `atik_pz_bg_page.xml`, `atik_pz_bg_card.xml`
- **Ikon**: `atik_pz_ic_badge_check.xml`, `atik_pz_ic_building.xml`, `atik_pz_ic_bank.xml`, `atik_pz_ic_users.xml`, `atik_pz_ic_bell.xml`
- **Activity/Fragment**: `AccountActivity.kt` (EO mode)
- **Status Kesiapan**: SIAP (Resource Ready)

---

## BOTTOM NAVIGATION DESIGN SPECIFICATION

- **Navigasi Pembeli**:
  - `Beranda` (`atik_pz_ic_home.xml`)
  - `Jelajah` (`ic_explore.xml`)
  - `Tiket Saya` (`atik_pz_ic_ticket.xml`)
  - `Akun` (`atik_pz_ic_user.xml`)

- **Navigasi EO (5 Posisi)**:
  - `Dashboard` (`atik_pz_ic_chart.xml`)
  - `Acara` (`atik_pz_ic_calendar.xml`)
  - **`Check-in` (FAB di Tengah)**: Background `atik_pz_bg_checkin_fab.xml` (Lingkaran Biru `#075AF0`, Diameter 56dp, Raised 14dp), Ikon `atik_pz_ic_scan_white.xml`
  - `Pesanan` (`atik_pz_ic_receipt.xml`)
  - `Profil` (`atik_pz_ic_user.xml`)
