# Kuvika Alerta

Aplicativo Android oficial para alertas de recebimentos Multicaixa Express.

- Package: `ao.kuvika.alerta`
- Kotlin + Jetpack Compose
- Supabase Auth (email/password)
- Token guardado com AndroidX Security Crypto
- NotificationListenerService com allowlist estrita
- HTTPS para o backend Kuvika

## Segurança e limites actuais

1. O listener processa apenas notificações cujo pacote esteja na allowlist compilada. Por omissão, apenas `com.sibsint.mcxwallet` está activo; não foram inventados package IDs de apps bancárias. Antes de activar outros bancos, confirmar os IDs oficiais.
2. Não existe permissão de leitura de SMS. Notificações da app genérica de mensagens são ignoradas, para não recolher mensagens pessoais nem códigos 2FA.
3. O conteúdo bruto da notificação não é persistido. Apenas os campos estruturados mínimos são enviados por HTTPS e descartados da memória após o envio.
4. O backend deve validar o JWT Supabase, associar o dispositivo à empresa autenticada, aplicar idempotência e nunca confiar no timestamp do dispositivo como prova de crédito bancário.
5. O alerta não é prova de liquidação. A conciliação do extrato continua independente.

## Configuração

Definir no GitHub Actions:
- Repository variable `SUPABASE_URL`
- Repository variable `SUPABASE_ANON_KEY`
- Repository variable `KUVIKA_BANK_WEBHOOK_URL` (URL HTTPS completa do endpoint `/api/webhooks/bank-alert`)
- Repository variable `KUVIKA_ALLOWED_BANK_PACKAGES` (lista separada por vírgulas; apenas IDs oficiais verificados)
- Secrets de assinatura: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`

Nunca colocar chaves privadas ou service-role keys no código Android. A anon key é pública e as políticas RLS/API devem proteger os dados.

## Build

O workflow `.github/workflows/build-apk.yml` compila em cada push. O APK assinado é anexado ao GitHub Actions como artefacto. Tags `v*` também publicam GitHub Release com `kuvika-alerta.apk`.

## Android

O package ID oficial publicado pela EMIS SA no Google Play é `com.sibsint.mcxwallet`. O listener só aceita este package ID por omissão. Abrir Settings > Apps > Special app access > Notification access e activar Kuvika Alerta. Em Android 13+ uma instalação lateral pode exigir que o utilizador abra App info > menu ⋮ > Allow restricted settings; esta autorização é sempre manual e controlada pelo Android. O aplicativo nunca tenta contornar o bloqueio. O Android controla a ligação do NotificationListenerService; não é necessário declarar um foreground service adicional para este listener.
