package com.cardsmanager.app.ui.form

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cardsmanager.app.scan.CardTextSuggestions
import com.cardsmanager.app.scan.TextCandidate
import com.cardsmanager.app.ui.components.WalletDialog
import com.cardsmanager.app.ui.theme.LocalWalletColors
import com.cardsmanager.app.ui.theme.WalletSpacing

@Composable
fun OcrReviewDialog(
    lines: List<String>,
    suggestions: CardTextSuggestions,
    onUseNumber: (String) -> Unit,
    onUseExpiry: (String) -> Unit,
    onUseName: (String) -> Unit,
    onDismiss: () -> Unit
) {
    WalletDialog(
        title = "识别结果",
        message = "点选候选值填入卡片，已有内容不会被自动覆盖。",
        confirmText = "完成",
        onConfirm = onDismiss,
        onDismiss = onDismiss,
        content = {
            CandidateSection(
                title = "卡号",
                candidates = suggestions.cardNumbers,
                testTagPrefix = "ocr_number",
                onSelect = onUseNumber
            )
            CandidateSection(
                title = "有效期",
                candidates = suggestions.expiries,
                testTagPrefix = "ocr_expiry",
                onSelect = onUseExpiry
            )
            CandidateSection(
                title = "名称",
                candidates = suggestions.names,
                testTagPrefix = "ocr_name",
                onSelect = onUseName
            )
            if (lines.isNotEmpty()) {
                Text(
                    "识别到的文字",
                    color = LocalWalletColors.current.textSecondary,
                    style = MaterialTheme.typography.labelMedium
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    lines.take(10).forEach { line ->
                        Text(
                            text = line,
                            color = LocalWalletColors.current.textTertiary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2
                        )
                    }
                }
            } else if (suggestions.isEmpty) {
                Text(
                    "未识别到可用的卡号、有效期或名称。",
                    color = LocalWalletColors.current.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    )
}

@Composable
private fun CandidateSection(
    title: String,
    candidates: List<TextCandidate>,
    testTagPrefix: String,
    onSelect: (String) -> Unit
) {
    if (candidates.isEmpty()) return
    val colors = LocalWalletColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            color = colors.textSecondary,
            style = MaterialTheme.typography.labelMedium
        )
        candidates.forEachIndexed { index, candidate ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .background(colors.accentSoft, RoundedCornerShape(10.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "使用$title ${candidate.value}",
                        onClick = { onSelect(candidate.value) }
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .testTag("${testTagPrefix}_$index")
                    .semantics {
                        contentDescription = "使用$title ${candidate.value}"
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        candidate.value,
                        color = colors.accent,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        "使用",
                        color = colors.accent,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
