package com.vm.fileexplorer.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.vm.fileexplorer.R
import com.vm.fileexplorer.core.ui.theme.LocalVmColorTokens
import com.vm.fileexplorer.core.ui.theme.VmDimens
import com.vm.fileexplorer.data.local.ThemePreferencesDataStore

@Composable
fun AppLockScreen(
    expectedPinHash: String,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalVmColorTokens.current
    var entered by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    fun submitDigit(digit: String) {
        if (entered.length >= 4) return
        showError = false
        val next = entered + digit
        entered = next
        if (next.length == 4) {
            if (ThemePreferencesDataStore.hashPin(next) == expectedPinHash) {
                onUnlocked()
            } else {
                showError = true
                entered = ""
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = colors.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(VmDimens.space6),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(VmDimens.space12 * 1.5f)
                    .clip(CircleShape)
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(VmDimens.space8)
                )
            }
            Spacer(modifier = Modifier.height(VmDimens.space4))
            Text(
                text = stringResource(R.string.applock_unlock_title),
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(VmDimens.space1))
            Text(
                text = stringResource(R.string.applock_unlock_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(VmDimens.space5))

            Row(horizontalArrangement = Arrangement.spacedBy(VmDimens.space4)) {
                repeat(4) { idx ->
                    val filled = idx < entered.length
                    Box(
                        modifier = Modifier
                            .size(VmDimens.space4)
                            .clip(CircleShape)
                            .background(if (filled) colors.primary else colors.surface)
                            .border(
                                width = VmDimens.borderWidth,
                                color = if (showError) colors.error else colors.outline,
                                shape = CircleShape
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(VmDimens.space2))
            if (showError) {
                Text(
                    text = stringResource(R.string.applock_wrong_pin),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.error
                )
            } else {
                Spacer(modifier = Modifier.height(VmDimens.space4))
            }

            Spacer(modifier = Modifier.height(VmDimens.space4))
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9")
            )
            Column(verticalArrangement = Arrangement.spacedBy(VmDimens.space3)) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(VmDimens.space4)) {
                        row.forEach { d ->
                            PinDigitButton(digit = d) { submitDigit(d) }
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(VmDimens.space4),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            entered = ""
                            showError = false
                        },
                        modifier = Modifier.size(VmDimens.space12 * 1.4f)
                    ) {
                        Text("C", style = MaterialTheme.typography.titleMedium)
                    }
                    PinDigitButton(digit = "0") { submitDigit("0") }
                    FilledTonalButton(
                        onClick = {
                            if (entered.isNotEmpty()) {
                                entered = entered.dropLast(1)
                                showError = false
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier.size(VmDimens.space12 * 1.4f)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
private fun PinDigitButton(digit: String, onClick: () -> Unit) {
    val colors = LocalVmColorTokens.current
    FilledTonalButton(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = colors.surfaceVariant,
            contentColor = colors.textPrimary
        ),
        modifier = Modifier.size(VmDimens.space12 * 1.4f)
    ) {
        Text(text = digit, style = MaterialTheme.typography.titleLarge)
    }
}
