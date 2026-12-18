package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.InvoicePaperSize
import com.example.data.model.PaymentStatus
import com.example.data.model.Sale
import com.example.data.model.ShopSettings
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.RoyalBlue
import com.example.util.Formatters
import com.example.util.ImageUtils
import com.example.util.PdfAndCsvExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceDetailScreen(
    sale: Sale,
    settings: ShopSettings,
    onBack: () -> Unit,
    onRecordPayment: (Sale) -> Unit,
    onNotify: (String, Boolean) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val sym = settings.currencySymbol
    var paperSize by remember(settings.invoicePaperSize) {
        mutableStateOf(InvoicePaperSize.fromRaw(settings.invoicePaperSize))
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    PdfAndCsvExporter.generateInvoicePdf(sale, settings, paperSize, out)
                }
                onNotify("Invoice PDF saved", false)
            } catch (e: Exception) {
                onNotify(e.localizedMessage ?: "Failed to save PDF", true)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Invoice ${sale.invoiceNumber}", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("invoice_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            try {
                                val file = PdfAndCsvExporter.createExportFile(context, "${sale.invoiceNumber}.pdf")
                                file.outputStream().use { out ->
                                    PdfAndCsvExporter.generateInvoicePdf(sale, settings, paperSize, out)
                                }
                                PdfAndCsvExporter.shareFile(context, file, "application/pdf", "Share Invoice ${sale.invoiceNumber}")
                            } catch (e: Exception) {
                                onNotify(e.localizedMessage ?: "Share failed", true)
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share Invoice")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Paper Format Selector (A4 vs Thermal 80mm)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InvoicePaperSize.entries.forEach { size ->
                    FilterChip(
                        selected = paperSize == size,
                        onClick = { paperSize = size },
                        label = { Text(size.label) }
                    )
                }
            }

            // Invoice Sheet Preview Card
            val logoBitmap = remember(settings.shopLogoBase64) {
                ImageUtils.decodeBase64ToImageBitmap(settings.shopLogoBase64)
            }
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .let {
                        if (paperSize == InvoicePaperSize.THERMAL_80MM) it.padding(horizontal = 24.dp) else it
                    }
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                color = DeepNavy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                if (logoBitmap != null) {
                                    Image(
                                        bitmap = logoBitmap,
                                        contentDescription = "Shop Logo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                                    )
                                } else {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Storefront, contentDescription = null, tint = Color.White)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(settings.shopName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                if (settings.shopAddress.isNotBlank()) {
                                    Text(settings.shopAddress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (settings.shopPhone.isNotBlank()) {
                                    Text("Tel: ${settings.shopPhone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Customer: ${sale.customerName}", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Date: ${Formatters.dateTime(sale.saleDateMillis, settings.dateFormat)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Method: ${sale.methodEnum.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            sale.invoiceNumber,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    HorizontalDivider()

                    // Items Table
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("Item", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(2.2f))
                        Text("Qty", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, modifier = Modifier.weight(0.6f))
                        Text("Price", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                        Text("Total", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                    }

                    sale.items.forEach { item ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(item.productName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(2.2f))
                            Text(item.quantity.toString(), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.weight(0.6f))
                            Text(Formatters.currency(item.unitPrice, sym), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                            Text(Formatters.currency(item.lineTotal, sym), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                        }
                    }

                    HorizontalDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        InvoiceLine("Subtotal:", Formatters.currency(sale.subtotal, sym))
                        if (sale.discount > 0.0) {
                            InvoiceLine("Discount:", "- ${Formatters.currency(sale.discount, sym)}")
                        }
                        if (sale.taxAmount > 0.0) {
                            InvoiceLine("Tax:", Formatters.currency(sale.taxAmount, sym))
                        }
                        InvoiceLine("Total:", Formatters.currency(sale.totalAmount, sym), bold = true)
                        InvoiceLine("Paid:", Formatters.currency(sale.paidAmount, sym))
                        InvoiceLine(
                            "Due:",
                            Formatters.currency(sale.remainingBalance, sym),
                            valueColor = if (sale.remainingBalance > 0.01) CoralDeep else EmeraldDeep,
                            bold = true
                        )
                    }

                    // Stamp
                    val stampColor = when (sale.statusEnum) {
                        PaymentStatus.PAID -> EmeraldDeep
                        PaymentStatus.PARTIAL -> AmberDeep
                        PaymentStatus.PENDING -> CoralDeep
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .border(2.dp, stampColor, RoundedCornerShape(10.dp))
                                .padding(horizontal = 24.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = sale.statusEnum.name,
                                color = stampColor,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    if (settings.invoiceFooter.isNotBlank()) {
                        Text(
                            text = settings.invoiceFooter,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Action Buttons: Print, Download PDF, Record Payment
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        PdfAndCsvExporter.printInvoice(
                            context,
                            sale,
                            settings.copy(invoicePaperSize = paperSize.name)
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("print_invoice_button")
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Print")
                }

                Button(
                    onClick = { createPdfLauncher.launch("${sale.invoiceNumber}.pdf") },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("download_invoice_pdf_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save PDF")
                }
            }

            if (sale.remainingBalance > 0.01 && !sale.customerId.isNullOrBlank()) {
                OutlinedButton(
                    onClick = { onRecordPayment(sale) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("invoice_record_payment_button")
                ) {
                    Icon(Icons.Rounded.Payments, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Record Payment (${Formatters.currency(sale.remainingBalance, sym)} Due)")
                }
            }
        }
    }
}

@Composable
private fun InvoiceLine(
    label: String,
    value: String,
    bold: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            value,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor
        )
    }
}
