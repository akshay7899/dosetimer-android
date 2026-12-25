package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object TimeUtils {
  const val MILLIS_PER_MINUTE = 60_000L

  /** PRD Section 4: 12-hour waking-day suggested starting intervals (always editable). */
  val FREQUENCY_PRESETS = listOf(
    2 to 360, // 2 times/day -> 6 hours
    4 to 180, // 4 times/day -> 3 hours
    6 to 120  // 6 times/day -> 2 hours
  )

  fun suggestedIntervalMinutes(frequencyPerDay: Int): Int? = when (frequencyPerDay) {
    2 -> 360
    4 -> 180
    6 -> 120
    else -> null
  }

  /** Exact core PRD rule: nextDueAt = tapTimestamp + intervalMinutes * 60_000L */
  fun calculateNextDueAt(fromTimestampMillis: Long, intervalMinutes: Int): Long {
    require(intervalMinutes > 0) { "Interval must be greater than 0 minutes" }
    return fromTimestampMillis + intervalMinutes * MILLIS_PER_MINUTE
  }

  /** Deterministic collision-free base ID for a medicine's alarm and notification. */
  fun allocateAlarmId(medicineId: Long): Int {
    val safeId = (medicineId and 0x0FFFFFFFL).toInt()
    return 100 + safeId * 10
  }

  fun formatInterval(intervalMinutes: Int): String {
    val hours = intervalMinutes / 60
    val mins = intervalMinutes % 60
    return when {
      hours > 0 && mins > 0 -> "${hours}h ${mins}m"
      hours > 0 -> "${hours}h"
      else -> "${mins}m"
    }
  }

  fun formatFrequency(frequencyPerDay: Int): String = when {
    frequencyPerDay <= 0 -> "Custom"
    frequencyPerDay == 1 -> "1x/day"
    else -> "${frequencyPerDay}x/day"
  }

  fun formatTime(millis: Long): String {
    val sdf = SimpleDateFormat("h:mm a", Locale.getDefault())
    return sdf.format(Date(millis))
  }

  fun formatDateAndTime(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    return when {
      isSameDay(millis, nowMillis) -> "Today, ${formatTime(millis)}"
      isYesterday(millis, nowMillis) -> "Yesterday, ${formatTime(millis)}"
      isTomorrow(millis, nowMillis) -> "Tomorrow, ${formatTime(millis)}"
      else -> {
        val sdf = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
        sdf.format(Date(millis))
      }
    }
  }

  fun formatDayHeading(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    return when {
      isSameDay(millis, nowMillis) -> "Today"
      isYesterday(millis, nowMillis) -> "Yesterday"
      else -> {
        val sdf = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
        sdf.format(Date(millis))
      }
    }
  }

  fun formatRelativeCountdown(targetMillis: Long, nowMillis: Long): String {
    val diff = targetMillis - nowMillis
    val absDiff = abs(diff)
    val totalMinutes = absDiff / MILLIS_PER_MINUTE
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60

    return when {
      diff in -59_999L..0L -> "due now"
      diff > 0L && absDiff < MILLIS_PER_MINUTE -> "in < 1m"
      diff > 0L && hours > 0 -> if (minutes > 0) "in ${hours}h ${minutes}m" else "in ${hours}h"
      diff > 0L -> "in ${minutes}m"
      hours > 0 -> if (minutes > 0) "${hours}h ${minutes}m overdue" else "${hours}h overdue"
      else -> "${minutes.coerceAtLeast(1)}m overdue"
    }
  }

  fun dayKey(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    return sdf.format(Date(millis))
  }

  fun computeInitialTimeMillis(hourOfDay: Int, minute: Int, nowMillis: Long = System.currentTimeMillis()): Long {
    val cal = Calendar.getInstance().apply {
      timeInMillis = nowMillis
      set(Calendar.HOUR_OF_DAY, hourOfDay)
      set(Calendar.MINUTE, minute)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    if (cal.timeInMillis <= nowMillis) {
      cal.add(Calendar.DAY_OF_YEAR, 1)
    }
    return cal.timeInMillis
  }

  fun isSameDay(a: Long, b: Long): Boolean {
    val calA = Calendar.getInstance().apply { timeInMillis = a }
    val calB = Calendar.getInstance().apply { timeInMillis = b }
    return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
      calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
  }

  private fun isYesterday(target: Long, now: Long): Boolean {
    val calTarget = Calendar.getInstance().apply { timeInMillis = target }
    val calYesterday = Calendar.getInstance().apply {
      timeInMillis = now
      add(Calendar.DAY_OF_YEAR, -1)
    }
    return calTarget.get(Calendar.YEAR) == calYesterday.get(Calendar.YEAR) &&
      calTarget.get(Calendar.DAY_OF_YEAR) == calYesterday.get(Calendar.DAY_OF_YEAR)
  }

  private fun isTomorrow(target: Long, now: Long): Boolean {
    val calTarget = Calendar.getInstance().apply { timeInMillis = target }
    val calTomorrow = Calendar.getInstance().apply {
      timeInMillis = now
      add(Calendar.DAY_OF_YEAR, 1)
    }
    return calTarget.get(Calendar.YEAR) == calTomorrow.get(Calendar.YEAR) &&
      calTarget.get(Calendar.DAY_OF_YEAR) == calTomorrow.get(Calendar.DAY_OF_YEAR)
  }
}
