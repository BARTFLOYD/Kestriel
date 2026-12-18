package com.kestriel.download

/**
 * Pure multi-connection range planning (unit-tested on JVM).
 * Mirrors FileDownloader-style connection offsets without I/O.
 */

data class ByteRange(
    val index: Int,
    val start: Long,
    val endInclusive: Long,
) {
    val length: Long get() = endInclusive - start + 1
}

/**
 * @param totalBytes known Content-Length
 * @param connectionCount desired parallel ranges (clamped 1..MAX)
 * @param minPartBytes avoid tiny parts
 */
fun planRanges(
    totalBytes: Long,
    connectionCount: Int = DEFAULT_CONNECTIONS,
    minPartBytes: Long = MIN_PART_BYTES,
): List<ByteRange> {
    if (totalBytes <= 0L) return emptyList()
    val maxBySize = ((totalBytes + minPartBytes - 1) / minPartBytes).toInt().coerceAtLeast(1)
    val n = connectionCount.coerceIn(1, MAX_CONNECTIONS).coerceAtMost(maxBySize)
    if (n == 1) {
        return listOf(ByteRange(0, 0L, totalBytes - 1))
    }
    val part = totalBytes / n
    val ranges = ArrayList<ByteRange>(n)
    var start = 0L
    for (i in 0 until n) {
        val end = if (i == n - 1) totalBytes - 1 else (start + part - 1)
        ranges += ByteRange(i, start, end)
        start = end + 1
    }
    return ranges
}

/** Prefer multi-conn only when server advertises ranges and size is worth it. */
fun chooseConnectionCount(
    totalBytes: Long?,
    acceptRanges: Boolean,
    requested: Int = DEFAULT_CONNECTIONS,
): Int {
    if (!acceptRanges || totalBytes == null || totalBytes < MULTI_MIN_TOTAL) return 1
    return planRanges(totalBytes, requested).size
}

const val DEFAULT_CONNECTIONS = 4
const val MAX_CONNECTIONS = 4
const val MIN_PART_BYTES = 1L * 1024 * 1024
const val MULTI_MIN_TOTAL = 4L * 1024 * 1024
