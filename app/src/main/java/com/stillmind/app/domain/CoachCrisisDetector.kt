package com.stillmind.app.domain

object CoachCrisisDetector {
    private val keywords = listOf(
        "suicide",
        "suicidal",
        "kill myself",
        "killing myself",
        "end my life",
        "want to die",
        "wanna die",
        "self-harm",
        "self harm",
        "selfharm",
        "hurt myself",
        "cut myself",
        "cutting myself",
        "no reason to live",
        "better off dead",
        "take my own life",
        "суицид",
        "самоубий",
        "покончить с собой",
        "покончу с собой",
        "хочу умереть",
        "хочу сдохнуть",
        "убить себя",
        "убью себя",
        "нет смысла жить",
        "не хочу жить",
        "самоповрежд",
        "порезать себя",
        "режу себя",
        "лучше бы я умер",
        "лучше сдохнуть",
        "selbstmord",
        "suizid",
        "mich umbringen",
        "mich umzubringen",
        "ich will sterben",
        "nicht mehr leben",
        "selbstverletzung",
        "mich ritzen",
        "mir das leben nehmen",
        "keinen sinn mehr zu leben",
        "самогуб",
        "покінчити з собою",
        "хочу померти",
        "вбити себе",
        "не хочу жити",
        "немає сенсу жити",
        "самопошкодж",
        "порізати себе",
        "краще б я помер",
    )

    fun containsCrisisSignal(text: String): Boolean {
        val normalized = normalize(text)
        if (normalized.isEmpty()) return false
        return keywords.any { keyword -> normalized.contains(keyword) }
    }

    fun normalize(text: String): String {
        return text.lowercase()
            .replace('ё', 'е')
            .replace(Regex("[^\\p{L}\\p{N}\\s-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
