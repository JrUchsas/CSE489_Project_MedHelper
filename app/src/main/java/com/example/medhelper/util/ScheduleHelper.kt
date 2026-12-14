package com.example.medhelper.util

import java.util.Calendar
import java.util.Locale
import java.util.regex.Pattern

enum class TimeSlot(
    val label: String,
    val defaultHour: Int,
    val defaultMinute: Int
) {
    MORNING("Morning", 8, 0),
    NOON("Noon", 13, 0),
    NIGHT("Night", 21, 0)
}

enum class MedFrequency(
    val label: String,
    val chipLabel: String,
    val dosesPerDay: Int,
    val defaultSlots: Set<TimeSlot>
) {
    ONCE_DAILY("Once Daily", "Once Daily", 1, setOf(TimeSlot.MORNING)),
    TWICE_DAILY("Twice Daily", "Twice Daily", 2, setOf(TimeSlot.MORNING, TimeSlot.NIGHT)),
    THREE_TIMES("Three Times Daily", "Three Times", 3, setOf(TimeSlot.MORNING, TimeSlot.NOON, TimeSlot.NIGHT)),
    WEEKLY("Weekly", "Weekly", 1, setOf(TimeSlot.MORNING))
}

object ScheduleHelper {

    fun formatTime12h(hour24: Int, minute: Int): String {
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", hour12, minute, amPm)
    }

    fun targetDosesPerDay(schedule: String): Int {
        val norm = schedule.trim().lowercase()
        if (norm.isEmpty()) return 1

        val keywordCount = when {
            norm.contains("three times") ||
                norm.contains("3 times") ||
                norm.contains("thrice") ||
                norm.contains("every 8 hour") -> 3
            norm.contains("twice") ||
                norm.contains("two times") ||
                norm.contains("2 times") ||
                norm.contains("every 12 hour") -> 2
            else -> 1
        }

        val slotHits = buildSet {
            if (norm.contains("morning")) add(TimeSlot.MORNING)
            if (norm.contains("noon") || norm.contains("afternoon")) add(TimeSlot.NOON)
            if (norm.contains("night") || norm.contains("evening") || norm.contains("bedtime")) add(TimeSlot.NIGHT)
        }.size

        val explicitTimes = extractAllTimes(schedule).size
        return maxOf(keywordCount, slotHits, minOf(explicitTimes, 3)).coerceIn(1, 3)
    }

    fun parseFrequency(schedule: String): MedFrequency {
        val norm = schedule.trim().lowercase()
        return when {
            norm.contains("weekly") -> MedFrequency.WEEKLY
            targetDosesPerDay(norm) >= 3 -> MedFrequency.THREE_TIMES
            targetDosesPerDay(norm) == 2 -> MedFrequency.TWICE_DAILY
            else -> MedFrequency.ONCE_DAILY
        }
    }

    fun parseSlots(schedule: String, fallbackFrequency: MedFrequency = parseFrequency(schedule)): Set<TimeSlot> {
        val norm = schedule.trim().lowercase()
        val parsed = buildSet {
            if (norm.contains("morning")) add(TimeSlot.MORNING)
            if (norm.contains("noon") || norm.contains("afternoon")) add(TimeSlot.NOON)
            if (norm.contains("night") || norm.contains("evening") || norm.contains("bedtime")) add(TimeSlot.NIGHT)
        }
        return parsed.ifEmpty { fallbackFrequency.defaultSlots }
    }

    fun extractAllTimes(schedule: String): List<Pair<Int, Int>> {
        val normalized = schedule.trim().lowercase()
        if (normalized.isEmpty()) return emptyList()

        val found = LinkedHashSet<Pair<Int, Int>>()
        val amPmMatcher = Pattern.compile("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)").matcher(normalized)
        while (amPmMatcher.find()) {
            val rawHour = amPmMatcher.group(1)?.toIntOrNull() ?: continue
            val minute = amPmMatcher.group(2)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            val amPm = amPmMatcher.group(3)
            val hour24 = when (amPm) {
                "am" -> if (rawHour == 12) 0 else rawHour.coerceIn(0, 23)
                "pm" -> if (rawHour == 12) 12 else (rawHour + 12).coerceIn(0, 23)
                else -> rawHour.coerceIn(0, 23)
            }
            found.add(hour24 to minute)
        }

        if (found.isEmpty()) {
            val colonMatcher = Pattern.compile("(\\d{1,2}):(\\d{2})").matcher(normalized)
            while (colonMatcher.find()) {
                val hour24 = colonMatcher.group(1)?.toIntOrNull()?.coerceIn(0, 23) ?: continue
                val minute = colonMatcher.group(2)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
                found.add(hour24 to minute)
            }
        }
        return found.toList()
    }

    fun parseSlotTimes(schedule: String, slots: Set<TimeSlot>): Map<TimeSlot, Pair<Int, Int>> {
        val ordered = TimeSlot.entries.filter { it in slots }
        val defaults = mutableMapOf(
            TimeSlot.MORNING to (TimeSlot.MORNING.defaultHour to TimeSlot.MORNING.defaultMinute),
            TimeSlot.NOON to (TimeSlot.NOON.defaultHour to TimeSlot.NOON.defaultMinute),
            TimeSlot.NIGHT to (TimeSlot.NIGHT.defaultHour to TimeSlot.NIGHT.defaultMinute)
        )
        val extracted = extractAllTimes(schedule)
        ordered.forEachIndexed { idx, slot ->
            extracted.getOrNull(idx)?.let { defaults[slot] = it }
        }
        return defaults
    }

    fun formatSchedule(
        frequency: MedFrequency,
        slots: Set<TimeSlot>,
        slotTimes: Map<TimeSlot, Pair<Int, Int>> = emptyMap(),
        fallbackTimeLabel: String? = null
    ): String {
        val orderedSlots = TimeSlot.entries.filter { it in slots }
        if (orderedSlots.isEmpty()) {
            return if (!fallbackTimeLabel.isNullOrBlank()) "${frequency.label} ($fallbackTimeLabel)" else frequency.label
        }

        val slotDetails = orderedSlots.joinToString(", ") { slot ->
            val t = slotTimes[slot] ?: (slot.defaultHour to slot.defaultMinute)
            "${slot.label} ${formatTime12h(t.first, t.second)}"
        }
        return "${frequency.label} • $slotDetails"
    }

    fun startOfTodayMillis(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
