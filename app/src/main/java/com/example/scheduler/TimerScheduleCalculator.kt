package com.example.scheduler

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class ExactTimeCalculation(
  val triggerAtMillis: Long,
  val isTomorrow: Boolean,
  val remainingMillis: Long,
)

/**
 * Pure API-24-compatible date/time calculations for exact wall-clock and countdown scheduling.
 */
object TimerScheduleCalculator {

  fun computeNextExactTime(
    hour24: Int,
    minute: Int,
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
  ): ExactTimeCalculation {
    val target =
      Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, hour24.coerceIn(0, 23))
        set(Calendar.MINUTE, minute.coerceIn(0, 59))
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }

    var isTomorrow = false
    if (target.timeInMillis <= nowMillis) {
      target.add(Calendar.DAY_OF_YEAR, 1)
      isTomorrow = true
    }

    val triggerMillis = target.timeInMillis
    return ExactTimeCalculation(
      triggerAtMillis = triggerMillis,
      isTomorrow = isTomorrow,
      remainingMillis = (triggerMillis - nowMillis).coerceAtLeast(0L),
    )
  }

  fun computeDurationTriggerMillis(
    hours: Int,
    minutes: Int,
    nowMillis: Long = System.currentTimeMillis(),
  ): Long? {
    val totalMinutes = hours.coerceAtLeast(0).toLong() * 60L + minutes.coerceAtLeast(0).toLong()
    if (totalMinutes <= 0L) return null
    return nowMillis + totalMinutes * 60_000L
  }

  /**
   * Computes when the post-expiry Keep-Off Guard window ends for a duration after [expiryMillis].
   */
  fun computeGuardUntilDurationMillis(
    expiryMillis: Long,
    durationHours: Int,
    durationMinutes: Int,
  ): Long? {
    val totalMinutes =
      durationHours.coerceAtLeast(0).toLong() * 60L + durationMinutes.coerceAtLeast(0).toLong()
    if (totalMinutes <= 0L) return null
    return expiryMillis + totalMinutes * 60_000L
  }

  /**
   * Computes the next occurrence of [hour24]:[minute] strictly after [expiryMillis].
   * Automatically rolls to the next day if the target clock time is at or before [expiryMillis].
   */
  fun computeGuardUntilTimeMillis(
    expiryMillis: Long,
    hour24: Int,
    minute: Int,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): Long {
    return computeNextExactTime(
        hour24 = hour24,
        minute = minute,
        nowMillis = expiryMillis,
        timeZone = timeZone,
      )
      .triggerAtMillis
  }

  fun formatCountdown(remainingMillis: Long): String {
    val totalSeconds = (remainingMillis.coerceAtLeast(0L) + 999L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
  }

  fun formatShortDuration(remainingMillis: Long): String {
    val totalMinutes = ((remainingMillis.coerceAtLeast(0L) + 59_999L) / 60_000L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
      hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
      hours > 0 -> "${hours}h"
      else -> "${minutes.coerceAtLeast(1)}m"
    }
  }

  fun formatWallClockTime24(
    epochMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): String {
    val formatter = SimpleDateFormat("HH:mm", Locale.US).apply { this.timeZone = timeZone }
    return formatter.format(Date(epochMillis))
  }

  fun formatWallClockWithDay(
    epochMillis: Long,
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
  ): String {
    val timeStr = formatWallClockTime24(epochMillis, timeZone)
    val nowCal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
    val targetCal = Calendar.getInstance(timeZone).apply { timeInMillis = epochMillis }

    val sameDay =
      nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
        nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)

    val tomorrowCal =
      Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, 1)
      }
    val isTomorrow =
      tomorrowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
        tomorrowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)

    return when {
      sameDay -> "$timeStr Today"
      isTomorrow -> "$timeStr Tomorrow"
      else -> {
        val dateFmt = SimpleDateFormat("EEE, MMM d HH:mm", Locale.getDefault()).apply {
          this.timeZone = timeZone
        }
        dateFmt.format(Date(epochMillis))
      }
    }
  }

  fun formatTimestamp(
    epochMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): String {
    val fmt = SimpleDateFormat("HH:mm:ss", Locale.US).apply { this.timeZone = timeZone }
    return fmt.format(Date(epochMillis))
  }
}
