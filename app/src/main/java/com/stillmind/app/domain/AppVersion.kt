package com.stillmind.app.domain

object AppVersion {
    fun compare(left: String, right: String): Int? {
        val leftParts = parse(left) ?: return null
        val rightParts = parse(right) ?: return null
        val size = maxOf(leftParts.size, rightParts.size)
        for (index in 0 until size) {
            val leftValue = leftParts.getOrElse(index) { 0 }
            val rightValue = rightParts.getOrElse(index) { 0 }
            if (leftValue != rightValue) {
                return leftValue.compareTo(rightValue)
            }
        }
        return 0
    }

    fun isNewer(candidate: String, current: String): Boolean {
        val comparison = compare(candidate, current) ?: return false
        return comparison > 0
    }

    fun parse(raw: String): List<Int>? {
        val normalized = raw.trim().removePrefix("v").removePrefix("V")
        if (normalized.isEmpty()) return null
        val parts = normalized.split('.')
        if (parts.any { it.isEmpty() }) return null
        return parts.map { part ->
            if (part.any { !it.isDigit() }) return null
            part.toIntOrNull() ?: return null
        }
    }
}
