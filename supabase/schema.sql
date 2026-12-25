begin;

create table if not exists public.harga_komoditas (
    komoditas_id text not null check (komoditas_id in ('beras', 'cabai', 'bawang', 'jagung', 'tomat', 'telur')),
    tanggal date not null,
    harga integer not null check (harga > 0),
    jenis text not null check (jenis in ('AKTUAL', 'PREDIKSI')),
    horizon_hari integer not null default 0,
    gambar_url text,
    primary key (komoditas_id, tanggal, jenis, horizon_hari),
    check ((jenis = 'AKTUAL' and horizon_hari = 0) or (jenis = 'PREDIKSI' and horizon_hari in (7, 30)))
);

create table if not exists public.penawaran (
    id text primary key,
    penjual_id text not null,
    komoditas_id text not null check (komoditas_id in ('beras', 'cabai', 'bawang', 'jagung', 'tomat', 'telur')),
    judul text not null,
    deskripsi text not null,
    jumlah_awal integer not null check (jumlah_awal >= 0),
    stok_tersedia integer not null check (stok_tersedia between 0 and jumlah_awal),
    tanggal_panen date,
    lat double precision not null check (lat between -90 and 90),
    lng double precision not null check (lng between -180 and 180),
    status text not null check (status in ('AKTIF', 'HABIS', 'DITUTUP')),
    foto_url text,
    nama_penjual text not null default '',
    desa_penjual text not null default '',
    versi text not null default gen_random_uuid()::text
);

create index if not exists penawaran_foto_url_idx on public.penawaran (foto_url) where foto_url is not null;

create or replace function public.perbarui_versi_penawaran()
returns trigger language plpgsql set search_path = '' as $$
begin
    if new.versi = old.versi then
        new.versi := gen_random_uuid()::text;
    end if;
    return new;
end;
$$;

drop trigger if exists penawaran_versi on public.penawaran;
create trigger penawaran_versi before update on public.penawaran
for each row execute function public.perbarui_versi_penawaran();

alter table public.harga_komoditas enable row level security;
alter table public.penawaran enable row level security;

grant usage on schema public to anon;
grant select, insert, update, delete on public.harga_komoditas, public.penawaran to anon;

drop policy if exists "Demo harga komoditas" on public.harga_komoditas;
create policy "Demo harga komoditas" on public.harga_komoditas
for all to anon using (true) with check (true);

drop policy if exists "Demo penawaran" on public.penawaran;
create policy "Demo penawaran" on public.penawaran
for all to anon using (true) with check (true);

insert into storage.buckets (id, name, public, allowed_mime_types)
values ('foto-panen', 'foto-panen', true, array['image/jpeg', 'image/png', 'image/webp'])
on conflict (id) do update set public = excluded.public, allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "Demo foto panen baca" on storage.objects;
drop policy if exists "Demo foto panen unggah" on storage.objects;
drop policy if exists "Demo foto panen ubah" on storage.objects;
drop policy if exists "Demo foto panen hapus" on storage.objects;

create policy "Demo foto panen baca" on storage.objects for select to anon
using (bucket_id = 'foto-panen');
create policy "Demo foto panen unggah" on storage.objects for insert to anon
with check (bucket_id = 'foto-panen');
create policy "Demo foto panen ubah" on storage.objects for update to anon
using (bucket_id = 'foto-panen') with check (bucket_id = 'foto-panen');
create policy "Demo foto panen hapus" on storage.objects for delete to anon
using (bucket_id = 'foto-panen');

alter table public.penawaran replica identity full;

do $$
begin
    if not exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
        create publication supabase_realtime;
    end if;
    if not exists (
        select 1 from pg_publication_tables
        where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'penawaran'
    ) then
        alter publication supabase_realtime add table public.penawaran;
    end if;
end;
$$;

with hari_demo as (
    select (now() at time zone 'Asia/Jakarta')::date as hari_ini
), data_seed (komoditas_id, hari_ini, persen_minggu, prediksi_7, prediksi_30) as (
    values
        ('beras', 14500, 1.4, 14700, 15000),
        ('cabai', 45000, 12.5, 47000, 49500),
        ('bawang', 35000, -6.1, 34000, 33000),
        ('jagung', 8000, 1.5, 8100, 8300),
        ('tomat', 12000, -3.2, 11700, 11500),
        ('telur', 2800, 2.2, 2850, 2900)
), acuan as (
    select *, floor(hari_ini / (1 + persen_minggu / 100.0) + 0.5)::integer as minggu_lalu
    from data_seed
), awal as (
    select *, floor(minggu_lalu * (1 - persen_minggu / 300.0) + 0.5)::integer as harga_awal
    from acuan
)
insert into public.harga_komoditas (komoditas_id, tanggal, harga, jenis, horizon_hari)
select
    awal.komoditas_id,
    hari_demo.hari_ini - hari_lalu,
    floor(
        case when hari_lalu >= 7 then harga_awal + (minggu_lalu - harga_awal) * (29 - hari_lalu) / 22.0
             else minggu_lalu + (awal.hari_ini - minggu_lalu) * (7 - hari_lalu) / 7.0
        end
        + case when hari_lalu in (0, 7) then 0 else sin(hari_lalu * 1.7) * awal.hari_ini * 0.012 end
        + 0.5
    )::integer,
    'AKTUAL',
    0
from awal cross join hari_demo cross join generate_series(0, 29) as seri(hari_lalu)
union all
select awal.komoditas_id, hari_demo.hari_ini + prediksi.horizon, prediksi.harga, 'PREDIKSI', prediksi.horizon
from awal cross join hari_demo
cross join lateral (values (7, awal.prediksi_7), (30, awal.prediksi_30)) as prediksi(horizon, harga)
on conflict (komoditas_id, tanggal, jenis, horizon_hari) do nothing;

with hari_demo as (
    select (now() at time zone 'Asia/Jakarta')::date as hari_ini
), seed (id, penjual_id, komoditas_id, judul, deskripsi, jumlah_awal, stok_tersedia, hari_panen, lat, lng, status, nama_penjual, desa_penjual) as (
    values
        ('o-1', 'p-rajeg', 'cabai', 'Cabai Merah Keriting',
         'Cabai merah keriting hasil panen anggota Gapoktan Rajeg. Dipetik saat panen, dikemas per 10 kg. Pembeli boleh mengambil sebagian stok.',
         200, 200, 3, -6.0870, 106.5260, 'AKTIF', 'Gapoktan Rajeg', 'Desa Ranca Bango, Rajeg'),
        ('o-2', 'p-rajeg', 'beras', 'Beras Premium',
         'Beras premium dari padi Ciherang, digiling di penggilingan desa dan dikemas karung 25 kg.',
         500, 500, 17, -6.0870, 106.5260, 'AKTIF', 'Gapoktan Rajeg', 'Desa Ranca Bango, Rajeg'),
        ('o-3', 'p-rajeg', 'jagung', 'Jagung Manis Pipilan',
         'Jagung manis dipipil setelah panen, cocok untuk katering dan jajanan.',
         300, 0, -22, -6.0870, 106.5260, 'HABIS', 'Gapoktan Rajeg', 'Desa Ranca Bango, Rajeg'),
        ('o-4', 'p-rajeg', 'bawang', 'Bawang Merah',
         'Bawang merah lokal ukuran sedang, sudah dijemur 3 hari.',
         150, 150, 11, -6.0870, 106.5260, 'AKTIF', 'Gapoktan Rajeg', 'Desa Ranca Bango, Rajeg'),
        ('o-5', 'p-mauk', 'beras', 'Beras Premium',
         'Beras premium Gapoktan Mauk, kadar air rendah sehingga tahan disimpan.',
         500, 400, 0, -6.0620, 106.5100, 'AKTIF', 'Gapoktan Mauk', 'Desa Mauk Barat, Mauk'),
        ('o-6', 'p-kresek', 'jagung', 'Jagung Manis Pipilan',
         'Jagung manis Kresek, dipipil dan dikemas per 20 kg.',
         400, 320, -1, -6.1150, 106.3900, 'AKTIF', 'Gapoktan Kresek', 'Desa Kresek, Kresek'),
        ('o-7', 'p-sepatan', 'tomat', 'Tomat Segar',
         'Tomat merah segar, dipetik setengah matang supaya tahan di perjalanan.',
         150, 150, 19, -6.1180, 106.5800, 'AKTIF', 'Gapoktan Sepatan', 'Desa Sepatan, Sepatan'),
        ('o-8', 'p-cikupa', 'telur', 'Telur Ayam Kampung',
         'Telur ayam kampung dari peternak anggota Gapoktan Cikupa. Sudah tersedia dan siap kirim.',
         1000, 1000, null, -6.2330, 106.5100, 'AKTIF', 'Gapoktan Cikupa', 'Desa Bitung Jaya, Cikupa'),
        ('o-9', 'p-mauk', 'bawang', 'Bawang Merah Brebes',
         'Bibit Brebes yang ditanam di Mauk. Umbi besar, cocok untuk sambal dan bumbu dasar.',
         350, 350, 9, -6.0620, 106.5100, 'AKTIF', 'Gapoktan Mauk', 'Desa Mauk Barat, Mauk'),
        ('o-10', 'p-sepatan', 'cabai', 'Cabai Rawit Merah',
         'Cabai rawit merah pedas, panen bertahap setiap minggu.',
         120, 25, 0, -6.1180, 106.5800, 'AKTIF', 'Gapoktan Sepatan', 'Desa Sepatan, Sepatan'),
        ('o-11', 'p-kresek', 'beras', 'Beras Pandan Wangi',
         'Beras pandan wangi Kresek. Penawaran ditutup karena stok dipakai untuk kebutuhan anggota.',
         200, 200, 40, -6.1150, 106.3900, 'DITUTUP', 'Gapoktan Kresek', 'Desa Kresek, Kresek')
)
insert into public.penawaran (
    id, penjual_id, komoditas_id, judul, deskripsi, jumlah_awal, stok_tersedia, tanggal_panen, lat, lng, status,
    nama_penjual, desa_penjual, versi
)
select id, penjual_id, komoditas_id, judul, deskripsi, jumlah_awal, stok_tersedia, hari_demo.hari_ini + hari_panen,
       lat, lng, status, nama_penjual, desa_penjual, 'seed'
from seed cross join hari_demo
on conflict (id) do nothing;

commit;
