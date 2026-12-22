package com.noinstause.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.noinstause.R
import com.noinstause.service.AccessibilityToggle
import com.noinstause.service.WatcherService

private const val INSTAGRAM = "com.instagram.android"

private data class Rule(val icon: ImageVector, val title: String, val detail: String)

private val rules = listOf(
    Rule(Icons.Rounded.Home, "Home só com stories", "O feed fica coberto e não rola"),
    Rule(Icons.Rounded.Search, "Sem Reels e Explorar", "Os dois botões somem da barra"),
    Rule(Icons.AutoMirrored.Rounded.Send, "Reels só pelas mensagens", "Você assiste o reel que te enviaram, e só ele"),
)

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    var status by remember { mutableStateOf(Status.read(context)) }
    LifecycleResumeEffect(Unit) {
        status = Status.read(context)
        if (status.autoMode) WatcherService.start(context)
        onPauseOrDispose { }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Header()
            when {
                status.autoMode -> ActiveCard(context, auto = true)
                status.serviceOn -> {
                    ActiveCard(context, auto = false)
                    AutoModeCard(context, status, title = "Apps de banco bloqueados?")
                }
                else -> AutoModeCard(context, status, title = "Falta ativar")
            }
            Text(
                "O que muda no Instagram",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            )
            RulesCard()
        }
    }
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        // O desenho do ícone adaptativo tem margem de segurança: ampliado e cortado pelo quadrado
        Box(
            Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(colorResource(R.color.ic_launcher_background)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                modifier = Modifier.requiredSize(100.dp),
            )
        }
        Column {
            Text("NoInstaUse", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(
                "Instagram sem rolagem infinita",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ActiveCard(context: Context, auto: Boolean) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(ActiveGreen))
                Text("Ativo", style = MaterialTheme.typography.labelLarge, color = ActiveGreen)
            }
            Text(
                "Seu Instagram está protegido",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            if (auto) {
                Text(
                    "A acessibilidade só liga com o Instagram aberto, então apps de banco abrem normalmente.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            context.packageManager.getLaunchIntentForPackage(INSTAGRAM)?.let { launch ->
                Button(onClick = { context.startActivity(launch) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Abrir Instagram")
                }
            }
        }
    }
}

@Composable
private fun AutoModeCard(context: Context, status: Status, title: String) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onErrorContainer)
            Text(
                "Apps de banco recusam abrir com a acessibilidade do NoInstaUse ligada. No modo automático ela " +
                    "só liga com o Instagram na frente.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Step(1, "Permita o acesso ao uso, para o app saber quando o Instagram abre", done = status.usageAccess)
            if (!status.usageAccess) {
                Button(
                    onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Abrir acesso ao uso")
                }
            }
            Step(2, "Com o celular no computador, rode uma vez:", done = status.canWrite)
            if (!status.canWrite) {
                val clipboard = LocalClipboardManager.current
                Text(
                    GRANT_COMMAND,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                TextButton(onClick = { clipboard.setText(AnnotatedString(GRANT_COMMAND)) }) {
                    Text("Copiar comando")
                }
            }
        }
    }
}

@Composable
private fun Step(number: Int, text: String, done: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onErrorContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (done) "✓" else "$number", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.errorContainer)
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
    }
}

@Composable
private fun RulesCard() {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        rules.forEachIndexed { i, rule ->
            if (i > 0) HorizontalDivider(Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(rule.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(rule.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(rule.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private const val GRANT_COMMAND = "adb shell pm grant com.noinstause android.permission.WRITE_SECURE_SETTINGS"

private data class Status(val serviceOn: Boolean, val usageAccess: Boolean, val canWrite: Boolean) {
    val autoMode get() = usageAccess && canWrite

    companion object {
        fun read(context: Context) = Status(
            serviceOn = AccessibilityToggle.isEnabled(context),
            usageAccess = AccessibilityToggle.hasUsageAccess(context),
            canWrite = AccessibilityToggle.canWriteSettings(context),
        )
    }
}
