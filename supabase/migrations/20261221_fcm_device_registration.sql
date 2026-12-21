-- Kuvika Alerta v3: additive FCM registration support.
-- Review and apply in Supabase only after confirming the existing schema and RLS.

alter table public.kuvika_devices
  add column if not exists fcm_token text,
  add column if not exists platform text,
  add column if not exists last_fcm_token_at timestamptz;

create unique index if not exists kuvika_devices_fcm_token_uidx
  on public.kuvika_devices (fcm_token)
  where fcm_token is not null;

-- The authenticated user may update only their own device rows through existing RLS.
-- Keep service-side authorization authoritative; do not rely on client-supplied company_id.
comment on column public.kuvika_devices.fcm_token is
  'Public FCM registration token; revoke by setting null or is_active false.';
comment on column public.kuvika_devices.platform is
  'Client platform identifier, currently android.';
comment on column public.kuvika_devices.last_fcm_token_at is
  'Last successful FCM token registration time.';
