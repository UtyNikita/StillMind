package com.stillmind.app.util

import android.app.usage.UsageStatsManager
import android.content.Context
import com.stillmind.app.domain.AppUsage
import com.stillmind.app.domain.DayUsage
import java.time.LocalDate
import java.time.ZoneId

class UsageStatsReader(private val context: Context) {
    fun todayByApp(limitedPackages: Set<String>): List<AppUsage> {
        val zone = ZoneId.systemDefault()
        val start = LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli()
        val end = System.currentTimeMillis()
        return usageBetween(start, end, limitedPackages)
    }

    fun lastSevenDays(): List<DayUsage> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        return (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val total = usageBetween(start, end, emptySet()).sumOf { it.totalMs }
            DayUsage(date = date, totalMs = total)
        }
    }

    private fun usageBetween(
        start: Long,
        end: Long,
        limitedPackages: Set<String>,
    ): List<AppUsage> {
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val stats = manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end).orEmpty()
        val aggregated = linkedMapOf<String, Long>()
        stats.forEach { item ->
            if (item.totalTimeInForeground <= 0L) return@forEach
            if (item.packageName == context.packageName) return@forEach
            aggregated[item.packageName] = (aggregated[item.packageName] ?: 0L) + item.totalTimeInForeground
        }
        return aggregated.entries
            .map { (packageName, total) ->
                AppUsage(
                    packageName = packageName,
                    label = InstalledApps.labelFor(context, packageName),
                    totalMs = total,
                    limited = packageName in limitedPackages,
                )
            }
            .sortedByDescending { it.totalMs }
    }
}
