package com.reqtree.ui.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

object Format {
    private val zone = ZoneId.systemDefault()
    private val date = DateTimeFormatter.ofPattern("MMM d, yyyy").withZone(zone)
    private val dateTime = DateTimeFormatter.ofPattern("MMM d, yyyy 'at' h:mm a").withZone(zone)
    private val time = DateTimeFormatter.ofPattern("h:mm a").withZone(zone)
    private val day = DateTimeFormatter.ofPattern("MMM d")

    fun date(ms: Long): String = date.format(Instant.ofEpochMilli(ms))
    fun dateTime(ms: Long): String = dateTime.format(Instant.ofEpochMilli(ms))
    fun day(d: LocalDate): String = day.format(d)

    /** "just now", "5 min ago", "yesterday at 3:10 PM", "Mar 4, 2026" */
    fun relative(ms: Long, now: Long = System.currentTimeMillis()): String {
        val diff = now - ms
        val today = LocalDate.now(zone)
        val then = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        return when {
            diff < TimeUnit.MINUTES.toMillis(1) -> "just now"
            diff < TimeUnit.HOURS.toMillis(1) -> "${diff / 60_000} min ago"
            then == today -> "today at ${time.format(Instant.ofEpochMilli(ms))}"
            then == today.minusDays(1) -> "yesterday at ${time.format(Instant.ofEpochMilli(ms))}"
            diff < TimeUnit.DAYS.toMillis(7) -> "${TimeUnit.MILLISECONDS.toDays(diff)} days ago"
            else -> date(ms)
        }
    }

    fun plural(n: Int, one: String, many: String = pluralOf(one)) = "$n ${if (n == 1) one else many}"

    /** English plural for the nouns this app counts (entry, activity, service, folder...). */
    private fun pluralOf(word: String): String = when {
        word.endsWith("y") && word.length > 1 && word[word.length - 2] !in "aeiou" -> word.dropLast(1) + "ies"
        word.endsWith("s") || word.endsWith("sh") || word.endsWith("ch") || word.endsWith("x") -> word + "es"
        else -> word + "s"
    }

    fun greeting(now: Long = System.currentTimeMillis()): String = when (Instant.ofEpochMilli(now).atZone(zone).hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }
}
