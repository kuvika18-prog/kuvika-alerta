package ao.kuvika.alerta

object RuntimeConfiguration {
    fun validationMessage(firebaseInitialized: Boolean): String? {
        if (!BuildConfig.SUPABASE_URL.startsWith("https://")) {
            return "Erro de configuração: SUPABASE_URL não está disponível. Instale uma versão Release atualizada."
        }
        if (BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
            return "Erro de configuração: SUPABASE_ANON_KEY não está disponível. Instale uma versão Release atualizada."
        }
        if (!firebaseInitialized) {
            return "Erro de configuração: Firebase não foi inicializado. Verifique a versão instalada."
        }
        return null
    }
}
