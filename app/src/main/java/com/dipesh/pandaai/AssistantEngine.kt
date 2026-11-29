package com.dipesh.pandaai

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A small offline assistant for common commands.
 *
 * This is intentionally not presented as a generative AI model. It works without
 * network access, subscriptions, API keys, or sending user messages off-device.
 * Replace or extend this interface when a secure model provider is configured.
 */
object AssistantEngine {

    fun reply(input: String): String {
        val message = input.trim()
        val normalized = message.lowercase(Locale.ROOT)

        if (message.isBlank()) return "Please type a message."

        return when {
            containsAny(normalized, "hello", "hi", "hey", "नमस्ते", "नमस्कार", "हेलो", "नमस्कार") ->
                "Hello! I'm Panda AI. I can help with basic offline commands. What would you like to do?"

            containsAny(normalized, "how are you", "तुम कैसे हो", "कैसे हो", "तिमीलाई कस्तो छ", "सन्चै") ->
                "I'm running well and ready to help. धन्यवाद! What can I do for you?"

            containsAny(normalized, "your name", "who are you", "तुम कौन हो", "तिम्रो नाम") ->
                "I'm Panda AI, your personal assistant app. This version uses a small offline command engine."

            containsAny(normalized, "what can you do", "help", "म के गर्न सक्छु", "क्या कर सकते हो", "मदद") ->
                "I can respond to greetings, tell you the current date and time, explain this app's features, and work offline. A full generative AI model is not connected yet."

            containsAny(normalized, "time", "समय", "बजे") ->
                "The current device time is " + SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()) + "."

            containsAny(normalized, "date", "today", "मिति", "आज की तारीख", "आजको मिति") ->
                "Today's device date is " + SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(Date()) + "."

            containsAny(normalized, "camera", "कैमरा", "क्यामेरा") ->
                "Tap the Camera button and grant camera permission when Android asks. The preview stays on your device in this version."

            containsAny(normalized, "voice", "microphone", "mic", "आवाज", "बोल") ->
                "Tap the microphone button, allow microphone permission, and speak. Android speech recognition will place the recognized words in the message box."

            containsAny(normalized, "thank", "धन्यवाद", "धन्यबाद", "शुक्रिया") ->
                "You're welcome! I'm here whenever you need basic offline assistance."

            else ->
                "I received: \"$message\"\n\nI'm currently in offline assistant mode, so I can't generate an intelligent answer to every question yet. A secure AI model connection is the next major upgrade."
        }
    }

    private fun containsAny(text: String, vararg terms: String): Boolean =
        terms.any { term ->
            if (term.length <= 4 && term.all { it.code < 128 }) {
                Regex("""\\b${Regex.escape(term)}\\b""").containsMatchIn(text)
            } else {
                text.contains(term)
            }
        }
}
