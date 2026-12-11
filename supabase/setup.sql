-- Telegyou: бакет для бейджей + права.
-- Выполнить в Supabase: SQL Editor -> New query.
-- ПЕРЕД запуском замените OWNER_UUID_HERE на UUID вашего пользователя
-- (Authentication -> Users -> колонка "User UID").

insert into storage.buckets (id, name, public)
values ('telegyou', 'telegyou', true)
on conflict (id) do update set public = true;

-- Читать файлы может кто угодно (их скачивают все пользователи мода)
drop policy if exists "telegyou public read" on storage.objects;
create policy "telegyou public read" on storage.objects
  for select to public
  using (bucket_id = 'telegyou');

-- Писать, обновлять и удалять может только аккаунт владельца
drop policy if exists "telegyou owner insert" on storage.objects;
create policy "telegyou owner insert" on storage.objects
  for insert to authenticated
  with check (bucket_id = 'telegyou' and auth.uid() = 'OWNER_UUID_HERE'::uuid);

drop policy if exists "telegyou owner update" on storage.objects;
create policy "telegyou owner update" on storage.objects
  for update to authenticated
  using (bucket_id = 'telegyou' and auth.uid() = 'OWNER_UUID_HERE'::uuid)
  with check (bucket_id = 'telegyou' and auth.uid() = 'OWNER_UUID_HERE'::uuid);

drop policy if exists "telegyou owner delete" on storage.objects;
create policy "telegyou owner delete" on storage.objects
  for delete to authenticated
  using (bucket_id = 'telegyou' and auth.uid() = 'OWNER_UUID_HERE'::uuid);
