create table public.launcher_backups (
  id uuid primary key,
  user_id uuid not null references auth.users(id) on delete cascade default auth.uid(),
  created_at timestamptz not null default now(),
  size_bytes bigint not null check (size_bytes between 1 and 107374182400),
  sha256 text not null check (sha256 ~ '^[a-f0-9]{64}$'),
  parts integer not null check (parts between 1 and 12800),
  check (parts = ceil(size_bytes::numeric / 8388608)::integer),
  provider text not null check (provider in ('supabase','publisher_dropbox')),
  status text not null default 'uploading' check (status in ('uploading','ready'))
);
alter table public.launcher_backups enable row level security;
create policy own_backup_select on public.launcher_backups for select to authenticated using (user_id = (select auth.uid()));
create policy own_backup_insert on public.launcher_backups for insert to authenticated with check (user_id = (select auth.uid()) and status = 'uploading');
create policy own_backup_update on public.launcher_backups for update to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
create policy own_backup_delete on public.launcher_backups for delete to authenticated using (user_id = (select auth.uid()));
create index launcher_backups_user_created on public.launcher_backups(user_id,created_at desc);

-- A small project must not accept unbounded reservations from public clients.
create function public.limit_launcher_backup_reservation() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  perform pg_advisory_xact_lock(715206425);
  if TG_OP = 'UPDATE' and (new.id,new.user_id,new.created_at,new.size_bytes,new.sha256,new.parts,new.provider)
    is distinct from (old.id,old.user_id,old.created_at,old.size_bytes,old.sha256,old.parts,old.provider) then
    raise exception 'Backup metadata is immutable';
  end if;
  if (select count(*) from public.launcher_backups where user_id=new.user_id and id<>new.id) >= 10 then
    raise exception 'Per-user backup quota reached';
  end if;
  if (select coalesce(sum(parts::bigint * 8388608),0) from public.launcher_backups where id <> new.id and provider = new.provider) + new.parts::bigint * 8388608 >
      805306368 then
    raise exception 'Backup storage quota reached' using errcode = 'P0001';
  end if;
  if (select coalesce(sum(parts::bigint * 8388608),0) from public.launcher_backups where user_id = new.user_id and id <> new.id and provider = new.provider) + new.parts::bigint * 8388608 > 268435456 then
    raise exception 'Per-user backup quota reached' using errcode = 'P0001';
  end if;
  return new;
end; $$;
create trigger launcher_backup_quota before insert or update on public.launcher_backups
for each row execute function public.limit_launcher_backup_reservation();
revoke all on function public.limit_launcher_backup_reservation() from public, anon, authenticated;
grant select, insert, update, delete on public.launcher_backups to authenticated;
revoke all on public.launcher_backups from anon;

insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
values ('launcher-backups','launcher-backups',false,8388608,array['application/octet-stream']);
create policy backup_chunk_read on storage.objects for select to authenticated
using (bucket_id='launcher-backups' and (storage.foldername(name))[1]=(select auth.uid())::text);
create policy backup_chunk_insert on storage.objects for insert to authenticated
with check (bucket_id='launcher-backups' and (storage.foldername(name))[1]=(select auth.uid())::text and array_length(storage.foldername(name),1)=2
and exists (select 1 from public.launcher_backups b where b.user_id=(select auth.uid()) and b.id::text=(storage.foldername(name))[2] and b.provider='supabase' and b.status='uploading'
and storage.filename(name) ~ '^[0-9]{1,5}\.part$'
and split_part(storage.filename(name),'.',1)::integer < b.parts
and storage.filename(name)=split_part(storage.filename(name),'.',1)::integer::text||'.part'));
create policy backup_chunk_delete on storage.objects for delete to authenticated
using (bucket_id='launcher-backups' and (storage.foldername(name))[1]=(select auth.uid())::text);
