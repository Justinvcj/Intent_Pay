package com.intentpay.ui.categories

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.intentpay.data.local.CustomCategoryEntity
import com.intentpay.domain.models.Category
import com.intentpay.domain.models.CategoryColors
import com.intentpay.domain.models.CategoryNameRules
import com.intentpay.ui.components.AppTextField
import com.intentpay.ui.components.GroupedCard
import com.intentpay.ui.components.ListDivider
import com.intentpay.ui.components.PrimaryButton
import com.intentpay.ui.components.SectionLabel
import kotlinx.coroutines.launch

private data class EditorState(val id: Long?, val name: String, val colorHex: Long)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    viewModel: CategoriesViewModel,
    onBack: () -> Unit
) {
    val custom by viewModel.custom.collectAsState()
    var editor by remember { mutableStateOf<EditorState?>(null) }
    var deleting by remember { mutableStateOf<CustomCategoryEntity?>(null) }
    var deletingCount by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Categories", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text(
                "Add your own categories for spending that does not fit the built-in ones. " +
                    "They appear wherever you choose a category.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Column {
                SectionLabel("Your categories")
                if (custom.isEmpty()) {
                    Text(
                        "No custom categories yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                } else {
                    GroupedCard {
                        custom.forEachIndexed { index, item ->
                            CategoryRow(
                                name = item.name,
                                colorHex = item.colorHex,
                                onClick = { editor = EditorState(item.id, item.name, item.colorHex) }
                            )
                            if (index != custom.lastIndex) ListDivider(startInset = 44.dp)
                        }
                    }
                }
            }

            PrimaryButton(
                text = "Add category",
                onClick = { editor = EditorState(null, "", CategoryColors.swatches.first()) }
            )

            Column {
                SectionLabel("Built in")
                GroupedCard {
                    val builtIn = Category.values().filter { it != Category.UNCATEGORIZED }
                    builtIn.forEachIndexed { index, item ->
                        CategoryRow(name = item.displayName, colorHex = item.colorHex, onClick = null)
                        if (index != builtIn.lastIndex) ListDivider(startInset = 44.dp)
                    }
                }
            }
        }
    }

    editor?.let { state ->
        CategoryEditorDialog(
            initial = state,
            onDismiss = { editor = null },
            onSave = { name, color -> viewModel.save(state.id, name, color) },
            onSaved = { editor = null },
            onDelete = state.id?.let { id ->
                {
                    val target = custom.firstOrNull { it.id == id }
                    editor = null
                    if (target != null) {
                        scope.launch {
                            deletingCount = viewModel.paymentCount(id)
                            deleting = target
                        }
                    }
                }
            }
        )
    }

    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${target.name}?") },
            text = {
                Text(
                    if (deletingCount > 0) {
                        "$deletingCount ${if (deletingCount == 1) "payment moves" else "payments move"} back to " +
                            "Pending review, and merchants you taught this category are forgotten."
                    } else {
                        "No payments use it."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(target.id)
                    deleting = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun CategoryRow(name: String, colorHex: Long, onClick: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(Color(colorHex))
        )
        Spacer(Modifier.width(16.dp))
        Text(
            name,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (onClick != null) {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryEditorDialog(
    initial: EditorState,
    onDismiss: () -> Unit,
    onSave: suspend (name: String, colorHex: Long) -> String?,
    onSaved: () -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(initial.name) }
    var color by remember { mutableStateOf(initial.colorHex) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == null) "New category" else "Edit category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                AppTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = "Name",
                    isError = error != null,
                    supportingText = error ?: "Up to ${CategoryNameRules.MAX_LENGTH} characters"
                )
                Text(
                    "Colour",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CategoryColors.swatches.forEachIndexed { index, swatch ->
                        val selected = swatch == color
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(swatch))
                                .then(
                                    if (selected) {
                                        Modifier.androidBorder(MaterialTheme.colorScheme.onSurface)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { color = swatch }
                                .semantics {
                                    contentDescription = "Colour ${index + 1}"
                                    this.selected = selected
                                }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    val message = onSave(name, color)
                    if (message == null) onSaved() else error = message
                }
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

/** A 2 dp ring around a selected swatch. */
private fun Modifier.androidBorder(color: Color): Modifier =
    this.then(Modifier.border(BorderStroke(2.dp, color), CircleShape))
