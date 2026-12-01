package com.intentpay.ui.settings

import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Category
import android.app.TimePickerDialog
import com.intentpay.IntentPayApplication
import androidx.compose.material.icons.rounded.Alarm
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import com.intentpay.ui.components.GroupedCard
import com.intentpay.ui.components.PrimaryButton
import com.intentpay.ui.components.ScreenTitle
import com.intentpay.ui.components.SectionLabel
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalDensity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.services.sheets.v4.SheetsScopes
import com.intentpay.utils.PermissionHelper
import com.intentpay.utils.rememberPermissionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenCategories: () -> Unit = {},
    onOpenMerchantRules: () -> Unit = {}
) {
    val budget by viewModel.budget.collectAsState()
    val customCategoryCount by viewModel.customCategoryCount.collectAsState()
    val merchantRuleCount by viewModel.merchantRuleCount.collectAsState()

    var monthlyInput by remember { mutableStateOf("") }
    var dailyInput by remember { mutableStateOf("") }
    var reflectionInput by remember { mutableStateOf("") }
    var sheetIdInput by remember { mutableStateOf("") }

    val context = LocalContext.current
    val reminderHour = budget?.endOfDayReminderHour ?: 21
    val reminderMinute = budget?.endOfDayReminderMinute ?: 0
    var signedInEmail by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val account = GoogleSignIn.getLastSignedInAccount(context)
        signedInEmail = account?.email
    }

    val signInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(com.google.android.gms.common.api.ApiException::class.java)
            signedInEmail = account?.email
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    val scope = rememberCoroutineScope()

    val permissionState = rememberPermissionState()
    val smsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissionState.refresh() }

    var pendingExportFormat by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        uri?.let {
            pendingExportFormat?.let { format ->
                scope.launch {
                    try {
                        val exportData = viewModel.generateExportData(format)
                        withContext(Dispatchers.IO) {
                            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                                outputStream.write(exportData.toByteArray())
                            }
                        }
                        Toast.makeText(context, "Export saved", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        e.printStackTrace()
                        Toast.makeText(context, "Export failed", Toast.LENGTH_SHORT).show()
                    }
                    pendingExportFormat = null
                }
            }
        }
    }

    LaunchedEffect(budget) {
        budget?.let {
            monthlyInput = plain(it.monthlyBudget)
            dailyInput = plain(it.dailyLimit)
            reflectionInput = plain(it.reflectionThreshold)
            sheetIdInput = it.googleDriveFolderId ?: ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        ScreenTitle("Settings")

            SettingsGroup(title = "Budget limits") {
                SettingsTextFieldRow(
                    icon = Icons.Rounded.Payments,
                    label = "Monthly budget (₹)",
                    value = monthlyInput,
                    onValueChange = { monthlyInput = it },
                    keyboardType = KeyboardType.Number
                )
                SettingsDivider()
                SettingsTextFieldRow(
                    icon = Icons.Rounded.Today,
                    label = "Daily soft limit (₹)",
                    value = dailyInput,
                    onValueChange = { dailyInput = it },
                    keyboardType = KeyboardType.Number
                )
                SettingsDivider()
                SettingsTextFieldRow(
                    icon = Icons.Rounded.Psychology,
                    label = "Reflection threshold (₹)",
                    value = reflectionInput,
                    onValueChange = { reflectionInput = it },
                    keyboardType = KeyboardType.Number
                )
                SettingsDivider()
                SettingsSwitchRow(
                    icon = Icons.Rounded.NotificationsActive,
                    label = "Budget alerts",
                    description = "At 50%, 80% and 100% of the monthly budget, and when the daily limit is reached",
                    checked = budget?.budgetAlertsEnabled ?: true,
                    onCheckedChange = viewModel::setBudgetAlerts
                )
            }

            SettingsGroup(title = "Categories") {
                SettingsRow(
                    icon = Icons.Rounded.Category,
                    label = "Custom categories",
                    value = if (customCategoryCount == 0) "None" else customCategoryCount.toString(),
                    trailing = { SettingsChevron() },
                    onClick = onOpenCategories
                )
                SettingsDivider()
                SettingsRow(
                    icon = Icons.Rounded.Rule,
                    label = "Merchant rules",
                    value = if (merchantRuleCount == 0) "None" else merchantRuleCount.toString(),
                    trailing = { SettingsChevron() },
                    onClick = onOpenMerchantRules
                )
            }

            SettingsGroup(title = "Detection") {
                SettingsRow(
                    icon = Icons.Rounded.Sms,
                    label = "SMS access",
                    value = if (permissionState.sms) "On" else "Off",
                    trailing = { SettingsChevron() },
                    onClick = { smsLauncher.launch(PermissionHelper.runtimePermissions()) }
                )
                SettingsDivider()
                SettingsRow(
                    icon = Icons.Rounded.Notifications,
                    label = "Notification access",
                    value = if (permissionState.notificationListener) "On" else "Off",
                    trailing = { SettingsChevron() },
                    onClick = { context.startActivity(PermissionHelper.notificationListenerIntent()) }
                )
                SettingsDivider()
                SettingsRow(
                    icon = Icons.Rounded.AccessibilityNew,
                    label = "Accessibility",
                    value = if (permissionState.accessibility) "On" else "Off",
                    trailing = { SettingsChevron() },
                    onClick = { context.startActivity(PermissionHelper.accessibilityIntent()) }
                )
            }

            SettingsGroup(title = "Reminders") {
                SettingsRow(
                    icon = Icons.Rounded.Alarm,
                    label = "Daily reminder",
                    value = formatReminderTime(reminderHour, reminderMinute),
                    trailing = { SettingsChevron() },
                    onClick = {
                        TimePickerDialog(
                            context,
                            { _, hour, minute ->
                                viewModel.updateReminderTime(hour, minute)
                                (context.applicationContext as IntentPayApplication).rescheduleReminder(hour, minute)
                            },
                            reminderHour,
                            reminderMinute,
                            false
                        ).show()
                    }
                )
            }

            SettingsGroup(title = "Google Sheets sync") {
                SettingsTextFieldRow(
                    icon = Icons.Rounded.Folder,
                    label = "Spreadsheet ID",
                    placeholder = "Not set",
                    value = sheetIdInput,
                    onValueChange = { sheetIdInput = it }
                )
                SettingsDivider()
                if (signedInEmail != null) {
                    SettingsRow(
                        icon = Icons.Rounded.AccountCircle,
                        label = "Signed in",
                        value = signedInEmail
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Rounded.Logout,
                        label = "Sign out",
                        onClick = {
                            GoogleSignIn.getClient(context, GoogleSignInOptions.DEFAULT_SIGN_IN)
                                .signOut()
                                .addOnCompleteListener { signedInEmail = null }
                        }
                    )
                } else {
                    SettingsRow(
                        icon = Icons.Rounded.Login,
                        label = "Sign in with Google",
                        trailing = { SettingsChevron() },
                        onClick = {
                            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                                .requestEmail()
                                .requestScopes(Scope(SheetsScopes.SPREADSHEETS))
                                .build()
                            val client = GoogleSignIn.getClient(context, gso)
                            signInLauncher.launch(client.signInIntent)
                        }
                    )
                }
            }

            SettingsGroup(title = "Data export") {
                SettingsRow(
                    icon = Icons.Rounded.TableChart,
                    label = "Export to CSV",
                    trailing = { SettingsChevron() },
                    onClick = {
                        pendingExportFormat = "csv"
                        exportLauncher.launch("intent_pay_export.csv")
                    }
                )
                SettingsDivider()
                SettingsRow(
                    icon = Icons.Rounded.DataObject,
                    label = "Export to JSON",
                    trailing = { SettingsChevron() },
                    onClick = {
                        pendingExportFormat = "json"
                        exportLauncher.launch("intent_pay_export.json")
                    }
                )
            }

            PrimaryButton(
                text = "Save",
                onClick = {
                    viewModel.saveSettings(
                        monthly = monthlyInput.toDoubleOrNull() ?: 10000.0,
                        daily = dailyInput.toDoubleOrNull() ?: 500.0,
                        reflection = reflectionInput.toDoubleOrNull() ?: 200.0,
                        spreadsheetId = sheetIdInput
                    )
                    onBack()
                }
            )

            Spacer(modifier = Modifier.height(8.dp))
    }
}

/** 21:00 shown as "9:00 PM". */
private fun formatReminderTime(hour: Int, minute: Int): String {
    val h12 = if (hour % 12 == 0) 12 else hour % 12
    return String.format(java.util.Locale.getDefault(), "%d:%02d %s", h12, minute, if (hour < 12) "AM" else "PM")
}

private fun plain(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

/** Grouped surface with a quiet sentence-case label above it (Apple Settings style). */
@Composable
fun SettingsGroup(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (title != null) SectionLabel(title)
        GroupedCard(content = content)
    }
}

/** Single 48dp-min row: leading icon, label, optional value and trailing slot. */
@Composable
fun SettingsRow(
    icon: ImageVector,
    label: String,
    value: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp)
        )
        if (value != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(4.dp))
            trailing()
        }
    }
}

/** Row with a Material3 Switch and an optional description line. */
@Composable
fun SettingsSwitchRow(
    icon: ImageVector,
    label: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(8.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsTextFieldRow(
    icon: ImageVector,
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    prefix: String? = null,
    placeholder: String? = null
) {
    // At large text sizes the label alone fills the row, which pushed the value off screen.
    // Past 1.3x the value moves under the label instead of beside it.
    val stacked = LocalDensity.current.fontScale > 1.3f

    @Composable
    fun Field(modifier: Modifier, align: TextAlign) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = align
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = modifier,
            decorationBox = { inner ->
                Row(
                    horizontalArrangement = if (stacked) Arrangement.Start else Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (prefix != null) {
                        Text(
                            prefix,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(contentAlignment = if (stacked) Alignment.CenterStart else Alignment.CenterEnd) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(
                                placeholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                        inner()
                    }
                }
            }
        )
    }

    if (stacked) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(Modifier.height(4.dp))
            Field(Modifier.fillMaxWidth().padding(start = 40.dp), TextAlign.Start)
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp)
            )
            Spacer(Modifier.width(12.dp))
            Field(Modifier.weight(1f), TextAlign.End)
        }
    }
}

@Composable
private fun SettingsChevron() {
    Icon(
        imageVector = Icons.Rounded.ChevronRight,
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Hairline divider inset 48dp (16 gutter + 24 icon + 8 gap) so it clears the icon column. */
@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 48.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant
    )
}
