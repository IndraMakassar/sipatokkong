-- =====================================================================
-- Sipatokkong — 0019: optional GPS coordinates on volunteer attendance
--
-- Ported from `origin/tambah-tambah-di-absen` and renumbered to 0019 to
-- avoid colliding with `0014_tugas_penyelesaian_feedback.sql`.
-- Both columns are nullable so visits remain savable when GPS is unavailable
-- or location permission is denied.
-- =====================================================================

alter table public.presensi
    add column if not exists latitude float8,
    add column if not exists longitude float8;

comment on column public.presensi.latitude is 'Latitude of the volunteer when logging the visit.';
comment on column public.presensi.longitude is 'Longitude of the volunteer when logging the visit.';
