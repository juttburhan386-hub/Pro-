package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.model.Customer
import com.example.data.model.Expense
import com.example.data.model.InvoicePaperSize
import com.example.data.model.PaymentStatus
import com.example.data.model.Product
import com.example.data.model.Sale
import com.example.data.model.ShopSettings
import com.example.data.model.Supplier
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

object PdfAndCsvExporter {

    fun generateInvoicePdf(
        sale: Sale,
        settings: ShopSettings,
        paperSize: InvoicePaperSize = InvoicePaperSize.fromRaw(settings.invoicePaperSize),
        outputStream: OutputStream
    ) {
        val doc = PdfDocument()
        if (paperSize == InvoicePaperSize.THERMAL_80MM) {
            drawThermalInvoice(doc, sale, settings)
        } else {
            drawA4Invoice(doc, sale, settings)
        }
        doc.writeTo(outputStream)
        doc.close()
    }

    private fun drawA4Invoice(doc: PdfDocument, sale: Sale, settings: ShopSettings) {
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val primaryColor = Color.rgb(21, 94, 239)
        val darkText = Color.rgb(15, 23, 42)
        val mutedText = Color.rgb(100, 116, 139)
        val borderColor = Color.rgb(226, 232, 240)
        val surfaceBg = Color.rgb(248, 250, 252)

        val headerBgPaint = Paint().apply { color = Color.rgb(11, 31, 81) }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subHeaderPaint = Paint().apply {
            color = Color.rgb(191, 219, 254)
            textSize = 11f
            isAntiAlias = true
        }
        val boldDark = Paint().apply {
            color = darkText
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val regularDark = Paint().apply {
            color = darkText
            textSize = 11f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = mutedText
            textSize = 10f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = borderColor
            strokeWidth = 1f
        }

        // Top banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 110f, headerBgPaint)

        var textStartX = 36f
        val logoBitmap = ImageUtils.decodeBase64ToBitmap(settings.shopLogoBase64)
        if (logoBitmap != null) {
            val logoRect = RectF(36f, 24f, 96f, 84f)
            canvas.drawBitmap(logoBitmap, null, logoRect, null)
            logoBitmap.recycle()
            textStartX = 110f
        }

        canvas.drawText(settings.shopName.ifBlank { "Shop Manager" }, textStartX, 46f, titlePaint)
        if (settings.shopAddress.isNotBlank()) {
            canvas.drawText(settings.shopAddress.take(65), textStartX, 66f, subHeaderPaint)
        }
        if (settings.shopPhone.isNotBlank()) {
            canvas.drawText("Tel: ${settings.shopPhone}", textStartX, 82f, subHeaderPaint)
        }

        val invBadgePaint = Paint().apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        val invSubPaint = Paint().apply {
            color = Color.rgb(191, 219, 254)
            textSize = 10f
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        canvas.drawText("INVOICE ${sale.invoiceNumber}", pageWidth - 36f, 46f, invBadgePaint)
        canvas.drawText(
            Formatters.dateTime(sale.saleDateMillis, settings.dateFormat),
            pageWidth - 36f,
            66f,
            invSubPaint
        )
        canvas.drawText("Method: ${sale.methodEnum.label} • ${sale.paymentTypeEnum.label}", pageWidth - 36f, 82f, invSubPaint)

        // Bill To & Status Stamp
        var y = 142f
        canvas.drawText("BILL TO", 36f, y, mutedPaint)
        y += 18f
        canvas.drawText(sale.customerName, 36f, y, boldDark)
        if (sale.customerPhone.isNotBlank()) {
            y += 14f
            canvas.drawText("Phone: ${sale.customerPhone}", 36f, y, mutedPaint)
        }
        if (sale.customerAddress.isNotBlank()) {
            y += 13f
            canvas.drawText(sale.customerAddress.take(48), 36f, y, mutedPaint)
        }

        val statusColor = when (sale.statusEnum) {
            PaymentStatus.PAID -> Color.rgb(16, 185, 129)
            PaymentStatus.PARTIAL -> Color.rgb(245, 158, 11)
            PaymentStatus.PENDING -> Color.rgb(239, 68, 68)
        }
        val stampPaint = Paint().apply {
            color = statusColor
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            isAntiAlias = true
        }
        val stampTextPaint = Paint().apply {
            color = statusColor
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val stampRect = RectF(pageWidth - 166f, 130f, pageWidth - 36f, 166f)
        canvas.drawRoundRect(stampRect, 8f, 8f, stampPaint)
        canvas.drawText(sale.statusEnum.badgeLabel, stampRect.centerX(), stampRect.centerY() + 4f, stampTextPaint)

        // Table Header
        y = 195f
        val tableHeaderPaint = Paint().apply { color = surfaceBg }
        canvas.drawRect(36f, y, pageWidth - 36f, y + 26f, tableHeaderPaint)
        canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
        canvas.drawLine(36f, y + 26f, pageWidth - 36f, y + 26f, linePaint)

        val rightBold = Paint(boldDark).apply { textAlign = Paint.Align.RIGHT }
        val rightRegular = Paint(regularDark).apply { textAlign = Paint.Align.RIGHT }

        canvas.drawText("Item", 44f, y + 17f, boldDark)
        canvas.drawText("Qty", 335f, y + 17f, rightBold)
        canvas.drawText("Unit Price", 440f, y + 17f, rightBold)
        canvas.drawText("Total", pageWidth - 44f, y + 17f, rightBold)

        y += 44f
        for (item in sale.items) {
            if (y > pageHeight - 170f) break
            canvas.drawText(item.productName.take(36), 44f, y, regularDark)
            canvas.drawText(item.quantity.toString(), 335f, y, rightRegular)
            canvas.drawText(Formatters.currency(item.unitPrice, settings.currencySymbol), 440f, y, rightRegular)
            canvas.drawText(Formatters.currency(item.lineTotal, settings.currencySymbol), pageWidth - 44f, y, rightRegular)
            y += 10f
            canvas.drawLine(36f, y, pageWidth - 36f, y, linePaint)
            y += 18f
        }

        // Totals Block
        y = maxOf(y + 12f, 440f)
        val summaryXLabel = 360f
        val summaryXVal = pageWidth - 44f

        canvas.drawText("Subtotal:", summaryXLabel, y, regularDark)
        canvas.drawText(Formatters.currency(sale.subtotal, settings.currencySymbol), summaryXVal, y, rightRegular)
        y += 20f

        if (sale.discount > 0.0) {
            canvas.drawText("Discount:", summaryXLabel, y, regularDark)
            canvas.drawText("- ${Formatters.currency(sale.discount, settings.currencySymbol)}", summaryXVal, y, rightRegular)
            y += 20f
        }
        if (sale.taxAmount > 0.0) {
            canvas.drawText("Tax:", summaryXLabel, y, regularDark)
            canvas.drawText(Formatters.currency(sale.taxAmount, settings.currencySymbol), summaryXVal, y, rightRegular)
            y += 20f
        }

        canvas.drawLine(summaryXLabel, y - 6f, pageWidth - 36f, y - 6f, linePaint)
        val totalLabelPaint = Paint(boldDark).apply {
            textSize = 14f
            color = primaryColor
        }
        val totalValPaint = Paint(totalLabelPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("TOTAL:", summaryXLabel, y + 14f, totalLabelPaint)
        canvas.drawText(Formatters.currency(sale.totalAmount, settings.currencySymbol), summaryXVal, y + 14f, totalValPaint)
        y += 36f

        canvas.drawText("Paid Amount:", summaryXLabel, y, regularDark)
        canvas.drawText(Formatters.currency(sale.paidAmount, settings.currencySymbol), summaryXVal, y, rightRegular)
        y += 20f

        val duePaint = Paint(boldDark).apply {
            color = if (sale.remainingBalance > 0.01) Color.rgb(220, 38, 38) else Color.rgb(5, 150, 105)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Remaining Due:", summaryXLabel, y, boldDark)
        canvas.drawText(Formatters.currency(sale.remainingBalance, settings.currencySymbol), summaryXVal, y, duePaint)

        // Footer
        val footerPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawLine(36f, pageHeight - 64f, pageWidth - 36f, pageHeight - 64f, linePaint)
        canvas.drawText(
            settings.invoiceFooter.ifBlank { "Thank you for your business!" },
            pageWidth / 2f,
            pageHeight - 40f,
            footerPaint
        )

        doc.finishPage(page)
    }

    private fun drawThermalInvoice(doc: PdfDocument, sale: Sale, settings: ShopSettings) {
        val pageWidth = 226 // 80mm at 72dpi
        val extraLines = (if (sale.customerPhone.isNotBlank()) 11 else 0) +
            (if (sale.customerAddress.isNotBlank()) 11 else 0)
        val pageHeight = (306 + extraLines + sale.items.size * 24).coerceAtLeast(380)
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val centerBold = Paint().apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val centerSmall = Paint().apply {
            color = Color.DKGRAY
            textSize = 8f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val leftMono = Paint().apply {
            color = Color.BLACK
            textSize = 8.5f
            typeface = Typeface.MONOSPACE
            isAntiAlias = true
        }
        val rightMono = Paint(leftMono).apply { textAlign = Paint.Align.RIGHT }
        val boldLeft = Paint(leftMono).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD) }
        val boldRight = Paint(boldLeft).apply { textAlign = Paint.Align.RIGHT }
        val dashPaint = Paint().apply {
            color = Color.GRAY
            strokeWidth = 0.8f
        }

        var y = 24f
        canvas.drawText(settings.shopName.ifBlank { "Shop Manager" }.take(26), pageWidth / 2f, y, centerBold)
        y += 12f
        if (settings.shopAddress.isNotBlank()) {
            canvas.drawText(settings.shopAddress.take(32), pageWidth / 2f, y, centerSmall)
            y += 10f
        }
        if (settings.shopPhone.isNotBlank()) {
            canvas.drawText(settings.shopPhone.take(28), pageWidth / 2f, y, centerSmall)
            y += 12f
        }
        canvas.drawLine(10f, y, pageWidth - 10f, y, dashPaint)
        y += 14f

        canvas.drawText("Inv: ${sale.invoiceNumber}", 10f, y, boldLeft)
        canvas.drawText(sale.statusEnum.badgeLabel, pageWidth - 10f, y, boldRight)
        y += 12f
        canvas.drawText("Cust: ${sale.customerName.take(24)}", 10f, y, leftMono)
        y += 11f
        if (sale.customerPhone.isNotBlank()) {
            canvas.drawText("Tel: ${sale.customerPhone.take(24)}", 10f, y, leftMono)
            y += 11f
        }
        if (sale.customerAddress.isNotBlank()) {
            canvas.drawText(sale.customerAddress.take(30), 10f, y, leftMono)
            y += 11f
        }
        canvas.drawText("Type: ${sale.paymentTypeEnum.label}", 10f, y, leftMono)
        y += 11f
        canvas.drawText(Formatters.dateTime(sale.saleDateMillis, settings.dateFormat), 10f, y, leftMono)
        y += 10f
        canvas.drawLine(10f, y, pageWidth - 10f, y, dashPaint)
        y += 13f

        canvas.drawText("ITEM", 10f, y, boldLeft)
        canvas.drawText("QTY  TOTAL", pageWidth - 10f, y, boldRight)
        y += 12f

        for (item in sale.items) {
            canvas.drawText(item.productName.take(18), 10f, y, leftMono)
            canvas.drawText(
                "${item.quantity} x ${Formatters.currency(item.unitPrice, "")}",
                10f,
                y + 10f,
                centerSmall.apply { textAlign = Paint.Align.LEFT }
            )
            canvas.drawText(
                Formatters.currency(item.lineTotal, settings.currencySymbol),
                pageWidth - 10f,
                y + 5f,
                rightMono
            )
            y += 22f
        }

        canvas.drawLine(10f, y, pageWidth - 10f, y, dashPaint)
        y += 14f

        canvas.drawText("Subtotal", 10f, y, leftMono)
        canvas.drawText(Formatters.currency(sale.subtotal, settings.currencySymbol), pageWidth - 10f, y, rightMono)
        y += 12f
        if (sale.discount > 0.0) {
            canvas.drawText("Discount", 10f, y, leftMono)
            canvas.drawText("-${Formatters.currency(sale.discount, settings.currencySymbol)}", pageWidth - 10f, y, rightMono)
            y += 12f
        }
        if (sale.taxAmount > 0.0) {
            canvas.drawText("Tax", 10f, y, leftMono)
            canvas.drawText(Formatters.currency(sale.taxAmount, settings.currencySymbol), pageWidth - 10f, y, rightMono)
            y += 12f
        }
        canvas.drawText("TOTAL", 10f, y, boldLeft)
        canvas.drawText(Formatters.currency(sale.totalAmount, settings.currencySymbol), pageWidth - 10f, y, boldRight)
        y += 13f
        canvas.drawText("Paid (${sale.methodEnum.label})", 10f, y, leftMono)
        canvas.drawText(Formatters.currency(sale.paidAmount, settings.currencySymbol), pageWidth - 10f, y, rightMono)
        y += 12f
        canvas.drawText("Due", 10f, y, boldLeft)
        canvas.drawText(Formatters.currency(sale.remainingBalance, settings.currencySymbol), pageWidth - 10f, y, boldRight)
        y += 18f

        centerSmall.textAlign = Paint.Align.CENTER
        canvas.drawText(settings.invoiceFooter.take(34), pageWidth / 2f, y, centerSmall)

        doc.finishPage(page)
    }

    fun printInvoice(context: Context, sale: Sale, settings: ShopSettings) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val paper = InvoicePaperSize.fromRaw(settings.invoicePaperSize)
        val jobName = "${settings.shopName} - ${sale.invoiceNumber}"

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("${sale.invoiceNumber}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        generateInvoicePdf(sale, settings, paper, out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    fun generateReportPdf(
        title: String,
        subtitle: String,
        shopName: String,
        headers: List<String>,
        rows: List<List<String>>,
        summaryLines: List<Pair<String, String>>,
        outputStream: OutputStream
    ) {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val headerPaint = Paint().apply {
            color = Color.rgb(11, 31, 81)
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = Color.rgb(191, 219, 254)
            textSize = 10f
            isAntiAlias = true
        }
        val boldPaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val rowPaint = Paint().apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9.5f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 0.8f
        }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas: Canvas = page.canvas

        fun drawBanner(c: Canvas) {
            c.drawRect(0f, 0f, pageWidth.toFloat(), 74f, headerPaint)
            c.drawText("$shopName — $title", 28f, 34f, titlePaint)
            c.drawText(subtitle, 28f, 54f, subPaint)
        }

        drawBanner(canvas)
        var y = 98f

        if (summaryLines.isNotEmpty()) {
            for ((k, v) in summaryLines) {
                canvas.drawText(k, 28f, y, boldPaint)
                canvas.drawText(v, 220f, y, rowPaint)
                y += 16f
            }
            y += 10f
            canvas.drawLine(28f, y, pageWidth - 28f, y, linePaint)
            y += 18f
        }

        val colCount = headers.size.coerceAtLeast(1)
        val colWidth = (pageWidth - 56f) / colCount

        fun drawTableHeaders(c: Canvas, startY: Float): Float {
            headers.forEachIndexed { idx, h ->
                c.drawText(h.take(18), 28f + idx * colWidth, startY, boldPaint)
            }
            c.drawLine(28f, startY + 6f, pageWidth - 28f, startY + 6f, linePaint)
            return startY + 20f
        }

        y = drawTableHeaders(canvas, y)
        for (row in rows) {
            if (y > pageHeight - 48f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                drawBanner(canvas)
                y = drawTableHeaders(canvas, 96f)
            }
            row.forEachIndexed { idx, cell ->
                canvas.drawText(cell.take(18), 28f + idx * colWidth, y, rowPaint)
            }
            y += 16f
        }

        doc.finishPage(page)
        doc.writeTo(outputStream)
        doc.close()
    }

    fun generateCsv(headers: List<String>, rows: List<List<String>>): String {
        fun escapeCsv(cell: String): String {
            val clean = cell.replace("\"", "\"\"")
            return if (clean.contains(',') || clean.contains('"') || clean.contains('\n')) {
                "\"$clean\""
            } else {
                clean
            }
        }
        val sb = StringBuilder()
        sb.appendLine(headers.joinToString(",") { escapeCsv(it) })
        for (row in rows) {
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun createExportFile(context: Context, fileName: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        return File(dir, fileName)
    }
}
