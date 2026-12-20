# Kuvika Alerta

Aplicativo Android nativo para captura autorizada de alertas de recebimentos do Multicaixa Express e envio seguro para o backend Kuvika.

- Package: `ao.kuvika.alerta`
- Versão: `2.0.0` (`versionCode 3`)
- Branch desta implementação: `feat/kuvika-alerta-android`
- Kotlin + Jetpack Compose + Material 3
- Supabase Auth por e-mail/palavra-passe
- Sessão protegida com Android Keystore/EncryptedSharedPreferences
- NotificationListenerService com allowlist configurável
- Fila local persistente com WorkManager, conectividade obrigatória, retry e backoff
- Identificador de notificação enviado apenas como SHA-256
- HTTPS obrigatório; nenhum texto integral da notificação é persistido ou transmitido

## Segurança

O aplicativo mostra e cumpre o princípio: **Modo Somente Leitura — nunca solicitamos PINs ou senhas bancárias.**

A aplicação não lê SMS, contactos ou acessibilidade, não automatiza apps bancárias, não faz transferências e não guarda credenciais bancárias. O alerta recebido não é prova de liquidação; a conciliação continua independente no backend.

A allowlist padrão contém apenas o package oficialmente verificado para o Multicaixa Express: `com.sibsint.mcxwallet`. Outros bancos permanecem desactivados até confirmação independente do package oficial.

## Estado desta versão

Implementado:

- login real no endpoint Supabase Auth configurado;
- armazenamento protegido da sessão;
- acesso especial ao NotificationListenerService;
- filtragem local por package e palavras-chave de recebimento;
- extracção mínima de valor/moeda textual, quando reconhecida;
- fila persistente de eventos estruturados, deduplicada por hash;
- sincronização HTTPS com WorkManager e retry;
- permissões Android de rede e notificações;
- Gradle Wrapper e workflow de CI para APK.

### Mudança da versão 2

As instruções de ativação foram separadas em duas autorizações: notificações que o Kuvika pode mostrar e acesso especial de leitura que o Android concede ao `NotificationListenerService`. Na tela **Acesso às notificações**, deve ser ativado somente **Kuvika Alerta — leitura autorizada de notificações**. O MULTICAIXA Express não aparece nessa tela porque é a aplicação de origem das notificações, não um leitor de notificações.

Ainda depende de configuração externa e não deve ser chamado de operacional até ser verificado no ambiente Kuvika:

- o endpoint `/api/webhooks/bank-alert` precisa validar JWT, dispositivo, empresa, modo e autorização no servidor;
- pareamento seguro de dispositivo, decisões de comprovativos, Realtime, FCM, resumo diário e Edge Functions ainda não fazem parte deste branch;
- `google-services.json` e credenciais server-side do Firebase não foram fornecidos;
- a chave oficial de assinatura fica apenas nos GitHub Actions Secrets e não é acessível pelo código do aplicativo.

## Configuração do CI

Variáveis públicas:

- `SUPABASE_URL`
- `SUPABASE_ANON_KEY`
- `KUVIKA_BANK_WEBHOOK_URL`
- `KUVIKA_ALLOWED_BANK_PACKAGES`

Secrets de assinatura:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Nunca faça commit do keystore, `google-services.json`, service-role key ou passwords.

## Build

Com JDK 17 instalado:

```bash
./gradlew clean
./gradlew test
./gradlew lint
./gradlew assembleDebug
```

O APK de debug ficará em `app/build/outputs/apk/debug/app-debug.apk`. O workflow `.github/workflows/build-apk.yml` produz um artefacto no GitHub Actions. Um APK release só deve ser publicado quando os quatro segredos de assinatura estiverem configurados.

## Instalação no telefone

1. Baixe o artefacto `app-debug.apk` do GitHub Actions ou o APK release assinado.
2. Transfira-o para o telefone Android e instale-o; o Android pode pedir autorização para instalar de fonte desconhecida.
3. Abra o Kuvika Alerta e autentique-se com a conta existente da Kuvika.
4. Em **Acesso às notificações**, active somente o item **Kuvika Alerta**; não active Meta IR, Google, Android ou outras aplicações.
5. Se o Android mostrar “definições restritas”, abra as informações da aplicação, use o menu de três pontos e permita a definição restrita, se essa opção existir.
6. Volte ao Kuvika Alerta. O estado deve mudar para **Escuta Ativa**. Se continuar inativo, abra novamente o botão de diagnóstico e confirme que o interruptor do Kuvika Alerta está ligado.
7. Mantenha as notificações autorizadas. As regras de bateria do fabricante podem atrasar sincronizações; o aplicativo não força a remoção dessas optimizações.

A versão deste branch não altera a branch `main`.
