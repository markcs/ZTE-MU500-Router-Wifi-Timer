package com.example

import com.example.scheduler.TimerScheduleCalculator
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerScheduleCalculatorTest {

  private val utc = TimeZone.getTimeZone("UTC")

  private fun epochUtc(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long {
    return Calendar.getInstance(utc).apply {
      set(Calendar.YEAR, year)
      set(Calendar.MONTH, monthZeroBased)
      set(Calendar.DAY_OF_MONTH, day)
      set(Calendar.HOUR_OF_DAY, hour)
      set(Calendar.MINUTE, minute)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
  }

  @Test
  fun exactTime_laterToday_schedulesForSameDay() {
    val now = epochUtc(2026, Calendar.DECEMBER, 29, 21, 15)
    val calc = TimerScheduleCalculator.computeNextExactTime(23, 0, nowMillis = now, timeZone = utc)

    assertFalse(calc.isTomorrow)
    assertEquals(epochUtc(2026, Calendar.DECEMBER, 29, 23, 0), calc.triggerAtMillis)
    assertEquals(105L * 60_000L, calc.remainingMillis)
  }

  @Test
  fun exactTime_alreadyPassedToday_automaticallyRollsToTomorrow() {
    val now = epochUtc(2026, Calendar.DECEMBER, 29, 23, 30)
    val calc = TimerScheduleCalculator.computeNextExactTime(23, 0, nowMillis = now, timeZone = utc)

    assertTrue(calc.isTomorrow)
    assertEquals(epochUtc(2026, Calendar.DECEMBER, 30, 23, 0), calc.triggerAtMillis)
  }

  @Test
  fun durationCountdown_calculatesHoursAndMinutes() {
    val now = epochUtc(2026, Calendar.DECEMBER, 29, 22, 0)
    val trigger = TimerScheduleCalculator.computeDurationTriggerMillis(hours = 1, minutes = 19, nowMillis = now)

    assertEquals(now + 79L * 60_000L, trigger)
    assertNull(TimerScheduleCalculator.computeDurationTriggerMillis(hours = 0, minutes = 0, nowMillis = now))
  }

  @Test
  fun formatCountdown_formatsZeroPaddedHhMmSs() {
    assertEquals("01:05:09", TimerScheduleCalculator.formatCountdown((3600 + 300 + 9) * 1000L))
    assertEquals("00:00:00", TimerScheduleCalculator.formatCountdown(0L))
  }

  @Test
  fun guardUntilDuration_addsPeriodAfterTimerExpiry() {
    val expiry = epochUtc(2026, Calendar.DECEMBER, 29, 23, 0)
    val guardEnd =
      TimerScheduleCalculator.computeGuardUntilDurationMillis(
        expiryMillis = expiry,
        durationHours = 2,
        durationMinutes = 30,
      )
    assertEquals(epochUtc(2026, Calendar.DECEMBER, 30, 1, 30), guardEnd)
    assertNull(TimerScheduleCalculator.computeGuardUntilDurationMillis(expiry, 0, 0))
  }

  @Test
  fun guardUntilSetTime_rollsToNextDayWhenEarlierThanExpiry() {
    val expiryNight = epochUtc(2026, Calendar.DECEMBER, 29, 23, 0)
    val guardEndMorning =
      TimerScheduleCalculator.computeGuardUntilTimeMillis(
        expiryMillis = expiryNight,
        hour24 = 7,
        minute = 0,
        timeZone = utc,
      )
    assertEquals(epochUtc(2026, Calendar.DECEMBER, 30, 7, 0), guardEndMorning)

    val expiryEarlyMorning = epochUtc(2026, Calendar.DECEMBER, 30, 1, 0)
    val guardEndSameMorning =
      TimerScheduleCalculator.computeGuardUntilTimeMillis(
        expiryMillis = expiryEarlyMorning,
        hour24 = 7,
        minute = 0,
        timeZone = utc,
      )
    assertEquals(epochUtc(2026, Calendar.DECEMBER, 30, 7, 0), guardEndSameMorning)
  }
}
