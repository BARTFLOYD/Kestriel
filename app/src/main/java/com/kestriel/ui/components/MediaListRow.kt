package com.kestriel.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.kestriel.ui.theme.spacing

/**
 * Shared list row for library, downloads, vault — title, meta, optional progress/actions.
 */
@Composable
fun MediaListRow(
    title: String,
    meta: String,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    statusLabel: String? = null,
    onClick: (() -> Unit)? = null,
    primaryAction: Pair<String, () -> Unit>? = null,
    secondaryAction: Pair<String, () -> Unit>? = null,
    tertiaryAction: Pair<String, () -> Unit>? = null,
) {
    val space = MaterialTheme.spacing
    val desc = buildString {
        append(title)
        append(", ")
        append(meta)
        statusLabel?.let { append(", ").append(it) }
    }
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = space.minTouch)
            .then(
                if (onClick != null) {
                    Modifier
                        .clickable(onClick = onClick)
                        .semantics {
                            contentDescription = desc
                            role = Role.Button
                        }
                } else {
                    Modifier.semantics { contentDescription = desc }
                },
            )
            .padding(vertical = space.xs),
        verticalArrangement = Arrangement.spacedBy(space.xxs),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            statusLabel?.let {
                Spacer(Modifier.width(space.xs))
                Text(
                    it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        progress?.let { p ->
            LinearProgressIndicator(
                progress = { p.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (primaryAction != null || secondaryAction != null || tertiaryAction != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(space.xxs)) {
                primaryAction?.let { (label, action) ->
                    TextButton(onClick = action) { Text(label) }
                }
                secondaryAction?.let { (label, action) ->
                    TextButton(onClick = action) { Text(label) }
                }
                tertiaryAction?.let { (label, action) ->
                    TextButton(onClick = action) { Text(label) }
                }
            }
        }
    }
}
