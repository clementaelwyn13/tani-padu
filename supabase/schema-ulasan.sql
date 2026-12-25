begin;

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
        payload - array['status','alasan','mintaBatal','batalDitolak','dibayar','ulasan']
         = previous.data - array['status','alasan','mintaBatal','batalDitolak','dibayar','ulasan'],
        'Detail pengajuan yang sudah dibuat tidak dapat diganti.');

    if coalesce((change#>>'{row,deleted}')::boolean, false) then
        perform tani_private.check_rule(public.is_admin() and before_status in ('DITOLAK','DIBATALKAN','SELESAI'),
            'Pesanan aktif tidak dapat dihapus.');
        update public.pesanan set deleted = true, version = change#>>'{row,version}' where id = row_id;
        return;
    end if;

    if coalesce(payload->'ulasan', 'null'::jsonb) is distinct from coalesce(previous.data->'ulasan', 'null'::jsonb) then
        perform tani_private.check_rule(buyer and before_status = 'SELESAI' and next_status = 'SELESAI'
            and coalesce(previous.data->'ulasan', 'null'::jsonb) = 'null'::jsonb
            and payload - array['ulasan'] = previous.data - array['ulasan']
            and jsonb_typeof(payload#>'{ulasan,bintangPenjual}') = 'number'
            and (payload#>>'{ulasan,bintangPenjual}')::integer between 1 and 5
            and (coalesce(jsonb_typeof(payload#>'{ulasan,bintangMitra}'), 'null') = 'null'
                or (payload#>>'{ulasan,bintangMitra}')::integer between 1 and 5)
            and length(coalesce(payload#>>'{ulasan,komentar}', '')) <= 500,
            'Ulasan hanya bisa dikirim sekali oleh pembeli setelah barang sampai.');
        update public.pesanan set data = payload, version = change#>>'{row,version}' where id = row_id;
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
        if coalesce(payload->'posisiLat', previous.data->'posisiLat', 'null'::jsonb) is distinct from coalesce(previous.data->'posisiLat', 'null'::jsonb)
            or coalesce(payload->'posisiLng', previous.data->'posisiLng', 'null'::jsonb) is distinct from coalesce(previous.data->'posisiLng', 'null'::jsonb) then
            perform tani_private.check_rule(before_status = 'DALAM_PERJALANAN' and next_status = before_status
                and jsonb_typeof(payload->'posisiLat') = 'number' and jsonb_typeof(payload->'posisiLng') = 'number'
                and (payload->>'posisiLat')::double precision between -11 and 6
                and (payload->>'posisiLng')::double precision between 95 and 141,
                'Posisi mitra tidak valid.');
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
            'tanggalDijemput', payload->>'tanggalDijemput', 'tanggalTerkirim', payload->>'tanggalTerkirim',
            'posisiLat', coalesce(payload->'posisiLat', previous.data->'posisiLat'),
            'posisiLng', coalesce(payload->'posisiLng', previous.data->'posisiLng'),
            'posisiWaktu', coalesce(payload->'posisiWaktu', previous.data->'posisiWaktu'));
    end if;
    update public.pengiriman set data = payload, version = change#>>'{row,version}' where id = row_id;
end;
$$;

create or replace view public.tani_rating as
select user_id, round(avg(bintang)::numeric, 1)::double precision as rata, count(*)::integer as jumlah
from (
    select o.seller_id as user_id, (o.data#>>'{ulasan,bintangPenjual}')::integer as bintang
    from public.pesanan o
    where not o.deleted and jsonb_typeof(o.data#>'{ulasan,bintangPenjual}') = 'number'
    union all
    select d.mitra_id, (o.data#>>'{ulasan,bintangMitra}')::integer
    from public.pesanan o
    join public.pengiriman d on d.order_id = o.id and not d.deleted
    where not o.deleted and d.mitra_id is not null and jsonb_typeof(o.data#>'{ulasan,bintangMitra}') = 'number'
) as nilai
group by user_id;

revoke all on public.tani_rating from public, anon, authenticated;
grant select on public.tani_rating to authenticated;

create or replace function public.tani_hapus_akun()
returns void language plpgsql security definer set search_path = '' as $$
declare
    me public.profiles;
begin
    select * into me from public.profiles where id = auth.uid();
    perform tani_private.check_rule(me.id is not null and not me.deleted, 'Akun tidak ditemukan.');
    perform tani_private.check_rule(me.role is distinct from 'admin', 'Akun admin tidak bisa dihapus dari aplikasi.');
    perform tani_private.check_rule(not exists (
        select 1 from public.pesanan o
        where not o.deleted and me.id in (o.buyer_id, o.seller_id)
            and o.data->>'status' in ('MENUNGGU','DITERIMA','DIKIRIM')
    ), 'Masih ada pesanan yang berjalan. Selesaikan atau batalkan dulu.');
    perform tani_private.check_rule(not exists (
        select 1 from public.pengiriman d
        where not d.deleted and d.mitra_id = me.id
            and d.data->>'status' in ('MENUNGGU_DIJEMPUT','DALAM_PERJALANAN')
    ), 'Masih ada tugas pengiriman yang berjalan. Selesaikan dulu.');
    update public.penawaran set status = 'DITUTUP', seller_blocked = true where owner_id = me.id;
    update public.profiles set deleted = true, data = data || '{"mitraSiap":false}'::jsonb,
        version = gen_random_uuid()::text where id = me.id;
    update auth.users set banned_until = '2999-12-31 00:00:00+00' where id = me.id;
end;
$$;

revoke all on function public.tani_hapus_akun() from public, anon;
grant execute on function public.tani_hapus_akun() to authenticated;

commit;
