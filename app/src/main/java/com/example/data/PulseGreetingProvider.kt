package com.example.data

import java.util.Calendar
import java.util.TimeZone

data class HeaderGreeting(
    val greeting: String,
    val checkInSentence: String
)

object PulseGreetingProvider {

    val checkInSentences: List<String> = listOf(
        "How is your pace feeling today?",
        "Notice which apps give energy back.",
        "A few mindful pauses reshape your day.",
        "Check in before the next quick tap.",
        "Your attention is yours to steer.",
        "Quiet hours start with one small choice.",
        "See what pulled your focus most.",
        "Short breaks keep your mind clear.",
        "Take a breath between screen sessions.",
        "Notice patterns, not just total minutes.",
        "Let the calmest apps lead your day.",
        "Spot your natural peak focus hours.",
        "Small shifts add up across the week.",
        "Leave room for offline moments today.",
        "Catch autopilot scrolling early on.",
        "See where your longest focus lives.",
        "Protect the quiet edge of your evening.",
        "Every unlock tells part of the story.",
        "Give your eyes a moment off screen.",
        "Balance quick checks with deeper rest.",
        "Track your rhythm without judging it.",
        "Notice what triggers quick app hops.",
        "Steady habits beat strict rules.",
        "Keep the evening wind-down gentle.",
        "Look at how your mornings usually start.",
        "One calm hour changes the whole curve.",
        "Notice when you reach out of habit.",
        "Celebrate longer stretches away from noise.",
        "Pick intention over reflex next pickup.",
        "See which apps earn their screen time.",
        "A softer screen pace starts right now.",
        "Notice how your focus shifts by hour.",
        "Give tonight a calmer closing chapter.",
        "Slow down the loop before bedtime.",
        "Stay curious about your daily rhythm.",
        "Make space for an unhurried afternoon.",
        "Trade a few quick checks for stillness.",
        "Check how today compares with yesterday.",
        "Keep your best hours for real priorities.",
        "End the day lighter than it started."
    )

    fun greetingForHour(hourOfDay: Int): String {
        return when (hourOfDay) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good night"
        }
    }

    fun currentGreeting(
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): HeaderGreeting {
        val calendar = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMs
        }
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        val fourHourBlock = (nowMs + timeZone.getOffset(nowMs)) / (4L * 3_600_000L)
        val tzHash = timeZone.id.hashCode().toLong()
        val rawIndex = fourHourBlock * 17L + tzHash * 31L
        val count = checkInSentences.size
        val index = ((rawIndex % count) + count).toInt() % count
        return HeaderGreeting(
            greeting = greetingForHour(hour),
            checkInSentence = checkInSentences[index]
        )
    }
}
