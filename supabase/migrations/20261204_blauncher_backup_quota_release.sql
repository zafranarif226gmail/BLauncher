-- Keep metadata reservations until physical objects have actually been removed.
-- The shared lock serializes chunk authorization, reservation changes and release.
create function public.authorize_launcher_backup_chunk(object_name text) returns boolean
language plpgsql security definer set search_path = '' as '
begin
  perform pg_advisory_xact_lock(715206425);
  return exists(select 1 from public.launcher_backups b
    where b.user_id=auth.uid() and b.provider=''supabase'' and b.status=''uploading''
    and object_name like b.user_id::text||''/''||b.id::text||''/%''
    and substring(object_name from length(b.user_id::text||''/''||b.id::text||''/'')+1)
      = any(select generate_series(0,b.parts-1)::text||''.part''));
end;';
revoke all on function public.authorize_launcher_backup_chunk(text) from public, anon;
grant execute on function public.authorize_launcher_backup_chunk(text) to authenticated;
alter policy backup_chunk_insert on storage.objects with check
  (bucket_id='launcher-backups' and public.authorize_launcher_backup_chunk(name));
revoke delete on public.launcher_backups from authenticated;
create function public.release_launcher_backup(backup_id uuid) returns void
language plpgsql security definer set search_path = '' as '
begin
  perform pg_advisory_xact_lock(715206425);
  if exists(select 1 from storage.objects where bucket_id=''launcher-backups''
    and name like auth.uid()::text||''/''||backup_id::text||''/%'') then
    raise exception ''Delete stored parts before releasing quota'';
  end if;
  delete from public.launcher_backups where id=backup_id and user_id=auth.uid() and provider=''supabase'';
end;';
revoke all on function public.release_launcher_backup(uuid) from public, anon;
grant execute on function public.release_launcher_backup(uuid) to authenticated;
-- Publisher Dropbox reservations require publisher-assisted cleanup; clients cannot
-- drop reservations while a remote upload could still be running.
