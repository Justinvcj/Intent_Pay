package com.intentpay.ui.rules

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.intentpay.data.repository.RuleSaveResult
import com.intentpay.data.rules.MerchantRuleItem
import com.intentpay.data.rules.MerchantRuleLogic
import com.intentpay.data.rules.RuleFilter
import com.intentpay.domain.models.CategoryCatalog
import com.intentpay.ui.components.AppTextField
import com.intentpay.ui.components.GroupedCard
import com.intentpay.ui.components.ListDivider
import com.intentpay.ui.components.LocalCategoryCatalog
import com.intentpay.ui.components.PrimaryButton
import com.intentpay.ui.components.displayMerchant
import kotlinx.coroutines.launch

/** The dialog currently open: editing a rule, or adding one. */
private sealed interface Editing {
    data class Rule(val item: MerchantRuleItem) : Editing
    data object New : Editing
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MerchantRulesScreen(
    viewModel: MerchantRulesViewModel,
    onBack: () -> Unit
) {
    val rules by viewModel.rules.collectAsState()
    val catalog = LocalCategoryCatalog.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(RuleFilter.ALL) }
    var editing by remember { mutableStateOf<Editing?>(null) }
    var deleting by remember { mutableStateOf<MerchantRuleItem?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Merchant rules", style = MaterialTheme.typography.titleMedium) },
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
        val all = rules
        val visible = if (all == null) emptyList() else MerchantRuleLogic.filter(all, query, filter)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 16.dp)
        ) {
            item {
                Text(
                    "The app files a payment by remembering its merchant. Review what it learned, correct it, " +
                        "or teach it something new.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                Spacer(Modifier.size(16.dp))
                PrimaryButton(text = "Add rule", onClick = { editing = Editing.New })
                Spacer(Modifier.size(16.dp))
                AppTextField(value = query, onValueChange = { query = it }, label = "Search merchants")
                Spacer(Modifier.size(12.dp))
                FilterRow(selected = filter, onSelect = { filter = it })
                Spacer(Modifier.size(16.dp))
            }

            when {
                all == null -> Unit
                all.isEmpty() -> item {
                    EmptyNote(
                        "No merchants learned yet",
                        "Categorise a payment and the app remembers its merchant, or add a rule yourself."
                    )
                }
                visible.isEmpty() -> item { EmptyNote("No merchants match", "Try a different search or filter.") }
                else -> item {
                    GroupedCard {
                        visible.forEachIndexed { index, item ->
                            RuleRow(item = item, catalog = catalog, onClick = { editing = Editing.Rule(item) })
                            if (index != visible.lastIndex) ListDivider()
                        }
                    }
                }
            }
        }
    }

    editing?.let { state ->
        RuleEditorDialog(
            editing = state,
            catalog = catalog,
            onDismiss = { editing = null },
            onSave = { name, categoryKey, applyToPast ->
                val result = when (state) {
                    is Editing.Rule -> viewModel.change(state.item.pattern, categoryKey, applyToPast)
                    Editing.New -> viewModel.add(name, categoryKey, applyToPast)
                }
                if (result is RuleSaveResult.Saved) {
                    scope.launch {
                        snackbar.showSnackbar(
                            when (result.updatedPayments) {
                                0 -> "Rule saved"
                                1 -> "Rule saved. 1 past payment updated"
                                else -> "Rule saved. ${result.updatedPayments} past payments updated"
                            }
                        )
                    }
                }
                result
            },
            onSaved = { editing = null },
            onDelete = (state as? Editing.Rule)?.let { rule ->
                {
                    editing = null
                    deleting = rule.item
                }
            }
        )
    }

    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Forget ${displayMerchant(item.displayName)}?") },
            text = {
                Text(
                    "Past payments keep their category. The next payment from this merchant is guessed again " +
                        "from the built-in hints, or left in Pending review."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(item.pattern)
                    deleting = null
                    scope.launch { snackbar.showSnackbar("Rule forgotten") }
                }) { Text("Forget", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterRow(selected: RuleFilter, onSelect: (RuleFilter) -> Unit) {
    val options = listOf(
        RuleFilter.ALL to "All",
        RuleFilter.TAUGHT to "Taught by you",
        RuleFilter.GUESSED to "Guessed"
    )
    // Wraps onto a second line at large text sizes instead of squeezing a chip into a column.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                onClick = { onSelect(value) },
                label = { Text(label) },
                shape = RoundedCornerShape(12.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                border = null
            )
        }
    }
}

@Composable
private fun EmptyNote(title: String, body: String) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.size(4.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RuleRow(item: MerchantRuleItem, catalog: CategoryCatalog, onClick: () -> Unit) {
    val stacked = LocalDensity.current.fontScale > 1.3f
    val categoryColor = Color(catalog.color(item.categoryKey))
    val usage = (if (item.taughtByUser) "Taught by you" else "Guessed by the app") +
        " · used ${item.timesUsed} ${if (item.timesUsed == 1) "time" else "times"}"

    @Composable
    fun CategoryTag() {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(categoryColor)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                catalog.label(item.categoryKey),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                displayMerchant(item.displayName),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                usage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (stacked) {
                Spacer(Modifier.size(4.dp))
                CategoryTag()
            }
        }
        if (!stacked) {
            Spacer(Modifier.width(12.dp))
            CategoryTag()
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleEditorDialog(
    editing: Editing,
    catalog: CategoryCatalog,
    onDismiss: () -> Unit,
    onSave: suspend (name: String, categoryKey: String, applyToPast: Boolean) -> RuleSaveResult,
    onSaved: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val existing = (editing as? Editing.Rule)?.item
    var name by remember { mutableStateOf("") }
    var categoryKey by remember { mutableStateOf(existing?.categoryKey.orEmpty()) }
    var applyToPast by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val canSave = categoryKey.isNotEmpty() && (existing != null || name.isNotBlank())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing != null) displayMerchant(existing.displayName) else "Add rule") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (existing != null) {
                    Text(
                        (if (existing.taughtByUser) "Taught by you" else "Guessed by the app") +
                            " · used ${existing.timesUsed} ${if (existing.timesUsed == 1) "time" else "times"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    AppTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            error = null
                        },
                        label = "Merchant name",
                        isError = error != null,
                        supportingText = error ?: "As it appears in your messages, for example Zomato"
                    )
                }

                Text(
                    "Category",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    catalog.selectable.forEach { item ->
                        FilterChip(
                            selected = categoryKey == item.key,
                            onClick = {
                                categoryKey = item.key
                                error = null
                            },
                            label = { Text(item.displayName) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            border = null
                        )
                    }
                }

                if (existing == null || existing.paymentCount > 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when {
                                existing == null -> "Also update matching past payments"
                                existing.paymentCount == 1 -> "Also update 1 past payment"
                                else -> "Also update ${existing.paymentCount} past payments"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        Switch(checked = applyToPast, onCheckedChange = { applyToPast = it })
                    }
                }

                if (existing == null && error != null && categoryKey.isEmpty()) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    scope.launch {
                        when (val result = onSave(name, categoryKey, applyToPast && (existing == null || existing.paymentCount > 0))) {
                            is RuleSaveResult.Saved -> onSaved()
                            is RuleSaveResult.Invalid -> error = result.message
                        }
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Forget", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
