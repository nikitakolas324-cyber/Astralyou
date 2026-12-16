-- 1) журнал переводов
create table if not exists public.lg_xfer(
  id bigserial primary key,
  ts timestamptz not null default now(),
  src bigint not null,
  dst bigint not null,
  nano bigint not null check (nano > 0),
  note text not null default '');
create index if not exists lg_xfer_dst_idx on public.lg_xfer(dst, id desc);
create index if not exists lg_xfer_src_idx on public.lg_xfer(src, id desc);
alter table public.lg_xfer enable row level security;

-- 2) lg_visual_set: тот же, но с p_delta (зачисление поверх текущего серверного баланса)
create or replace function public.lg_visual_set(p_device text, p_fp text, p_user bigint, p_data jsonb, p_delta bigint default 0)
returns jsonb language plpgsql security definer set search_path to 'public','extensions','pg_temp' as $$
begin
  if not lg_ok(p_device, p_fp) then return jsonb_build_object('error','license'); end if;
  insert into lg_visual(user_id, data, updated_at)
    values (p_user, coalesce(p_data,'{}'::jsonb), now())
    on conflict (user_id) do update
      set data = coalesce(lg_visual.data,'{}'::jsonb) || coalesce(p_data,'{}'::jsonb),
          updated_at = now();
  if p_delta is not null and p_delta > 0 then
    update lg_visual set
      data = jsonb_set(jsonb_set(coalesce(data,'{}'::jsonb),
                   '{cardBalance}', to_jsonb(least(coalesce((data->>'cardBalance','0'))::bigint + p_delta, 9223372036854775807))),
                   '{cardOn}', 'true'::jsonb),
      updated_at = now()
      where user_id = p_user;
  end if;
  return jsonb_build_object('ok', true);
end; $$;

-- 3) перевод: списать у отправителя, начислить получателю, записать в журнал
create or replace function public.lg_gram_send(p_device text, p_fp text, p_from bigint, p_to bigint, p_nano bigint, p_note text default '')
returns jsonb language plpgsql security definer set search_path to 'public','extensions','pg_temp' as $$
declare s_rec lg_visual%rowtype; t_rec lg_visual%rowtype; bal bigint; tbal bigint;
begin
  if not lg_ok(p_device, p_fp) then return jsonb_build_object('error','license'); end if;
  if p_nano is null or p_nano <= 0 then return jsonb_build_object('error','amount'); end if;
  if p_to is null or p_to = p_from then return jsonb_build_object('error','recipient'); end if;
  select * into s_rec from lg_visual where user_id = p_from for update;
  if s_rec.user_id is null then return jsonb_build_object('error','no_card'); end if;
  if not coalesce((s_rec.data->>'cardOn')::boolean, false) then return jsonb_build_object('error','no_card'); end if;
  bal := coalesce((s_rec.data->>'cardBalance')::bigint, 0);
  if bal < p_nano then return jsonb_build_object('error','insufficient'); end if;
  update lg_visual set
    data = jsonb_set(coalesce(data,'{}'::jsonb), '{cardBalance}', to_jsonb(bal - p_nano)),
    updated_at = now() where user_id = p_from;
  select * into t_rec from lg_visual where user_id = p_to for update;
  if t_rec.user_id is null then
    insert into lg_visual(user_id, data, updated_at)
      values (p_to, jsonb_build_object('cardOn', true, 'cardBalance', p_nano), now());
  else
    tbal := least(coalesce((t_rec.data->>'cardBalance','0'))::bigint + p_nano, 9223372036854775807);
    update lg_visual set
      data = jsonb_set(jsonb_set(coalesce(t_rec.data,'{}'::jsonb),
                   '{cardBalance}', to_jsonb(tbal)), '{cardOn}', 'true'::jsonb),
      updated_at = now() where user_id = p_to;
  end if;
  insert into lg_xfer(src, dst, nano, note) values (p_from, p_to, p_nano, left(coalesce(p_note,''), 120));
  return jsonb_build_object('ok', true, 'balance', bal - p_nano);
end; $$;

-- 4) журнал входящих/исходящих
create or replace function public.lg_gram_log(p_user bigint, p_out bool default false)
returns table(ts text, peer bigint, nano bigint, note text)
language sql stable security definer set search_path to 'public','extensions','pg_temp' as $$
  select to_char(x.ts at time zone 'UTC','YYYY-MM-DD HH24:MI'),
         case when p_out then x.dst else x.src end, x.nano, x.note
  from lg_xfer x
  where (p_out and x.src = p_user) or (not p_out and x.dst = p_user)
  order by x.id desc limit 50;
$$;
