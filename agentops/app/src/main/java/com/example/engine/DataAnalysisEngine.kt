package com.example.engine

import com.example.model.ChartDataSeries
import com.example.model.ChartMetricBar
import com.example.model.KnowledgeDocument
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.pow
import kotlin.math.sqrt

data class DataAnalysisSummary(
    val narrativeMarkdown: String,
    val chartData: ChartDataSeries?,
    val chartJson: String,
    val sourceDocuments: List<String>,
)

class DataAnalysisEngine {

    fun analyzeDatasets(documents: List<KnowledgeDocument>): DataAnalysisSummary {
        val csvDocs = documents.filter {
            it.fileType.equals("CSV", ignoreCase = true) ||
                it.contentText.lines().count { line -> line.contains(",") } >= 3
        }
        if (csvDocs.isEmpty()) {
            return DataAnalysisSummary(
                narrativeMarkdown = "No structured CSV/tabular datasets found in the workspace or knowledge base.",
                chartData = null,
                chartJson = "",
                sourceDocuments = emptyList(),
            )
        }

        // Prioritize sales/revenue CSV if available, otherwise first tabular document
        val targetDoc = csvDocs.firstOrNull {
            val lower = it.contentText.lowercase()
            "revenue" in lower || "sales" in lower || "amount" in lower
        } ?: csvDocs.first()

        val lines = targetDoc.contentText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size < 2) {
            return DataAnalysisSummary(
                narrativeMarkdown = "Dataset ${targetDoc.title} contains insufficient rows for quantitative analysis.",
                chartData = null,
                chartJson = "",
                sourceDocuments = listOf(targetDoc.title),
            )
        }

        val headers = lines.first().split(",").map { it.trim() }
        val rows = lines.drop(1).map { line -> line.split(",").map { it.trim() } }
            .filter { it.size == headers.size }

        // Detect quarterly sales comparison schema (Product, Q3_Revenue, Q4_Revenue, etc.)
        val q3Idx = headers.indexOfFirst { it.contains("Q3", ignoreCase = true) && it.contains("Rev", ignoreCase = true) }
        val q4Idx = headers.indexOfFirst { it.contains("Q4", ignoreCase = true) && it.contains("Rev", ignoreCase = true) }
        val labelIdx = headers.indexOfFirst {
            it.contains("Product", ignoreCase = true) ||
                it.contains("Name", ignoreCase = true) ||
                it.contains("Account", ignoreCase = true) ||
                it.contains("Category", ignoreCase = true)
        }.takeIf { it >= 0 } ?: 0

        if (q3Idx >= 0 && q4Idx >= 0) {
            return analyzeQuarterlySales(targetDoc.title, rows, labelIdx, q3Idx, q4Idx)
        }

        // Generic numeric column analysis OR severity/category frequency distribution
        val numericColIdx = headers.indices.firstOrNull { idx ->
            idx != labelIdx && rows.count { it[idx].toDoubleOrNull() != null } >= (rows.size / 2).coerceAtLeast(1)
        }

        if (numericColIdx != null) {
            val points = rows.mapNotNull { r ->
                val value = r[numericColIdx].toDoubleOrNull() ?: return@mapNotNull null
                r[labelIdx] to value
            }
            val total = points.sumOf { it.second }
            val mean = if (points.isNotEmpty()) total / points.size else 0.0
            val stdDev = if (points.size > 1) {
                sqrt(points.sumOf { (it.second - mean).pow(2) } / points.size)
            } else 0.0
            val anomalies = points.filter { stdDev > 0 && kotlin.math.abs(it.second - mean) > 1.35 * stdDev }
            val top = points.sortedByDescending { it.second }.take(3)

            val bars = points.take(6).map { ChartMetricBar(label = it.first.take(18), value = it.second, unit = "") }
            val chart = ChartDataSeries(
                title = "${headers[numericColIdx]} by ${headers[labelIdx]}",
                subtitle = "Source: ${targetDoc.title} (${points.size} records)",
                bars = bars,
            )
            val sb = StringBuilder()
            sb.appendLine("Analyzed ${points.size} records in `${targetDoc.title}`:")
            sb.appendLine("- Total ${headers[numericColIdx]}: ${formatNum(total)} | Mean: ${formatNum(mean)}")
            sb.appendLine("- Top Performers: ${top.joinToString { "${it.first} (${formatNum(it.second)})" }}")
            if (anomalies.isNotEmpty()) {
                sb.appendLine("- Statistical Outliers: ${anomalies.joinToString { "${it.first} (${formatNum(it.second)})" }}")
            }
            return DataAnalysisSummary(sb.toString().trim(), chart, serializeChart(chart), listOf(targetDoc.title))
        }

        // Categorical frequency breakdown (e.g., Customer Complaints by Severity)
        val sevIdx = headers.indexOfFirst {
            it.contains("Severity", ignoreCase = true) || it.contains("Urgency", ignoreCase = true) || it.contains("Status", ignoreCase = true)
        }.takeIf { it >= 0 } ?: 1.coerceAtMost(headers.lastIndex)

        val counts = rows.groupingBy { it[sevIdx] }.eachCount()
        val bars = counts.entries.sortedByDescending { it.value }.map {
            ChartMetricBar(label = it.key, value = it.value.toDouble(), unit = " tickets")
        }
        val chart = ChartDataSeries(
            title = "Distribution by ${headers[sevIdx]}",
            subtitle = "Source: ${targetDoc.title} (${rows.size} rows)",
            bars = bars,
        )
        val summary = "Categorical breakdown of ${rows.size} rows in `${targetDoc.title}`: " +
            counts.entries.joinToString { "${it.key}: ${it.value}" }
        return DataAnalysisSummary(summary, chart, serializeChart(chart), listOf(targetDoc.title))
    }

    private fun analyzeQuarterlySales(
        docTitle: String,
        rows: List<List<String>>,
        labelIdx: Int,
        q3Idx: Int,
        q4Idx: Int,
    ): DataAnalysisSummary {
        data class SalesRow(val product: String, val q3: Double, val q4: Double, val growthPct: Double)

        val parsed = rows.mapNotNull { r ->
            val q3 = r[q3Idx].toDoubleOrNull() ?: return@mapNotNull null
            val q4 = r[q4Idx].toDoubleOrNull() ?: return@mapNotNull null
            val growth = if (q3 > 0) ((q4 - q3) / q3) * 100.0 else 0.0
            SalesRow(r[labelIdx], q3, q4, growth)
        }

        val totalQ3 = parsed.sumOf { it.q3 }
        val totalQ4 = parsed.sumOf { it.q4 }
        val totalGrowth = if (totalQ3 > 0) ((totalQ4 - totalQ3) / totalQ3) * 100.0 else 0.0
        val sortedByQ4 = parsed.sortedByDescending { it.q4 }
        val anomalies = parsed.filter { it.growthPct < 0.0 }

        val bars = sortedByQ4.take(6).map {
            ChartMetricBar(
                label = it.product.split(" ").take(2).joinToString(" "),
                value = it.q4,
                comparisonValue = it.q3,
                unit = "$",
            )
        }
        val chart = ChartDataSeries(
            title = "Q4 vs Q3 Revenue by Product",
            subtitle = "Source: $docTitle • QoQ ${String.format("%+.1f%%", totalGrowth)}",
            bars = bars,
        )

        val narrative = buildString {
            appendLine("Deterministic KPI Analysis (`$docTitle`):")
            appendLine("- Total Q4 Revenue: $${formatNum(totalQ4)} vs Q3 $${formatNum(totalQ3)} (${String.format("%+.2f%%", totalGrowth)} QoQ)")
            appendLine("- Top Performing Products:")
            sortedByQ4.take(3).forEachIndexed { i, row ->
                appendLine("  ${i + 1}. ${row.product}: $${formatNum(row.q4)} (${String.format("%+.1f%%", row.growthPct)} vs Q3)")
            }
            if (anomalies.isNotEmpty()) {
                appendLine("- Contraction / Anomaly Alert:")
                anomalies.forEach { row ->
                    appendLine("  • ${row.product}: declined ${String.format("%.2f%%", row.growthPct)} ($${formatNum(row.q3)} -> $${formatNum(row.q4)})")
                }
            }
        }.trim()

        return DataAnalysisSummary(narrative, chart, serializeChart(chart), listOf(docTitle))
    }

    fun parseChart(chartJson: String): ChartDataSeries? {
        if (chartJson.isBlank()) return null
        return try {
            val obj = JSONObject(chartJson)
            val arr = obj.getJSONArray("bars")
            val bars = (0 until arr.length()).map { idx ->
                val b = arr.getJSONObject(idx)
                ChartMetricBar(
                    label = b.getString("label"),
                    value = b.getDouble("value"),
                    comparisonValue = if (b.has("comparisonValue") && !b.isNull("comparisonValue")) b.getDouble("comparisonValue") else null,
                    unit = b.optString("unit", "$"),
                )
            }
            ChartDataSeries(
                title = obj.getString("title"),
                subtitle = obj.optString("subtitle", ""),
                bars = bars,
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun serializeChart(chart: ChartDataSeries): String {
        val arr = JSONArray()
        chart.bars.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("label", b.label)
                    put("value", b.value)
                    b.comparisonValue?.let { put("comparisonValue", it) }
                    put("unit", b.unit)
                }
            )
        }
        return JSONObject().apply {
            put("title", chart.title)
            put("subtitle", chart.subtitle)
            put("bars", arr)
        }.toString()
    }

    private fun formatNum(value: Double): String {
        return if (value >= 1000.0) String.format("%,.0f", value) else String.format("%.2f", value)
    }
}
