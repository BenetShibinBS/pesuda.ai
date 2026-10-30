-- Only usage counters are stored. Audio and transcript content are never written here.
create table if not exists public.flowtype_usage (
    user_id uuid primary key references auth.users(id) on delete cascade,
    minute_started timestamptz not null default now(),
    minute_requests integer not null default 0,
    usage_day date not null default ((now() at time zone 'utc')::date),
    day_requests integer not null default 0
);
alter table public.flowtype_usage enable row level security;
revoke all on public.flowtype_usage from anon, authenticated;
create or replace function public.flowtype_claim_quota() returns boolean
language plpgsql security definer set search_path = '' as $$
declare
    caller uuid := auth.uid();
    counters public.flowtype_usage%rowtype;
    today date := (now() at time zone 'utc')::date;
begin
    if caller is null then return false; end if;
    insert into public.flowtype_usage(user_id) values(caller) on conflict(user_id) do nothing;
    select * into counters from public.flowtype_usage where user_id = caller for update;
    if counters.minute_started <= now() - interval '1 minute' then
        counters.minute_started := now(); counters.minute_requests := 0;
    end if;
    if counters.usage_day <> today then counters.usage_day := today; counters.day_requests := 0; end if;
    if counters.minute_requests >= 12 or counters.day_requests >= 250 then return false; end if;
    update public.flowtype_usage set minute_started=counters.minute_started,
        minute_requests=counters.minute_requests+1, usage_day=counters.usage_day,
        day_requests=counters.day_requests+1 where user_id=caller;
    return true;
end;
$$;
revoke all on function public.flowtype_claim_quota() from public, anon;
grant execute on function public.flowtype_claim_quota() to authenticated;
