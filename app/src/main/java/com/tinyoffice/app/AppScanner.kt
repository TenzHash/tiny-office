package com.tinyoffice.app

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/** One "employee" in the office = one recently used app. */
data class Worker(
    val pkg: String,
    val label: String,
    val icon: ImageBitmap?,
    val lastUsed: Long,
)

data class RamInfo(val availBytes: Long, val totalBytes: Long) {
    val usedFraction: Float
        get() = if (totalBytes == 0L) 0f else 1f - availBytes.toFloat() / totalBytes
}

object AppScanner {

    /** How far back we look for "apps that are still around". */
    private const val WINDOW_MS = 6 * 60 * 60 * 1000L
    private const val MAX_WORKERS = 16

    /** Icons rarely change, so decode each one once (scan() runs off the main thread). */
    private val iconCache = java.util.concurrent.ConcurrentHashMap<String, ImageBitmap>()

    @Suppress("DEPRECATION")
    fun hasUsageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName
            )
        } else {
            ops.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun scan(ctx: Context): List<Worker> {
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val pm = ctx.packageManager
        val now = System.currentTimeMillis()
        val begin = now - WINDOW_MS

        return usm.queryAndAggregateUsageStats(begin, now).values
            .asSequence()
            .filter { it.lastTimeUsed >= begin }
            .filter { it.packageName != ctx.packageName }
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null }
            .sortedByDescending { it.lastTimeUsed }
            .take(MAX_WORKERS)
            .mapNotNull { stats ->
                try {
                    val info = pm.getApplicationInfo(stats.packageName, 0)
                    Worker(
                        pkg = stats.packageName,
                        label = pm.getApplicationLabel(info).toString(),
                        // shrunk to 8x8 so it looks like pixel art on the office monitor
                        icon = iconCache[stats.packageName] ?: runCatching {
                            val big = pm.getApplicationIcon(info).toBitmap(64, 64)
                            Bitmap.createScaledBitmap(big, 8, 8, true).asImageBitmap()
                        }.getOrNull()?.also { iconCache[stats.packageName] = it },
                        lastUsed = stats.lastTimeUsed,
                    )
                } catch (e: Exception) {
                    null
                }
            }
            .toList()
    }

    fun ram(ctx: Context): RamInfo {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return RamInfo(mi.availMem, mi.totalMem)
    }

    /**
     * Asks Android to end the app's background processes (frees its cached RAM).
     * Android ignores this for the app currently on screen, and some phone makers
     * restrict it further, so treat it as a request, not a guarantee.
     */
    fun terminate(ctx: Context, pkg: String) {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        am.killBackgroundProcesses(pkg)
    }
}
