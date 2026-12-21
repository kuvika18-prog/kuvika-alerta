package ao.kuvika.alerta

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import android.os.Build
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val Navy = Color(0xFF0F172A)
private val Emerald = Color(0xFF10B981)
private val Canvas = Color(0xFFF8FAFC)

class MainActivity : ComponentActivity() {
    private var resumeTick by mutableIntStateOf(0)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val startupConfigurationError = RuntimeConfiguration.validationMessage(FirebaseBootstrap.initialize(this))
        KuvikaNotificationChannels.ensure(this)
        setContent { KuvikaAlertScreen(resumeTick, startupConfigurationError) }
    }
    override fun onResume() {
        super.onResume()
        resumeTick++
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 7001)
    }
}

@Composable
private fun KuvikaAlertScreen(resumeTick: Int, startupConfigurationError: String?) {
    val context = LocalContext.current
    val secure = remember { SecureSession(context) }
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loggedIn by remember { mutableStateOf(secure.accessToken() != null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf(startupConfigurationError.orEmpty()) }
    var showPermissionHelp by remember { mutableStateOf(false) }
    val listenerEnabled = remember(resumeTick) {
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        enabled.split(":").any { raw ->
            runCatching { ComponentName.unflattenFromString(raw) }
                .getOrNull()?.let { it.packageName == context.packageName && it.className == BankNotificationListener::class.java.name } == true
        }
    }
    val dailyCount = remember(resumeTick) { AlertStats.today(context) }

    MaterialTheme(colorScheme = lightColorScheme(primary = Navy, secondary = Emerald, background = Canvas)) {
        Surface(Modifier.fillMaxSize(), color = Canvas) {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
                Text("Kuvika Alerta", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Navy)
                Text("Alertas de recebimentos Multicaixa Express", color = Color.DarkGray)
                Spacer(Modifier.height(28.dp))
                if (!loggedIn) {
                    OutlinedTextField(email, { email = it }, label = { Text("E-mail da empresa") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(password, { password = it }, label = { Text("Palavra-passe") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            busy = true; message = ""
                            scope.launch {
                                runCatching { SupabaseAuth().signIn(email.trim(), password) }
                                    .onSuccess {
                                        secure.save(it)
                                        loggedIn = true
                                        password = ""
                                        AlertSyncWorker.enqueue(context)
                                        FcmDeviceCoordinator.registerAfterLogin(context)
                                    }
                                    .onFailure { message = it.message ?: "Falha no login." }
                                busy = false
                            }
                        },
                        enabled = startupConfigurationError == null && !busy && email.isNotBlank() && password.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Navy)
                    ) { Text(if (busy) "A entrar..." else "Entrar com a conta Kuvika") }
                } else {
                    LaunchedEffect(resumeTick) {
                        AlertSyncWorker.enqueue(context)
                        FcmDeviceCoordinator.registerAfterLogin(context)
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (listenerEnabled) "Escuta Ativa • Protegido" else "Escuta ainda não activada",
                                fontWeight = FontWeight.Bold,
                                color = if (listenerEnabled) Emerald else Navy
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                if (listenerEnabled) {
                                    "A leitura está autorizada. O MULTICAIXA Express não aparece nesta lista porque é a app de origem."
                                } else {
                                    "O MULTICAIXA Express não precisa aparecer na lista. Active o item Kuvika Alerta."
                                },
                                color = Color.DarkGray,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(10.dp))
                            Text("Alertas bancários recebidos hoje", color = Color.DarkGray)
                            Text(dailyCount.toString(), style = MaterialTheme.typography.headlineLarge, color = Navy, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(18.dp))
                            Button(
                                onClick = {
                                    showPermissionHelp = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald)
                            ) { Text(if (listenerEnabled) "Verificar acesso de leitura" else "Ativar leitura de notificações", color = Navy) }
                            if (!listenerEnabled) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Na lista seguinte, ative somente «Kuvika Alerta». Não procure nem ative Meta IR, Google, Android ou outras apps.",
                                    color = Color(0xFF92400E), style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(onClick = { secure.clear(); loggedIn = false }, modifier = Modifier.fillMaxWidth()) {
                        Text("Terminar sessão")
                    }
                }
                if (message.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(message, color = Color(0xFFB91C1C))
                }
                if (showPermissionHelp) {
                    AlertDialog(
                        onDismissRequest = { showPermissionHelp = false },
                        title = { Text("Ativar a leitura correta") },
                        text = {
                            Text(
                                "Existem duas autorizações diferentes:\n\n" +
                                "1. Notificações: permite que o Kuvika mostre alertas.\n" +
                                "2. Acesso às notificações: permite que o Kuvika leia, somente no dispositivo, as notificações autorizadas.\n\n" +
                                "Ao abrir a segunda tela, o MULTICAIXA Express não aparecerá. Isso é normal: ele é a app de origem. Ative apenas «Kuvika Alerta» e volte a esta tela. O estado deverá mudar para «Escuta Ativa».\n\n" +
                                "Se aparecer «definição restrita», abra as informações da app, use o menu ⋮, permita a definição restrita e depois repita o acesso."
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showPermissionHelp = false
                                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)))
                            }) { Text("Abrir informações da app") }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                showPermissionHelp = false
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            }) { Text("Abrir acesso de leitura") }
                        }
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text("Os alertas são enviados por HTTPS. O Kuvika Alerta não confirma liquidação bancária.", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
