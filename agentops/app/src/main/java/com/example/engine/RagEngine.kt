package com.example.engine

import com.example.model.KnowledgeDocument
import com.example.model.RagChunk
import com.example.model.RagRetrievalResponse
import com.example.model.RagSearchResult
import com.example.model.RetrievalConfidence
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

class RagEngine {

    private val stopWords = setOf(
        "the", "and", "for", "with", "that", "this", "from", "are", "was", "were",
        "have", "has", "had", "into", "your", "our", "all", "can", "will", "not",
        "but", "about", "what", "which", "when", "where", "how", "please", "analyze",
        "prepare", "report", "summary",
    )

    fun extractKeywords(text: String, maxCount: Int = 24): List<String> {
        val freq = mutableMapOf<String, Int>()
        tokenize(text).forEach { token ->
            if (token.length >= 3 && token !in stopWords) {
                freq[token] = (freq[token] ?: 0) + 1
            }
        }
        return freq.entries
            .sortedByDescending { it.value }
            .take(maxCount)
            .map { it.key }
    }

    fun chunkDocument(
        doc: KnowledgeDocument,
        chunkSize: Int = 450,
        chunkOverlap: Int = 80,
    ): List<RagChunk> {
        val cleaned = doc.contentText.replace("\r\n", "\n").trim()
        if (cleaned.isEmpty()) return emptyList()

        val safeSize = chunkSize.coerceIn(120, 2000)
        val safeOverlap = chunkOverlap.coerceIn(0, safeSize / 2)
        val step = max(40, safeSize - safeOverlap)

        val chunks = mutableListOf<RagChunk>()
        var start = 0
        var index = 0
        val pageRegex = Regex("\\[Page\\s+(\\d+)]", RegexOption.IGNORE_CASE)
        var currentPage = 1

        while (start < cleaned.length && index < 200) {
            val end = min(cleaned.length, start + safeSize)
            val slice = cleaned.substring(start, end).trim()
            val pageMatches = pageRegex.findAll(slice).toList()
            if (pageMatches.isNotEmpty()) {
                currentPage = pageMatches.last().groupValues[1].toIntOrNull() ?: currentPage
            }
            if (slice.isNotEmpty()) {
                chunks.add(
                    RagChunk(
                        chunkId = "${doc.id.ifBlank { doc.title }}_c${index + 1}",
                        documentId = doc.id,
                        documentName = doc.title,
                        department = doc.department,
                        accessLevel = doc.accessLevel,
                        pageNumber = currentPage,
                        content = slice,
                    )
                )
            }
            if (end >= cleaned.length) break
            start += step
            index++
        }
        return chunks
    }

    fun hybridSearch(
        query: String,
        documents: List<KnowledgeDocument>,
        chunkSize: Int = 450,
        chunkOverlap: Int = 80,
        departmentFilter: String? = null,
        accessFilter: String? = null,
        topK: Int = 6,
    ): RagRetrievalResponse {
        val started = System.currentTimeMillis()
        val rewritten = rewriteQuery(query)
        val queryTokens = tokenize(rewritten).filter { it !in stopWords }.distinct()

        val filteredDocs = documents.filter { doc ->
            val deptOk = departmentFilter.isNullOrBlank() || departmentFilter == "All" ||
                doc.department.equals(departmentFilter, ignoreCase = true)
            val accessOk = accessFilter.isNullOrBlank() || accessFilter == "All" ||
                doc.accessLevel.equals(accessFilter, ignoreCase = true)
            deptOk && accessOk && doc.status == "INDEXED"
        }

        val allChunks = filteredDocs.flatMap { doc -> chunkDocument(doc, chunkSize, chunkOverlap) }
        if (allChunks.isEmpty() || queryTokens.isEmpty()) {
            return RagRetrievalResponse(
                rewrittenQuery = rewritten,
                results = emptyList(),
                confidence = RetrievalConfidence.INSUFFICIENT,
                latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
            )
        }

        // Document frequency across chunks for BM25-style IDF weighting
        val df = mutableMapOf<String, Int>()
        val chunkTokensMap = allChunks.associateWith { chunk -> tokenize(chunk.content) }
        for (tokens in chunkTokensMap.values) {
            for (term in tokens.distinct()) {
                df[term] = (df[term] ?: 0) + 1
            }
        }
        val avgLen = chunkTokensMap.values.map { it.size }.average().coerceAtLeast(1.0)
        val nDocs = allChunks.size.toDouble()
        val queryBigrams = bigrams(queryTokens)

        val scored = allChunks.map { chunk ->
            val tokens = chunkTokensMap[chunk].orEmpty()
            val titleTokens = tokenize(chunk.documentName)
            val tf = tokens.groupingBy { it }.eachCount()

            var bm25 = 0.0
            for (qt in queryTokens) {
                val freq = (tf[qt] ?: 0).toDouble() + (if (qt in titleTokens) 1.5 else 0.0)
                if (freq > 0.0) {
                    val docFreq = (df[qt] ?: 0).toDouble()
                    val idf = ln(1.0 + (nDocs - docFreq + 0.5) / (docFreq + 0.5))
                    val k1 = 1.4
                    val b = 0.75
                    val norm = freq * (k1 + 1.0) / (freq + k1 * (1.0 - b + b * (tokens.size / avgLen)))
                    bm25 += idf * norm
                }
            }
            val keywordScore = (bm25 / (queryTokens.size * 1.8).coerceAtLeast(1.0)).coerceIn(0.0, 1.0)

            // Semantic proxy: stem prefix overlap + bigram phrase cohesion + character trigram Jaccard
            val chunkStems = tokens.map { stem(it) }.toSet()
            val queryStems = queryTokens.map { stem(it) }
            val stemHits = queryStems.count { qs -> chunkStems.any { cs -> cs == qs || cs.startsWith(qs) || qs.startsWith(cs) } }
            val stemRatio = stemHits.toDouble() / queryStems.size.coerceAtLeast(1)

            val chunkBigrams = bigrams(tokens)
            val bigramHits = if (queryBigrams.isEmpty()) 0 else queryBigrams.count { it in chunkBigrams }
            val bigramRatio = if (queryBigrams.isEmpty()) 0.0 else bigramHits.toDouble() / queryBigrams.size

            val semanticScore = (0.72 * stemRatio + 0.28 * bigramRatio).coerceIn(0.0, 1.0)

            // Cross-encoder style reranking boost when both keyword and semantic match + title alignment
            val titleMatch = queryTokens.count { it in titleTokens }.toDouble() / queryTokens.size.coerceAtLeast(1)
            val rerankScore = (0.48 * keywordScore + 0.40 * semanticScore + 0.12 * titleMatch).coerceIn(0.0, 1.0)

            RagSearchResult(
                chunk = chunk,
                keywordScore = keywordScore,
                semanticScore = semanticScore,
                rerankScore = rerankScore,
            )
        }
            .filter { it.rerankScore > 0.08 }
            .sortedByDescending { it.rerankScore }
            .take(topK)

        val topScore = scored.firstOrNull()?.rerankScore ?: 0.0
        val confidence = when {
            scored.isEmpty() || topScore < 0.14 -> RetrievalConfidence.INSUFFICIENT
            topScore >= 0.45 && scored.size >= 2 -> RetrievalConfidence.HIGH
            topScore >= 0.24 -> RetrievalConfidence.MEDIUM
            else -> RetrievalConfidence.LOW
        }

        return RagRetrievalResponse(
            rewrittenQuery = rewritten,
            results = scored,
            confidence = confidence,
            latencyMs = (System.currentTimeMillis() - started).coerceAtLeast(1L),
        )
    }

    private fun rewriteQuery(query: String): String {
        val cleaned = query.trim().replace(Regex("\\s+"), " ")
        val expansions = mutableListOf<String>()
        val lower = cleaned.lowercase()
        if ("sales" in lower || "quarter" in lower || "revenue" in lower) {
            expansions.add("q3 q4 revenue product margin")
        }
        if ("complaint" in lower || "urgency" in lower || "ticket" in lower) {
            expansions.add("severity critical high escalation sla")
        }
        if ("compliance" in lower || "policy" in lower || "audit" in lower) {
            expansions.add("governance approval soc2 guardrails")
        }
        return if (expansions.isEmpty()) cleaned else "$cleaned ${expansions.joinToString(" ")}"
    }

    private fun tokenize(text: String): List<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9_]+"))
            .filter { it.length >= 2 }

    private fun bigrams(tokens: List<String>): Set<String> =
        if (tokens.size < 2) emptySet()
        else tokens.zipWithNext { a, b -> "${stem(a)}_${stem(b)}" }.toSet()

    private fun stem(word: String): String {
        return when {
            word.length > 5 && word.endsWith("ing") -> word.dropLast(3)
            word.length > 4 && word.endsWith("ies") -> word.dropLast(3) + "y"
            word.length > 4 && word.endsWith("es") -> word.dropLast(2)
            word.length > 3 && word.endsWith("s") -> word.dropLast(1)
            else -> word
        }
    }
}
