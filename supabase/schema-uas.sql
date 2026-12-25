begin;

create schema if not exists tani_private;
revoke all on schema tani_private from public, anon, authenticated;

create table if not exists public.profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    email text not null,
    role text check (role in ('penjual', 'pembeli', 'logistik', 'admin')),
    data jsonb not null,
    version text not null default gen_random_uuid()::text,
    updated_at timestamptz not null default clock_timestamp(),
    deleted boolean not null default false
);

alter table public.penawaran
    add column if not exists owner_id uuid references public.profiles(id),
    add column if not exists seller_blocked boolean not null default false,
    add column if not exists updated_at timestamptz not null default clock_timestamp(),
    add column if not exists deleted boolean not null default false;

create table if not exists public.pesanan (
    id text primary key,
    offer_id text not null references public.penawaran(id),
    buyer_id uuid not null references public.profiles(id),
    seller_id uuid not null references public.profiles(id),
    data jsonb not null,
    version text not null default gen_random_uuid()::text,
    updated_at timestamptz not null default clock_timestamp(),
    deleted boolean not null default false
);

create table if not exists public.pengiriman (
    id text primary key,
    order_id text not null unique references public.pesanan(id),
    mitra_id uuid references public.profiles(id),
    data jsonb not null,
    version text not null default gen_random_uuid()::text,
    updated_at timestamptz not null default clock_timestamp(),
    deleted boolean not null default false
);

create table if not exists public.kendala (
    id text primary key,
    order_id text not null references public.pesanan(id),
    reporter_id uuid not null references public.profiles(id),
    data jsonb not null,
    version text not null default gen_random_uuid()::text,
    updated_at timestamptz not null default clock_timestamp(),
    deleted boolean not null default false
);

create table if not exists public.aktivitas (
    id text primary key,
    actor_id uuid not null references public.profiles(id),
    data jsonb not null,
    version text not null default gen_random_uuid()::text,
    updated_at timestamptz not null default clock_timestamp(),
    deleted boolean not null default false
);

create table if not exists tani_private.applied_batches (
    user_id uuid not null references public.profiles(id) on delete cascade,
    id uuid not null,
    applied_at timestamptz not null default clock_timestamp(),
    primary key (user_id, id)
);

create index if not exists tani_pesanan_buyer on public.pesanan (buyer_id, offer_id);
create index if not exists tani_pesanan_seller on public.pesanan (seller_id, offer_id);
create index if not exists tani_pengiriman_mitra on public.pengiriman (mitra_id);
create index if not exists tani_kendala_order on public.kendala (order_id);
create unique index if not exists tani_kendala_open on public.kendala (order_id)
where not deleted and data->>'status' = 'DILAPORKAN';

create or replace function tani_private.touch()
returns trigger language plpgsql set search_path = '' as $$
begin
    new.updated_at := clock_timestamp();
    if tg_table_name <> 'penawaran' then
        if new.version = old.version then
            new.version := gen_random_uuid()::text;
        end if;
    end if;
    return new;
end;
$$;

do $$
declare name text;
begin
    foreach name in array array['profiles', 'penawaran', 'pesanan', 'pengiriman', 'kendala', 'aktivitas'] loop
        execute format('create index if not exists %I on public.%I (updated_at, id)', 'tani_' || name || '_updated', name);
        execute format('alter table public.%I enable row level security', name);
        execute format('revoke all on table public.%I from public, anon, authenticated', name);
        execute format('grant select on table public.%I to authenticated', name);
        execute format('drop trigger if exists tani_touch on public.%I', name);
        execute format('create trigger tani_touch before update on public.%I for each row execute function tani_private.touch()', name);
    end loop;
end;
$$;

create or replace function tani_private.create_profile()
returns trigger language plpgsql security definer set search_path = '' as $$
begin
    insert into public.profiles (id, email, data)
    values (new.id, lower(new.email), jsonb_build_object(
        'id', new.id, 'email', lower(new.email), 'nama',
        left(coalesce(nullif(btrim(new.raw_user_meta_data->>'nama'), ''), split_part(new.email, '@', 1)), 120)
    ))
    on conflict (id) do nothing;
    insert into public.aktivitas (id, actor_id, data)
    select entry.id, new.id, jsonb_build_object('id', entry.id, 'jenis', 'AKUN',
        'judul', 'Akun baru terdaftar', 'detail', p.data->>'nama', 'waktu', 'Hari ini',
        'tanggal', (clock_timestamp() at time zone 'Asia/Jakarta')::date)
    from public.profiles p cross join (select gen_random_uuid()::text as id) entry
    where p.id = new.id;
    return new;
end;
$$;

drop trigger if exists tani_user_created on auth.users;
create trigger tani_user_created after insert on auth.users
for each row when (new.email is not null) execute function tani_private.create_profile();

insert into public.profiles (id, email, data)
select id, lower(email), jsonb_build_object('id', id, 'email', lower(email), 'nama',
    left(coalesce(nullif(btrim(raw_user_meta_data->>'nama'), ''), split_part(email, '@', 1)), 120))
from auth.users where email is not null
on conflict (id) do nothing;

create or replace function public.is_admin()
returns boolean language sql stable security definer set search_path = '' as $$
    select exists (
        select 1 from public.profiles p
        where p.id = auth.uid() and p.role = 'admin' and not p.deleted
            and coalesce((p.data->>'diblokir')::boolean, false) = false
    )
$$;

create or replace function public.tani_order_visible(target text)
returns boolean language sql stable security definer set search_path = '' as $$
    select public.is_admin() or exists (
        select 1 from public.pesanan o
        where o.id = target and (
            auth.uid() in (o.buyer_id, o.seller_id) or exists (
                select 1 from public.pengiriman d
                where d.order_id = o.id and d.mitra_id = auth.uid() and not d.deleted
            )
        )
    )
$$;

create or replace function public.tani_contact_visible(target uuid)
returns boolean language sql stable security definer set search_path = '' as $$
    select exists (
        select 1 from public.pesanan o
        left join public.pengiriman d on d.order_id = o.id and not d.deleted
        where not o.deleted and auth.uid() in (o.buyer_id, o.seller_id, d.mitra_id)
            and target in (o.buyer_id, o.seller_id, d.mitra_id)
    )
$$;

revoke all on function public.is_admin(), public.tani_order_visible(text), public.tani_contact_visible(uuid) from public, anon;
grant execute on function public.is_admin(), public.tani_order_visible(text), public.tani_contact_visible(uuid) to authenticated;

drop policy if exists "Demo harga komoditas" on public.harga_komoditas;
revoke all on public.harga_komoditas from public, anon, authenticated;
grant select on public.harga_komoditas to authenticated;
drop policy if exists tani_price_read on public.harga_komoditas;
create policy tani_price_read on public.harga_komoditas for select to authenticated using (true);

drop policy if exists "Demo penawaran" on public.penawaran;
drop policy if exists tani_offer_read on public.penawaran;
create policy tani_offer_read on public.penawaran for select to authenticated using (owner_id is not null);

drop policy if exists tani_profile_read on public.profiles;
create policy tani_profile_read on public.profiles for select to authenticated
using (id = auth.uid() or public.is_admin());

create or replace view public.tani_profiles_sync with (security_barrier = true) as
select id, version, updated_at, deleted,
    case when id = auth.uid() or public.is_admin() then data
         else (data - array['email','dokumen','verifikasiSebelumBlokir','gpsLat','gpsLng']) || '{"email":""}'::jsonb
    end as data
from public.profiles
where id = auth.uid() or public.is_admin() or public.tani_contact_visible(id);

revoke all on public.tani_profiles_sync from public, anon, authenticated;
grant select on public.tani_profiles_sync to authenticated;

drop policy if exists tani_order_read on public.pesanan;
create policy tani_order_read on public.pesanan for select to authenticated
using (public.tani_order_visible(id));

drop policy if exists tani_delivery_read on public.pengiriman;
create policy tani_delivery_read on public.pengiriman for select to authenticated
using (public.tani_order_visible(order_id));

drop policy if exists tani_case_read on public.kendala;
create policy tani_case_read on public.kendala for select to authenticated
using (public.tani_order_visible(order_id));

drop policy if exists tani_activity_read on public.aktivitas;
create policy tani_activity_read on public.aktivitas for select to authenticated
using (actor_id = auth.uid() or public.is_admin());

drop policy if exists "Demo foto panen baca" on storage.objects;
drop policy if exists "Demo foto panen unggah" on storage.objects;
drop policy if exists "Demo foto panen ubah" on storage.objects;
drop policy if exists "Demo foto panen hapus" on storage.objects;

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values
    ('foto-panen', 'foto-panen', true, 10485760, array['image/jpeg','image/png','image/webp']),
    ('dokumen-tani', 'dokumen-tani', false, 10485760, array['application/pdf','image/jpeg','image/png','image/webp'])
on conflict (id) do update set public = excluded.public, file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

create or replace function public.tani_storage_owner(bucket text, path text)
returns boolean language sql stable security definer set search_path = '' as $$
    select (storage.foldername(path))[1] = auth.uid()::text
        and array_length(storage.foldername(path), 1) = 2
        and ((bucket = 'foto-panen' and (storage.foldername(path))[2] in ('panen','profil','bukti','kendala'))
            or (bucket = 'dokumen-tani' and (storage.foldername(path))[2] = 'dokumen'))
        and exists (select 1 from public.profiles p where p.id = auth.uid() and not p.deleted
            and not coalesce((p.data->>'diblokir')::boolean, false))
$$;

revoke all on function public.tani_storage_owner(text, text) from public, anon;
grant execute on function public.tani_storage_owner(text, text) to authenticated;

drop policy if exists tani_storage_read on storage.objects;
create policy tani_storage_read on storage.objects for select to authenticated
using (public.tani_storage_owner(bucket_id, name) or (bucket_id = 'dokumen-tani' and public.is_admin()));

drop policy if exists tani_storage_insert on storage.objects;
create policy tani_storage_insert on storage.objects for insert to authenticated
with check (public.tani_storage_owner(bucket_id, name));

drop policy if exists tani_storage_update on storage.objects;
create policy tani_storage_update on storage.objects for update to authenticated
using (public.tani_storage_owner(bucket_id, name))
with check (public.tani_storage_owner(bucket_id, name));

do $$
declare name text;
begin
    if not exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
        create publication supabase_realtime;
    end if;
    foreach name in array array['penawaran', 'profiles', 'pesanan', 'pengiriman', 'kendala', 'aktivitas'] loop
        if not exists (select 1 from pg_publication_tables p
            where p.pubname = 'supabase_realtime' and p.schemaname = 'public' and p.tablename = name) then
            execute format('alter publication supabase_realtime add table public.%I', name);
        end if;
    end loop;
end;
$$;

create or replace function tani_private.check_rule(valid boolean, message text)
returns void language plpgsql set search_path = '' as $$
begin
    if valid is not true then
        raise exception using message = 'Tani: ' || message, errcode = '23514';
    end if;
end;
$$;

create or replace function tani_private.verified(p public.profiles)
returns boolean language sql stable set search_path = '' as $$
    select coalesce(p.data->>'verifikasi' = 'DISETUJUI', false)
        and not coalesce((p.data->>'diblokir')::boolean, false) and not p.deleted
$$;

create or replace function tani_private.available_mitra()
returns uuid language sql stable set search_path = '' as $$
    select p.id from public.profiles p
    where p.role = 'logistik' and tani_private.verified(p) and (p.data->>'mitraSiap')::boolean
    order by p.id limit 1
$$;

create or replace function tani_private.photo_valid(url text, folder text, actor uuid)
returns boolean language sql stable set search_path = '' as $$
    select url is null or (
        url ~ '^https?://[^/]+/storage/v1/object/public/foto-panen/'
        and exists (select 1 from storage.objects s where s.bucket_id = 'foto-panen'
            and s.name = split_part(url, '/storage/v1/object/public/foto-panen/', 2)
            and (storage.foldername(s.name))[1] = actor::text
            and (storage.foldername(s.name))[2] = folder)
    )
$$;

create or replace function tani_private.apply_profile(actor public.profiles, change jsonb)
returns void language plpgsql set search_path = '' as $$
declare
    row_id uuid := (change#>>'{row,id}')::uuid;
    patch jsonb := change#>'{row,data}';
    target public.profiles;
    target_role text := lower(patch->>'peran');
    ready uuid;
begin
    select * into target from public.profiles where id = row_id;
    perform tani_private.check_rule(target.id is not null and not target.deleted, 'Profil tidak tersedia.');
    perform tani_private.check_rule(row_id = actor.id or public.is_admin(), 'Profil ini bukan milik akunmu.');
    if public.is_admin() and row_id <> actor.id then
        perform tani_private.check_rule(target.role is distinct from 'admin' and target.version = change->>'expected',
            'Profil sudah berubah. Buka ulang akun sebelum meninjau.');
        perform tani_private.check_rule(patch->>'verifikasi' in ('DISETUJUI','DITOLAK','MENUNGGU','BELUM_LENGKAP'),
            'Status verifikasi tidak valid.');
        target.data := target.data || jsonb_build_object(
            'verifikasi', patch->>'verifikasi', 'diblokir', coalesce((patch->>'diblokir')::boolean, false),
            'verifikasiSebelumBlokir', patch->>'verifikasiSebelumBlokir',
            'mitraSiap', coalesce((patch->>'mitraSiap')::boolean, false));
    else
        perform tani_private.check_rule(not coalesce((change#>>'{row,deleted}')::boolean, false), 'Profil akun aktif tidak dapat dihapus.');
        if target.role is null and target_role is not null then
            perform tani_private.check_rule(target_role in ('penjual','pembeli','logistik'), 'Peran tidak tersedia.');
            target.role := target_role;
        end if;
        perform tani_private.check_rule(target.role is not distinct from target_role or target_role is null,
            'Peran akun sudah ditentukan.');
        if patch->>'fotoProfil' is distinct from target.data->>'fotoProfil' then
            perform tani_private.check_rule(tani_private.photo_valid(patch->>'fotoProfil', 'profil', actor.id), 'Foto profil belum terunggah.');
        end if;
        if patch->'dokumen' is distinct from coalesce(target.data->'dokumen', '[]'::jsonb) then
            perform tani_private.check_rule(not exists (
                select 1 from jsonb_array_elements_text(coalesce(patch->'dokumen', '[]'::jsonb)) as doc(value)
                where not exists (select 1 from storage.objects s
                    where s.bucket_id = 'dokumen-tani' and doc.value = 'dokumen:' || s.name
                        and (storage.foldername(s.name))[1] = actor.id::text)
            ), 'Dokumen verifikasi belum terunggah.');
        end if;
        if coalesce(target.data->>'verifikasi', 'BELUM_LENGKAP') in ('BELUM_LENGKAP', 'DITOLAK')
            and patch->>'verifikasi' = 'MENUNGGU' then
            perform tani_private.check_rule(target.role is not null and length(btrim(patch->>'namaUsaha')) >= 3
                and coalesce(patch->>'noWa', '') ~ '^[0-9]{9,15}$' and length(btrim(patch->>'alamat')) > 0
                and jsonb_array_length(coalesce(patch->'dokumen', '[]'::jsonb)) > 0, 'Lengkapi profil dan dokumen verifikasi.');
            target.data := target.data || '{"verifikasi":"MENUNGGU"}'::jsonb;
        end if;
        target.data := target.data
            || (patch - array['id','email','peran','verifikasi','diblokir','verifikasiSebelumBlokir','mitraSiap'])
            || jsonb_build_object('peran', upper(target.role), 'mitraSiap',
                target.role is not distinct from 'logistik' and tani_private.verified(target)
                    and coalesce((patch->>'mitraSiap')::boolean, false));
    end if;
    target.deleted := coalesce((change#>>'{row,deleted}')::boolean, false);
    update public.profiles set role = target.role, data = target.data,
        version = change#>>'{row,version}', deleted = target.deleted
    where id = target.id;

    update public.penawaran set seller_blocked = coalesce((target.data->>'diblokir')::boolean, false) or target.deleted
    where owner_id = target.id and seller_blocked is distinct from (coalesce((target.data->>'diblokir')::boolean, false) or target.deleted);

    if target.role = 'logistik' then
        if coalesce((target.data->>'diblokir')::boolean, false) or target.deleted then
            ready := tani_private.available_mitra();
            update public.pengiriman set mitra_id = ready, data = data || jsonb_build_object(
                'mitraId', coalesce(ready::text, ''),
                'eta', case when ready is null then 'Mencari mitra'
                    when data->>'status' = 'DALAM_PERJALANAN' then 'Dalam perjalanan' else 'Menunggu jadwal' end)
            where mitra_id = target.id and not deleted
                and data->>'status' in ('MENUNGGU_DIJEMPUT','DALAM_PERJALANAN');
        elsif coalesce((target.data->>'mitraSiap')::boolean, false) and tani_private.verified(target) then
            update public.pengiriman set mitra_id = target.id, data = data || jsonb_build_object(
                'mitraId', target.id, 'eta', case when data->>'status' = 'DALAM_PERJALANAN'
                    then 'Dalam perjalanan' else 'Menunggu jadwal' end)
            where mitra_id is null and not deleted and data->>'status' in ('MENUNGGU_DIJEMPUT','DALAM_PERJALANAN');
        end if;
    end if;
end;
$$;

create or replace function tani_private.apply_offer(actor public.profiles, change jsonb)
returns void language plpgsql set search_path = '' as $$
declare
    source public.penawaran := jsonb_populate_record(null::public.penawaran, change#>'{row,data}');
    old_row public.penawaran;
    removing boolean := coalesce((change#>>'{row,deleted}')::boolean, false);
    sold integer;
    updated_fields jsonb := change->'fields';
    merged jsonb;
begin
    select * into old_row from public.penawaran where id = source.id;
    perform tani_private.check_rule(source.id = change#>>'{row,id}' and not coalesce(old_row.deleted, false)
        and (public.is_admin() or (actor.role = 'penjual' and tani_private.verified(actor)
            and source.penjual_id = actor.id::text and (old_row.id is null or old_row.owner_id = actor.id))),
        'Akun tidak dapat mengubah penawaran ini.');
    if old_row.id is null or removing or updated_fields ?| array['jumlah_awal','stok_tersedia','status','tanggal_panen'] then
        perform tani_private.check_rule(old_row.versi is not distinct from change->>'expected',
            'Stok, jadwal, atau status penawaran sudah berubah. Buka ulang penawaran.');
    elsif old_row.versi is distinct from change->>'expected' then
        select to_jsonb(old_row) || coalesce(jsonb_object_agg(field.key, field.value), '{}'::jsonb)
        into merged
        from jsonb_each(change#>'{row,data}') field
        where updated_fields ? field.key
            and field.key in ('judul','deskripsi','foto_url','lat','lng','nama_penjual','desa_penjual');
        source := jsonb_populate_record(null::public.penawaran, merged);
    end if;
    perform tani_private.check_rule(old_row.id is not null or not removing, 'Penawaran tidak tersedia.');
    if removing then
        perform tani_private.check_rule(not exists (
            select 1 from public.pesanan o where o.offer_id = source.id and not o.deleted
                and o.data->>'status' in ('MENUNGGU','DITERIMA','DIKIRIM')
        ), 'Penawaran masih punya pesanan aktif.');
        update public.penawaran set deleted = true, versi = change#>>'{row,version}' where id = source.id;
        return;
    end if;
    perform tani_private.check_rule(old_row.id is null or (source.penjual_id = old_row.penjual_id
        and source.komoditas_id = old_row.komoditas_id), 'Pemilik dan komoditas penawaran tidak bisa diganti.');
    if source.foto_url is distinct from old_row.foto_url then
        perform tani_private.check_rule(tani_private.photo_valid(source.foto_url, 'panen', actor.id), 'Foto panen belum terunggah.');
    end if;
    sold := coalesce(old_row.jumlah_awal - old_row.stok_tersedia, 0);
    perform tani_private.check_rule(source.jumlah_awal >= sold and length(btrim(source.judul)) > 0,
        'Jumlah penawaran lebih kecil dari jumlah yang sudah terjual atau judul kosong.');
    source.stok_tersedia := source.jumlah_awal - sold;
    if source.status <> 'DITUTUP' then
        source.status := case when source.stok_tersedia = 0 then 'HABIS' else 'AKTIF' end;
    end if;
    insert into public.penawaran (id, penjual_id, owner_id, komoditas_id, judul, deskripsi,
        jumlah_awal, stok_tersedia, tanggal_panen, lat, lng, status, foto_url, nama_penjual, desa_penjual, versi)
    values (source.id, source.penjual_id, source.penjual_id::uuid, source.komoditas_id, source.judul, source.deskripsi,
        source.jumlah_awal, source.stok_tersedia, source.tanggal_panen, source.lat, source.lng, source.status,
        source.foto_url, source.nama_penjual, source.desa_penjual, change#>>'{row,version}')
    on conflict (id) do update set judul = excluded.judul, deskripsi = excluded.deskripsi,
        jumlah_awal = excluded.jumlah_awal, stok_tersedia = excluded.stok_tersedia, tanggal_panen = excluded.tanggal_panen,
        lat = excluded.lat, lng = excluded.lng, status = excluded.status, foto_url = excluded.foto_url,
        nama_penjual = excluded.nama_penjual, desa_penjual = excluded.desa_penjual, versi = excluded.versi;
end;
$$;

create or replace function tani_private.apply_order(actor public.profiles, change jsonb, changes jsonb)
returns void language plpgsql set search_path = '' as $$
declare
    row_id text := change#>>'{row,id}';
    payload jsonb := change#>'{row,data}';
    previous public.pesanan;
    listing public.penawaran;
    delivery public.pengiriman;
    before_status text;
    next_status text := payload->>'status';
    stock jsonb;
    qty integer := (payload->>'jumlah')::integer;
    stock_after integer;
    harvest_failed boolean;
    seller boolean;
    buyer boolean;
    mitra boolean;
begin
    select * into previous from public.pesanan where id = row_id;
    select * into listing from public.penawaran where id = payload->>'offerId';
    perform tani_private.check_rule(listing.owner_id is not null and row_id = payload->>'id'
        and qty > 0 and (payload->>'hargaTawar')::integer > 0,
        'Jumlah, harga, atau penawaran tidak valid.');
    perform tani_private.check_rule(not coalesce(previous.deleted, false)
        and previous.version is not distinct from change->>'expected', 'Pesanan sudah berubah di perangkat lain.');
    if previous.id is null then
        perform tani_private.check_rule(actor.role = 'pembeli' and tani_private.verified(actor)
            and payload->>'pembeliId' = actor.id::text and listing.owner_id <> actor.id
            and not (listing.deleted or listing.seller_blocked) and listing.status = 'AKTIF'
            and listing.stok_tersedia >= qty and next_status = 'MENUNGGU'
            and not coalesce((payload->>'dibayar')::boolean, false) and payload->>'mintaBatal' is null
            and (listing.tanggal_panen is null or (payload->>'tanggalButuh')::date >= listing.tanggal_panen)
            and not coalesce((change#>>'{row,deleted}')::boolean, false),
            'Minat tidak bisa diajukan. Cek tanggal, stok, atau status penawaran.');
        insert into public.pesanan (id, offer_id, buyer_id, seller_id, data, version)
        values (row_id, listing.id, actor.id, listing.owner_id, payload, change#>>'{row,version}')
        on conflict (id) do nothing;
        return;
    end if;

    before_status := previous.data->>'status';
    select * into delivery from public.pengiriman where order_id = row_id and not deleted;
    seller := actor.id = previous.seller_id;
    buyer := actor.id = previous.buyer_id;
    mitra := actor.id = delivery.mitra_id;
    perform tani_private.check_rule(
        payload - array['status','alasan','mintaBatal','batalDitolak','dibayar']
         = previous.data - array['status','alasan','mintaBatal','batalDitolak','dibayar'],
        'Detail pengajuan yang sudah dibuat tidak dapat diganti.');

    if coalesce((change#>>'{row,deleted}')::boolean, false) then
        perform tani_private.check_rule(public.is_admin() and before_status in ('DITOLAK','DIBATALKAN','SELESAI'),
            'Pesanan aktif tidak dapat dihapus.');
        update public.pesanan set deleted = true, version = change#>>'{row,version}' where id = row_id;
        return;
    end if;

    if seller then
        perform tani_private.check_rule(
            (before_status = 'MENUNGGU' and next_status in ('DITERIMA','DITOLAK')
                and not (payload->>'dibayar')::boolean and payload->>'mintaBatal' is null)
            or (before_status = 'DITERIMA' and next_status = 'DIBATALKAN'
                and delivery.data->>'status' = 'MENUNGGU_DIJEMPUT'
                and payload->>'dibayar' = previous.data->>'dibayar' and payload->>'mintaBatal' is null)
            or (before_status = 'DITERIMA' and next_status = 'DITERIMA' and (
                (previous.data->>'dibayar' = 'false' and payload->>'dibayar' = 'true'
                    and previous.data->>'mintaBatal' is null and payload->>'mintaBatal' is null)
                or (previous.data->>'mintaBatal' is not null and payload->>'mintaBatal' is null
                    and payload->>'dibayar' = previous.data->>'dibayar' and payload->>'batalDitolak' = 'true')
            )), 'Penjual tidak dapat mengubah status pesanan ini.');
    elsif buyer then
        perform tani_private.check_rule(
            payload->>'dibayar' = previous.data->>'dibayar' and (
                (before_status = 'MENUNGGU' and next_status = 'DIBATALKAN' and payload->>'mintaBatal' is null)
                or (before_status = 'DITERIMA' and next_status = 'DITERIMA'
                    and previous.data->>'mintaBatal' is null and length(btrim(payload->>'mintaBatal')) > 0
                    and not (previous.data->>'batalDitolak')::boolean
                    and delivery.data->>'status' = 'MENUNGGU_DIJEMPUT')
            ), 'Permintaan batal sudah tidak tersedia.');
    elsif mitra then
        perform tani_private.check_rule(tani_private.verified(actor)
            and ((before_status = 'DITERIMA' and next_status = 'DIKIRIM'
                and delivery.data->>'status' = 'MENUNGGU_DIJEMPUT')
                or (before_status = 'DIKIRIM' and next_status = 'SELESAI'
                    and delivery.data->>'status' = 'DALAM_PERJALANAN'))
            and previous.data->>'dibayar' = 'true' and payload->>'dibayar' = 'true'
            and previous.data->>'mintaBatal' is null and payload->>'mintaBatal' is null,
            'Pengiriman belum bisa mengubah status pesanan.');
    elsif public.is_admin() then
        perform tani_private.check_rule(next_status = 'DIBATALKAN'
            and before_status in ('DITERIMA','DIKIRIM','SELESAI')
            and payload->>'dibayar' = previous.data->>'dibayar' and payload->>'mintaBatal' is null
            and exists (select 1 from public.kendala where order_id = row_id and not deleted and data->>'status' = 'DILAPORKAN'),
            'Pembatalan admin membutuhkan kendala terbuka.');
    else
        perform tani_private.check_rule(false, 'Akun ini bukan pihak dalam pesanan.');
    end if;

    if (before_status = 'MENUNGGU' and next_status = 'DITERIMA') or
       (before_status = 'DITERIMA' and next_status = 'DIBATALKAN') then
        select item into stock from jsonb_array_elements(changes) as batch(item)
        where item#>>'{row,table}' = 'OFFER' and item#>>'{row,id}' = listing.id and item->>'stockFromOrder' = 'true';
        perform tani_private.check_rule(stock is not null and not listing.deleted, 'Stok penawaran sudah berubah.');
        if next_status = 'DITERIMA' then
            perform tani_private.check_rule(not listing.seller_blocked and listing.status = 'AKTIF'
                and listing.stok_tersedia >= qty, 'Stok telah berubah dan tidak cukup untuk menerima tawaran.');
            stock_after := listing.stok_tersedia - qty;
            harvest_failed := false;
        else
            perform tani_private.check_rule(listing.jumlah_awal - listing.stok_tersedia >= qty,
                'Stok penjualan sudah berubah. Pembatalan perlu dicoba lagi.');
            harvest_failed := seller and payload->>'alasan' = 'Gagal panen' and stock->>'harvestFailed' = 'true';
            stock_after := listing.stok_tersedia + case when harvest_failed then 0 else qty end;
        end if;
        update public.penawaran set stok_tersedia = stock_after,
            jumlah_awal = listing.jumlah_awal - case when harvest_failed then qty else 0 end,
            status = case when listing.status = 'DITUTUP' then 'DITUTUP'
                when stock_after = 0 then 'HABIS' else 'AKTIF' end,
            versi = stock#>>'{row,version}' where id = listing.id;
        if next_status = 'DITERIMA' and stock_after = 0 then
            update public.pesanan set data = data || '{"status":"DITOLAK","alasan":"Stok sudah habis."}'::jsonb
            where offer_id = listing.id and id <> row_id and not deleted and data->>'status' = 'MENUNGGU';
        end if;
    end if;

    update public.pesanan set data = payload, version = change#>>'{row,version}' where id = row_id;
end;
$$;

create or replace function tani_private.apply_delivery(actor public.profiles, change jsonb)
returns void language plpgsql set search_path = '' as $$
declare
    row_id text := change#>>'{row,id}';
    payload jsonb := change#>'{row,data}';
    previous public.pengiriman;
    inquiry public.pesanan;
    listing public.penawaran;
    carrier uuid;
    before_status text;
    next_status text := payload->>'status';
    removing boolean := coalesce((change#>>'{row,deleted}')::boolean, false);
begin
    select * into previous from public.pengiriman where id = row_id;
    select * into inquiry from public.pesanan where id = payload->>'interestId' and not deleted;
    perform tani_private.check_rule(inquiry.id is not null and row_id = payload->>'id'
        and not coalesce(previous.deleted, false) and previous.version is not distinct from change->>'expected',
        'Tugas pengiriman sudah berubah di perangkat lain.');
    if previous.id is null then
        select * into listing from public.penawaran where id = inquiry.offer_id;
        perform tani_private.check_rule((actor.id = inquiry.seller_id or public.is_admin())
            and inquiry.data->>'status' = 'DITERIMA' and next_status = 'MENUNGGU_DIJEMPUT'
            and payload->>'fotoJemputUri' is null and payload->>'fotoAntarUri' is null and not removing,
            'Tugas hanya dibuat untuk pesanan yang diterima.');
        carrier := tani_private.available_mitra();
        payload := payload || jsonb_build_object(
            'mitraId', coalesce(carrier::text, ''),
            'eta', case when carrier is null then 'Mencari mitra' else 'Menunggu jadwal' end,
            'tanggalJemput', greatest(listing.tanggal_panen, (clock_timestamp() at time zone 'Asia/Jakarta')::date));
        insert into public.pengiriman (id, order_id, mitra_id, data, version)
        values (row_id, inquiry.id, carrier, payload, change#>>'{row,version}')
        on conflict (id) do nothing;
        return;
    end if;

    perform tani_private.check_rule(previous.order_id = inquiry.id, 'Relasi pengiriman tidak dapat diganti.');
    before_status := previous.data->>'status';
    if removing then
        perform tani_private.check_rule(public.is_admin() and before_status in ('TERKIRIM','DIBATALKAN'),
            'Pengiriman aktif tidak dapat dihapus.');
        update public.pengiriman set deleted = true, version = change#>>'{row,version}' where id = row_id;
        return;
    end if;
    if next_status = 'DIBATALKAN' then
        perform tani_private.check_rule((actor.id = inquiry.seller_id or public.is_admin())
            and inquiry.data->>'status' = 'DIBATALKAN' and before_status <> 'TERKIRIM',
            'Pengiriman ini tidak dapat dibatalkan.');
        payload := previous.data || jsonb_build_object('status', next_status,
            'alasanBatal', payload->>'alasanBatal', 'menungguAntarUlang', false, 'eta', 'Dibatalkan');
    else
        perform tani_private.check_rule(previous.mitra_id = actor.id and tani_private.verified(actor),
            'Hanya mitra yang ditugaskan yang dapat mengubah pengiriman.');
        perform tani_private.check_rule(inquiry.data->>'dibayar' = 'true' and inquiry.data->>'mintaBatal' is null,
            'Tunggu konfirmasi pembayaran atau keputusan pembatalan.');
        if before_status = 'MENUNGGU_DIJEMPUT' then
            perform tani_private.check_rule((previous.data->>'tanggalJemput')::date <= (clock_timestamp() at time zone 'Asia/Jakarta')::date,
                'Jadwal penjemputan belum tiba.');
            perform tani_private.check_rule(
                (next_status = before_status and inquiry.data->>'status' = 'DITERIMA')
                or (next_status = 'DALAM_PERJALANAN' and inquiry.data->>'status' = 'DIKIRIM'
                    and previous.data->>'fotoJemputUri' is not null),
                'Simpan foto bukti jemput dan cek status pesanan.');
        elsif before_status = 'DALAM_PERJALANAN' then
            perform tani_private.check_rule(
                (next_status = before_status and inquiry.data->>'status' = 'DIKIRIM')
                or (next_status = 'TERKIRIM' and inquiry.data->>'status' = 'SELESAI'
                    and previous.data->>'fotoAntarUri' is not null),
                'Simpan foto bukti antar dan cek status pesanan.');
        else
            perform tani_private.check_rule(false, 'Pengiriman tidak aktif.');
        end if;
        if payload->>'fotoJemputUri' is distinct from previous.data->>'fotoJemputUri' then
            perform tani_private.check_rule(before_status = 'MENUNGGU_DIJEMPUT' and next_status = before_status
                and payload->>'fotoJemputUri' is not null
                and tani_private.photo_valid(payload->>'fotoJemputUri', 'bukti', actor.id), 'Foto bukti jemput tidak tersedia.');
        end if;
        if payload->>'fotoAntarUri' is distinct from previous.data->>'fotoAntarUri' then
            perform tani_private.check_rule(before_status = 'DALAM_PERJALANAN' and next_status = before_status
                and tani_private.photo_valid(payload->>'fotoAntarUri', 'bukti', actor.id), 'Foto bukti antar tidak tersedia.');
        end if;
        if payload->>'fotoGagalUri' is distinct from previous.data->>'fotoGagalUri' then
            perform tani_private.check_rule(before_status = 'DALAM_PERJALANAN' and next_status = before_status
                and payload->>'fotoGagalUri' is not null and tani_private.photo_valid(payload->>'fotoGagalUri', 'bukti', actor.id)
                and payload->>'alasanGagal' in ('Pembeli tidak di tempat','Barang ditolak pembeli','Alamat tidak ditemukan'),
                'Bukti dan alasan gagal antar wajib disimpan.');
        end if;
        payload := previous.data || jsonb_build_object(
            'status', next_status, 'eta', payload->>'eta',
            'fotoJemput', (payload->>'fotoJemput')::boolean, 'fotoJemputUri', payload->>'fotoJemputUri',
            'fotoAntar', (payload->>'fotoAntar')::boolean, 'fotoAntarUri', payload->>'fotoAntarUri',
            'fotoGagal', (payload->>'fotoGagal')::boolean, 'fotoGagalUri', payload->>'fotoGagalUri',
            'alasanGagal', payload->>'alasanGagal', 'jumlahLaporan', (payload->>'jumlahLaporan')::integer,
            'menungguAntarUlang', (payload->>'menungguAntarUlang')::boolean,
            'waktuJemput', payload->>'waktuJemput', 'waktuTerkirim', payload->>'waktuTerkirim',
            'tanggalDijemput', payload->>'tanggalDijemput', 'tanggalTerkirim', payload->>'tanggalTerkirim');
    end if;
    update public.pengiriman set data = payload, version = change#>>'{row,version}' where id = row_id;
end;
$$;

create or replace function tani_private.apply_case(actor public.profiles, change jsonb)
returns void language plpgsql set search_path = '' as $$
declare
    row_id text := change#>>'{row,id}';
    payload jsonb := change#>'{row,data}';
    inquiry public.pesanan;
    previous public.kendala;
    removing boolean := coalesce((change#>>'{row,deleted}')::boolean, false);
begin
    select * into inquiry from public.pesanan where id = payload->>'orderId' and not deleted;
    select * into previous from public.kendala where id = row_id;
    perform tani_private.check_rule(inquiry.id is not null and row_id = payload->>'id'
        and not coalesce(previous.deleted, false) and previous.version is not distinct from change->>'expected',
        'Laporan kendala sudah berubah di perangkat lain.');
    if previous.id is null then
        perform tani_private.check_rule(actor.id in (inquiry.buyer_id, inquiry.seller_id)
            and payload->>'pelapor' = upper(actor.role) and inquiry.data->>'status' in ('DIKIRIM','SELESAI')
            and payload->>'status' = 'DILAPORKAN' and not removing
            and payload->>'alasan' in ('Terlambat','Barang rusak','Jumlah kurang','Tidak sesuai foto','Lainnya')
            and tani_private.photo_valid(payload->>'fotoUri', 'kendala', actor.id)
            and (payload->>'alasan' not in ('Barang rusak','Jumlah kurang','Tidak sesuai foto') or payload->>'fotoUri' is not null)
            and (payload->>'alasan' <> 'Lainnya' or length(btrim(payload->>'catatan')) > 0),
            'Kendala hanya dapat dilaporkan oleh pihak pesanan. Lengkapi alasan, catatan, dan foto yang diminta.');
        insert into public.kendala (id, order_id, reporter_id, data, version)
        values (row_id, inquiry.id, actor.id, payload, change#>>'{row,version}')
        on conflict (id) do nothing;
    else
        perform tani_private.check_rule(public.is_admin() and inquiry.id = previous.order_id and (
            (removing and previous.data->>'status' = 'SELESAI') or
            (not removing and previous.data->>'status' = 'DILAPORKAN' and payload->>'status' = 'SELESAI'
                and ((payload->>'keputusan' = 'Batalkan transaksi' and inquiry.data->>'status' = 'DIBATALKAN')
                    or (payload->>'keputusan' = 'Lanjutkan pesanan' and inquiry.data->>'status' in ('DIKIRIM','SELESAI'))))
            ), 'Hanya admin yang bisa memutuskan laporan kendala.');
        update public.kendala set data = previous.data || jsonb_build_object(
            'status', payload->>'status', 'keputusan', payload->>'keputusan'),
            version = change#>>'{row,version}', deleted = removing where id = row_id;
    end if;
end;
$$;

create or replace function public.apply_tani_batch(batch_id uuid, changes jsonb)
returns void language plpgsql security definer set search_path = '' as $$
declare
    actor public.profiles;
    change jsonb;
    inquiry public.pesanan;
    delivery public.pengiriman;
    current_status text;
    expected_delivery text;
    activity_data jsonb;
    activity_id text;
begin
    perform tani_private.check_rule(auth.uid() is not null, 'Silakan masuk lagi.');
    perform pg_advisory_xact_lock(721570);
    if exists (select 1 from tani_private.applied_batches b where b.user_id = auth.uid() and b.id = batch_id) then
        return;
    end if;
    select * into actor from public.profiles where id = auth.uid();
    perform tani_private.check_rule(actor.id is not null and not actor.deleted and not coalesce((actor.data->>'diblokir')::boolean, false),
        'Akun tidak bisa melakukan perubahan. Hubungi admin.');
    perform tani_private.check_rule(jsonb_typeof(changes) = 'array' and jsonb_array_length(changes) between 1 and 1000,
        'Isi perubahan tidak valid.');
    perform tani_private.check_rule(not exists (
        select 1 from jsonb_array_elements(changes) as batch(item)
        group by item#>>'{row,table}', item#>>'{row,id}' having count(*) > 1
    ), 'Entitas yang sama tercantum lebih dari sekali.');

    for change in select item from jsonb_array_elements(changes) as batch(item)
        order by array_position(array['PROFILE','OFFER','ORDER','DELIVERY','CASE','ACTIVITY'], item#>>'{row,table}')
    loop
        perform tani_private.check_rule(
            (change#>>'{row,version}') ~ '^[0-9a-f-]{36}$' and jsonb_typeof(change#>'{row,data}') = 'object',
            'Versi perubahan tidak valid.');
        case change#>>'{row,table}'
            when 'PROFILE' then perform tani_private.apply_profile(actor, change);
            when 'OFFER' then
                if change->>'stockFromOrder' is distinct from 'true' then
                    perform tani_private.apply_offer(actor, change);
                end if;
            when 'ORDER' then
                if change->>'autoRejected' is distinct from 'true' then
                    perform tani_private.apply_order(actor, change, changes);
                end if;
            when 'DELIVERY' then perform tani_private.apply_delivery(actor, change);
            when 'CASE' then perform tani_private.apply_case(actor, change);
            when 'ACTIVITY' then
                activity_id := change#>>'{row,id}';
                activity_data := change#>'{row,data}';
                perform tani_private.check_rule(activity_data->>'id' = activity_id
                    and length(activity_data->>'judul') <= 300
                    and activity_data->>'jenis' in ('AKUN','TRANSAKSI','PENGIRIMAN','PEMBATALAN','KENDALA'),
                    'Format aktivitas tidak valid.');
                insert into public.aktivitas (id, actor_id, data, version, deleted)
                values (activity_id, actor.id, activity_data, change#>>'{row,version}',
                    coalesce((change#>>'{row,deleted}')::boolean, false))
                on conflict (id) do update set data = excluded.data, version = excluded.version, deleted = excluded.deleted
                where aktivitas.actor_id = actor.id or public.is_admin();
                perform tani_private.check_rule(found, 'Aktivitas ini bukan milik akunmu.');
            else perform tani_private.check_rule(false, 'Jenis perubahan tidak tersedia.');
        end case;
    end loop;

    for inquiry in select o.* from public.pesanan o
        where o.id in (select item#>>'{row,id}' from jsonb_array_elements(changes) as batch(item)
            where item#>>'{row,table}' = 'ORDER' and item->>'autoRejected' is distinct from 'true')
    loop
        if inquiry.deleted then continue; end if;
        current_status := inquiry.data->>'status';
        select * into delivery from public.pengiriman where order_id = inquiry.id and not deleted;
        expected_delivery := case current_status
            when 'DITERIMA' then 'MENUNGGU_DIJEMPUT'
            when 'DIKIRIM' then 'DALAM_PERJALANAN'
            when 'SELESAI' then 'TERKIRIM' end;
        if expected_delivery is not null then
            perform tani_private.check_rule(delivery.data->>'status' = expected_delivery,
                'Status pesanan dan pengiriman harus diperbarui bersama.');
        elsif current_status = 'DIBATALKAN' then
            perform tani_private.check_rule(delivery.id is null or delivery.data->>'status' in ('DIBATALKAN','TERKIRIM'),
                'Batalkan tugas pengiriman bersamaan dengan pesanan.');
            if actor.id <> inquiry.buyer_id and actor.id <> inquiry.seller_id and public.is_admin() then
                perform tani_private.check_rule(not exists (
                    select 1 from public.kendala where order_id = inquiry.id and not deleted and data->>'status' = 'DILAPORKAN'
                ), 'Selesaikan kendala bersamaan dengan pembatalan.');
            end if;
        end if;
    end loop;

    insert into tani_private.applied_batches (user_id, id) values (actor.id, batch_id);
end;
$$;

revoke all on function public.apply_tani_batch(uuid, jsonb) from public, anon;
grant execute on function public.apply_tani_batch(uuid, jsonb) to authenticated;

commit;
