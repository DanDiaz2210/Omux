package com.omarchylauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.omarchylauncher.model.LauncherAppItem
import com.omarchylauncher.ui.theme.LocalOmarchyPalette
import kotlinx.coroutines.delay

@Composable
fun FrictionDialog(
    app: LauncherAppItem,
    seconds: Int,
    onDismiss: () -> Unit,
    onConfirmLaunch: () -> Unit
) {
    val palette = LocalOmarchyPalette.current
    val totalSeconds = seconds.coerceAtLeast(1)
    var remaining by remember(app.stableKey, totalSeconds) { mutableIntStateOf(totalSeconds) }

    LaunchedEffect(app.stableKey, totalSeconds) {
        remaining = totalSeconds
        while (remaining > 0) {
            delay(1_000L)
            remaining -= 1
        }
    }

    val progress = 1f - (remaining.toFloat() / totalSeconds.toFloat())

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(20.dp)
        ) {
            Text(
                text = "PAUSA SELECTIVA",
                style = MaterialTheme.typography.labelMedium,
                color = palette.frictionAccent
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "¿Abrir ${app.label}?",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (remaining > 0) {
                    "Respira un momento · espera ${remaining}s"
                } else {
                    "Listo. Tú decides si continuar."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textMuted
            )

            Spacer(modifier = Modifier.height(16.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = palette.frictionAccent,
                trackColor = palette.surfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = palette.textPrimary
                    )
                ) {
                    Text(
                        text = "Cancelar",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Button(
                    onClick = onConfirmLaunch,
                    enabled = remaining == 0,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.frictionAccent,
                        contentColor = palette.background,
                        disabledContainerColor = palette.surfaceVariant,
                        disabledContentColor = palette.textMuted
                    )
                ) {
                    Text(
                        text = if (remaining > 0) "${remaining}s" else "Abrir",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
