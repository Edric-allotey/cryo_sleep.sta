package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DocReview
import com.example.data.local.DocReviewStatus
import com.example.data.local.RepoFile
import com.example.ui.DocAuditUiState
import com.example.ui.components.SlateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateCanvas
import com.example.ui.theme.StatusAlert
import com.example.ui.theme.StatusAlertContainer
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCautionContainer
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeContainer

@Composable
fun DocsReviewScreen(
    repoFiles: List<RepoFile>,
    docReviews: Map<String, DocReview>,
    docAuditState: DocAuditUiState,
    onSaveDocReview: (String, DocReviewStatus, String) -> Unit,
    onAuditDoc: (RepoFile) -> Unit,
    onClearAudit: () -> Unit,
    onShareReviewSummary: () -> Unit,
    onExportZip: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val docs = remember(repoFiles) { repoFiles.filter { it.isDoc } }
    var selectedDocIdx by remember { mutableIntStateOf(0) }
    var showRawMarkdown by remember { mutableStateOf(false) }

    val safeIdx = selectedDocIdx.coerceIn(0, (docs.size - 1).coerceAtLeast(0))
    val currentDoc = docs.getOrNull(safeIdx)
    val currentReview = currentDoc?.let { docReviews[it.path] }
    var noteDraft by remember(currentDoc?.path) { mutableStateOf(currentReview?.note.orEmpty()) }

    LaunchedEffect(currentReview?.note) {
        if (currentReview != null && noteDraft.isEmpty() && currentReview.note.isNotEmpty()) {
            noteDraft = currentReview.note
        }
    }

    val approvedCount = docs.count { docReviews[it.path]?.status == DocReviewStatus.APPROVED }
    val flaggedCount = docs.count { docReviews[it.path]?.status == DocReviewStatus.NEEDS_CHANGES }
    val progress = if (docs.isNotEmpty()) approvedCount.toFloat() / docs.size else 0f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Repo Doc Review",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Read every spec, mark whether each doc is OK, and add notes before exporting.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Readiness Progress Card
        item {
            SlateCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$approvedCount of ${docs.size} Docs Approved",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (flaggedCount > 0) "$flaggedCount flagged for changes" else "Review each tab below to approve",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (flaggedCount > 0) StatusCaution else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = onShareReviewSummary, modifier = Modifier.testTag("share_review_summary_button")) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share review summary")
                        }
                        IconButton(onClick = onExportZip, modifier = Modifier.testTag("docs_export_zip_button")) {
                            Icon(Icons.Rounded.FolderZip, contentDescription = "Export repo ZIP", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (approvedCount == docs.size && docs.isNotEmpty()) StatusSafe else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }

        // Doc Selector Tabs
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                docs.forEachIndexed { idx, doc ->
                    val status = docReviews[doc.path]?.status ?: DocReviewStatus.PENDING
                    val iconTint = when (status) {
                        DocReviewStatus.APPROVED -> StatusSafe
                        DocReviewStatus.NEEDS_CHANGES -> StatusCaution
                        DocReviewStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    FilterChip(
                        selected = idx == safeIdx,
                        onClick = { selectedDocIdx = idx },
                        label = { Text(doc.title, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = {
                            Icon(
                                imageVector = when (status) {
                                    DocReviewStatus.APPROVED -> Icons.Rounded.CheckCircle
                                    DocReviewStatus.NEEDS_CHANGES -> Icons.Rounded.EditNote
                                    DocReviewStatus.PENDING -> Icons.Rounded.Description
                                },
                                contentDescription = status.label,
                                tint = if (idx == safeIdx) MaterialTheme.colorScheme.primary else iconTint,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("doc_tab_${doc.path.replace('/', '_').replace('.', '_')}")
                    )
                }
            }
        }

        if (currentDoc != null) {
            val status = currentReview?.status ?: DocReviewStatus.PENDING
            // Document Reader Card
            item {
                val (statusColor, statusBg) = when (status) {
                    DocReviewStatus.APPROVED -> StatusSafe to StatusSafeContainer
                    DocReviewStatus.NEEDS_CHANGES -> StatusCaution to StatusCautionContainer
                    DocReviewStatus.PENDING -> MaterialTheme.colorScheme.secondary to MaterialTheme.colorScheme.surfaceVariant
                }
                SlateCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentDoc.path,
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(currentDoc.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(label = status.label.uppercase(), color = statusColor, containerColor = statusBg, showDot = false)
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showRawMarkdown = !showRawMarkdown },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (showRawMarkdown) "Formatted View" else "Raw Markdown")
                        }
                        Row {
                            IconButton(onClick = {
                                copyToClipboard(context, currentDoc.title, currentDoc.content)
                                onShowMessage("Copied ${currentDoc.title}")
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy document")
                            }
                            OutlinedButton(
                                onClick = { onAuditDoc(currentDoc) },
                                enabled = docAuditState !is DocAuditUiState.Streaming,
                                modifier = Modifier.height(48.dp).testTag("ai_audit_doc_button"),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                            ) {
                                if (docAuditState is DocAuditUiState.Streaming && docAuditState.docKey == currentDoc.path) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("AI Audit")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    if (showRawMarkdown) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = SlateCanvas,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = currentDoc.content,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 16.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    } else {
                        FormattedMarkdownContent(currentDoc.content)
                    }
                }
            }

            // AI Document Audit Output (if triggered for this doc)
            val showAuditForDoc = when (docAuditState) {
                is DocAuditUiState.Streaming -> docAuditState.docKey == currentDoc.path
                is DocAuditUiState.Success -> docAuditState.docKey == currentDoc.path
                is DocAuditUiState.Error -> docAuditState.docKey == currentDoc.path
                DocAuditUiState.Idle -> false
            }
            if (showAuditForDoc) {
                item {
                    when (docAuditState) {
                        is DocAuditUiState.Streaming -> SlateCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
                            Text("AI Technical Audit (Streaming...)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(docAuditState.text.ifBlank { "Checking Windows APIs, Modern Standby caveats & safety gaps..." }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                        is DocAuditUiState.Success -> SlateCard(borderColor = StatusSafe.copy(alpha = 0.5f)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("AI Technical Audit", style = MaterialTheme.typography.titleSmall, color = StatusSafe)
                                TextButton(onClick = onClearAudit) { Text("Dismiss") }
                            }
                            FormattedMarkdownContent(docAuditState.text)
                        }
                        is DocAuditUiState.Error -> SlateCard(containerColor = StatusAlertContainer.copy(alpha = 0.5f), borderColor = StatusAlert.copy(alpha = 0.5f)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StatusAlert, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(docAuditState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        DocAuditUiState.Idle -> Unit
                    }
                }
            }

            // Approval & Notes Card
            item {
                SlateCard {
                    Text("Your Verdict on ${currentDoc.title}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        label = { Text("Review note or requested change (optional)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("doc_review_note_input")
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onSaveDocReview(currentDoc.path, DocReviewStatus.APPROVED, noteDraft) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("doc_approve_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusSafe,
                                contentColor = SlateCanvas
                            )
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Doc OK")
                        }
                        OutlinedButton(
                            onClick = { onSaveDocReview(currentDoc.path, DocReviewStatus.NEEDS_CHANGES, noteDraft) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("doc_flag_button"),
                            border = BorderStroke(1.dp, StatusCaution)
                        ) {
                            Icon(Icons.Rounded.EditNote, contentDescription = null, tint = StatusCaution, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Needs Changes", color = StatusCaution)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun FormattedMarkdownContent(markdown: String) {
    val lines = remember(markdown) { markdown.lines() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        var inCode = false
        val codeBuf = StringBuilder()

        val flushCode = @Composable {
            if (codeBuf.isNotEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = SlateCanvas,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(10.dp)) {
                        Text(
                            text = codeBuf.toString().trimEnd(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                codeBuf.clear()
            }
        }

        for (raw in lines) {
            val trimmed = raw.trim()
            if (trimmed.startsWith("```")) {
                if (inCode) {
                    flushCode()
                    inCode = false
                } else {
                    inCode = true
                }
                continue
            }
            if (inCode) {
                codeBuf.appendLine(raw)
                continue
            }
            if (trimmed.isEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                continue
            }
            when {
                trimmed.startsWith("# ") -> Text(
                    text = trimmed.removePrefix("# ").replace("**", ""),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                trimmed.startsWith("## ") -> Text(
                    text = trimmed.removePrefix("## ").replace("**", ""),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp)
                )
                trimmed.startsWith("### ") -> Text(
                    text = trimmed.removePrefix("### ").replace("**", ""),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                trimmed.startsWith("> ") -> Surface(
                    color = CyanContainer.copy(alpha = 0.28f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = trimmed.removePrefix("> ").replace("**", "").replace("`", ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                trimmed.startsWith("|") -> Text(
                    text = trimmed.replace("|", " · ").trim(' ', '·'),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> Row(modifier = Modifier.fillMaxWidth()) {
                    Text("•  ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = trimmed.drop(2).replace("**", "").replace("`", ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                else -> Text(
                    text = trimmed.replace("**", "").replace("`", ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (inCode) flushCode()
    }
}
