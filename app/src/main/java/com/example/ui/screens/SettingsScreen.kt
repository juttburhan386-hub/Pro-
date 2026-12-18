package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.InvoicePaperSize
import com.example.data.model.SUPPORTED_CURRENCIES
import com.example.data.model.SUPPORTED_DATE_FORMATS
import com.example.data.model.ShopSettings
import com.example.ui.components.LabeledInputField
import com.example.util.ImageUtils
import com.example.viewmodel.ShopData
import java.io.BufferedReader
import java.io.InputStreamReader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    data: ShopData,
    userEmail: String?,
    userName: String?,
    isBusy: Boolean,
    onSaveSettings: (ShopSettings, Boolean) -> Unit,
    onBuildBackupJson: () -> String,
    onRestoreBackupJson: (String) -> Unit,
    onNotify: (String, Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val current = data.settings

    var shopName by remember(current.shopName) { mutableStateOf(current.shopName) }
    var shopAddress by remember(current.shopAddress) { mutableStateOf(current.shopAddress) }
    var shopPhone by remember(current.shopPhone) { mutableStateOf(current.shopPhone) }
    var shopLogoBase64 by remember(current.shopLogoBase64) { mutableStateOf(current.shopLogoBase64) }
    var currencyCode by remember(current.currencyCode) { mutableStateOf(current.currencyCode) }
    var currencySymbol by remember(current.currencySymbol) { mutableStateOf(current.currencySymbol) }
    var dateFormat by remember(current.dateFormat) { mutableStateOf(current.dateFormat) }
    var darkMode by remember(current.darkMode) { mutableStateOf(current.darkMode) }
    var taxEnabled by remember(current.taxEnabled) { mutableStateOf(current.taxEnabled) }
    var taxRateText by remember(current.taxRatePercent) {
        mutableStateOf(if (current.taxRatePercent == 0.0) "0" else current.taxRatePercent.toString())
    }
    var invoiceFooter by remember(current.invoiceFooter) { mutableStateOf(current.invoiceFooter) }
    var paperSize by remember(current.invoicePaperSize) {
        mutableStateOf(InvoicePaperSize.fromRaw(current.invoicePaperSize))
    }
    var lowStockAlerts by remember(current.lowStockAlertsEnabled) {
        mutableStateOf(current.lowStockAlertsEnabled)
    }

    var currencyExpanded by remember { mutableStateOf(false) }
    var dateFmtExpanded by remember { mutableStateOf(false) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = ImageUtils.uriToResizedBase64(context, uri, maxDim = 256)
            if (encoded != null) {
                shopLogoBase64 = encoded
            } else {
                onNotify("Could not read selected image", true)
            }
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val json = onBuildBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                onNotify("Backup exported successfully", false)
            } catch (e: Exception) {
                onNotify(e.localizedMessage ?: "Failed to export backup", true)
            }
        }
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.use { input ->
                    BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
                }
                if (!text.isNullOrBlank()) {
                    pendingRestoreJson = text
                } else {
                    onNotify("Selected backup file is empty", true)
                }
            } catch (e: Exception) {
                onNotify(e.localizedMessage ?: "Unable to read backup file", true)
            }
        }
    }

    fun buildUpdatedSettings(darkOverride: Boolean = darkMode): ShopSettings = current.copy(
        shopName = shopName.trim().ifBlank { "Shop Manager" },
        shopAddress = shopAddress.trim(),
        shopPhone = shopPhone.trim(),
        shopLogoBase64 = shopLogoBase64,
        currencyCode = currencyCode,
        currencySymbol = currencySymbol,
        dateFormat = dateFormat,
        darkMode = darkOverride,
        taxEnabled = taxEnabled,
        taxRatePercent = (taxRateText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0),
        invoiceFooter = invoiceFooter.trim(),
        invoicePaperSize = paperSize.name,
        lowStockAlertsEnabled = lowStockAlerts
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Account Info
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userName?.takeIf { it.isNotBlank() } ?: "Shop Owner",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Cloud Sync Active",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        // Shop Profile
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Shop Details & Branding", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val logoBitmap = remember(shopLogoBase64) {
                            ImageUtils.decodeBase64ToImageBitmap(shopLogoBase64)
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(64.dp)
                        ) {
                            if (logoBitmap != null) {
                                Image(
                                    bitmap = logoBitmap,
                                    contentDescription = "Shop Logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.Storefront,
                                        contentDescription = "Default Shop Icon",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    logoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.testTag("pick_shop_logo_button")
                            ) {
                                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Shop Logo")
                            }
                            if (shopLogoBase64 != null) {
                                TextButton(onClick = { shopLogoBase64 = null }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove Logo")
                                }
                            }
                        }
                    }

                    LabeledInputField(
                        value = shopName,
                        onValueChange = { shopName = it },
                        label = "Shop Name *",
                        testTag = "settings_shop_name_input"
                    )
                    LabeledInputField(
                        value = shopPhone,
                        onValueChange = { shopPhone = it },
                        label = "Shop Phone",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                    LabeledInputField(
                        value = shopAddress,
                        onValueChange = { shopAddress = it },
                        label = "Shop Address",
                        singleLine = false
                    )
                }
            }
        }

        // Theme, Currency & Date Format
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Appearance & Localization", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Dark Mode", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Switch between crisp light and dark themes",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = darkMode,
                            onCheckedChange = { enabled ->
                                darkMode = enabled
                                onSaveSettings(buildUpdatedSettings(darkOverride = enabled), true)
                            },
                            modifier = Modifier.testTag("dark_mode_switch")
                        )
                    }

                    ExposedDropdownMenuBox(
                        expanded = currencyExpanded,
                        onExpandedChange = { currencyExpanded = !currencyExpanded }
                    ) {
                        val selectedLabel = SUPPORTED_CURRENCIES.firstOrNull { it.code == currencyCode }?.name
                            ?: "$currencyCode ($currencySymbol)"
                        OutlinedTextField(
                            value = selectedLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Currency") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = currencyExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = currencyExpanded,
                            onDismissRequest = { currencyExpanded = false }
                        ) {
                            SUPPORTED_CURRENCIES.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text("${option.name} — ${option.symbol}") },
                                    onClick = {
                                        currencyCode = option.code
                                        currencySymbol = option.symbol
                                        currencyExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = dateFmtExpanded,
                        onExpandedChange = { dateFmtExpanded = !dateFmtExpanded }
                    ) {
                        OutlinedTextField(
                            value = dateFormat,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Date Format") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dateFmtExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = dateFmtExpanded,
                            onDismissRequest = { dateFmtExpanded = false }
                        ) {
                            SUPPORTED_DATE_FORMATS.forEach { fmt ->
                                DropdownMenuItem(
                                    text = { Text(fmt) },
                                    onClick = {
                                        dateFormat = fmt
                                        dateFmtExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Billing, Tax & Alerts
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Billing, Tax & Alerts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Enable Sales Tax", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Automatically add tax on new POS invoices",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = taxEnabled, onCheckedChange = { taxEnabled = it })
                    }

                    if (taxEnabled) {
                        LabeledInputField(
                            value = taxRateText,
                            onValueChange = { taxRateText = it },
                            label = "Tax Rate (%)",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }

                    Text("Default Invoice Format", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        InvoicePaperSize.entries.forEach { size ->
                            FilterChip(
                                selected = paperSize == size,
                                onClick = { paperSize = size },
                                label = { Text(size.label) }
                            )
                        }
                    }

                    LabeledInputField(
                        value = invoiceFooter,
                        onValueChange = { invoiceFooter = it },
                        label = "Invoice Footer Note"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Low-Stock Alerts", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Highlight low and out-of-stock products on Dashboard",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = lowStockAlerts, onCheckedChange = { lowStockAlerts = it })
                    }

                    Button(
                        onClick = {
                            if (shopName.isBlank()) {
                                onNotify("Shop name cannot be empty", true)
                            } else {
                                onSaveSettings(buildUpdatedSettings(), false)
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_settings_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Settings", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Backup & Restore
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Backup & Restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Export your shop profile, products, customers, suppliers, and expenses as JSON or restore from a saved backup file.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { backupExportLauncher.launch("shop_manager_backup.json") },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_backup_button")
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Backup")
                        }
                        Button(
                            onClick = {
                                backupRestoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("restore_backup_button")
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                }
            }
        }

        // About
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Shop Manager • Version 1.0.0", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Complete business management for inventory, POS billing, accounting, and financial analytics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (pendingRestoreJson != null) {
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            title = { Text("Restore Backup?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This will import products, customers, suppliers, expenses, and shop settings from the selected backup file.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val json = pendingRestoreJson
                        pendingRestoreJson = null
                        if (json != null) onRestoreBackupJson(json)
                    }
                ) { Text("Restore Now") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreJson = null }) { Text("Cancel") }
            }
        )
    }
}
