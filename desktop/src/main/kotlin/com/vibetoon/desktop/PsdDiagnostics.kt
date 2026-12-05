package com.vibetoon.desktop

import java.util.IdentityHashMap

/** Bounded, one-line diagnostics; does not change the underlying Throwable or recovery decision. */
internal fun diagnosticText(value: String?, fallback: String = "unknown"): String {
    if (value == null) return fallback
    val out = StringBuilder()
    for (ch in value) {
        val encoded = when (ch) { '\n' -> "\\n"; '\r' -> "\\r"; '\t' -> "\\t"; else -> if (ch.code < 32 || ch.code == 127) "?" else ch.toString() }
        if (out.length + encoded.length > 240) { out.append("…"); return out.toString() }
        out.append(encoded)
    }
    return out.toString()
}

internal fun diagnosticDetail(error: Throwable): String =
    "${error.javaClass.simpleName}: ${diagnosticText(error.message)}"

internal data class RelatedErrors(val errors: List<Throwable>, val truncated: Boolean)

/** Traverse cause/suppressed graphs by identity, including nested cleanup, with strict limits. */
internal fun relatedErrors(root: Throwable): RelatedErrors {
    val queue = ArrayDeque<Pair<Throwable, Boolean>>()
    val visited = IdentityHashMap<Throwable, Boolean>()
    val reported = IdentityHashMap<Throwable, Boolean>()
    val results = mutableListOf<Throwable>()
    queue.add(root to false)
    var truncated = false
    while (queue.isNotEmpty() && visited.size < 64) {
        val (node, accompanying) = queue.removeFirst()
        if (accompanying && node !== root && reported.put(node, true) == null) {
            if (results.size < 8) results.add(node) else truncated = true
        }
        if (visited.put(node, true) != null) continue
        for (suppressed in node.suppressed) {
            if (queue.size < 64) queue.addLast(suppressed to true) else truncated = true
        }
        node.cause?.let { if (queue.size < 64) queue.addLast(it to false) else truncated = true }
    }
    if (queue.isNotEmpty()) truncated = true
    return RelatedErrors(results, truncated)
}

internal fun relatedErrorLines(error: Throwable, prefix: String): List<String> {
    val related = relatedErrors(error)
    return related.errors.map { "$prefix: ${diagnosticDetail(it)}" } +
        if (related.truncated) listOf("$prefix: additional details omitted") else emptyList()
}
