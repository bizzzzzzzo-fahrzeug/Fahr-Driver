package com.example.core

import java.util.Locale

data class AirportFlatRate(
    val code: String,
    val nameDe: String,
    val nameEn: String,
    val eur: Int
)

data class CityTariff(
    val cityId: String,
    val displayName: String,
    val effectiveLabel: String,
    val baseDayCents: Long,
    val baseNightCents: Long,
    val perKmDayCents: Long,
    val perKmNightCents: Long,
    val hasDistinctNightRate: Boolean,
    val hasDistinctNightBase: Boolean,
    val airportFlats: List<AirportFlatRate> = emptyList()
)

object TariffCatalog {
    val moenchengladbachAirportFlats = listOf(
        AirportFlatRate("DUS", "Düsseldorf Airport", "Düsseldorf Airport", 89),
        AirportFlatRate("NRN", "Airport Weeze", "Weeze Airport", 149),
        AirportFlatRate("CGN", "Köln/Bonn Airport", "Cologne/Bonn Airport", 159),
        AirportFlatRate("EIN", "Eindhoven Airport", "Eindhoven Airport", 219)
    )

    val all: Map<String, CityTariff> = mapOf(
        "moenchengladbach" to CityTariff(
            cityId = "moenchengladbach",
            displayName = "Mönchengladbach",
            effectiveLabel = "01.07.2024",
            baseDayCents = 380L,
            baseNightCents = 380L,
            perKmDayCents = 240L,
            perKmNightCents = 260L,
            hasDistinctNightRate = true,
            hasDistinctNightBase = false,
            airportFlats = moenchengladbachAirportFlats
        ),
        "duesseldorf" to CityTariff(
            cityId = "duesseldorf",
            displayName = "Düsseldorf",
            effectiveLabel = "01.05.2025",
            baseDayCents = 500L,
            baseNightCents = 500L,
            perKmDayCents = 270L,
            perKmNightCents = 270L,
            hasDistinctNightRate = false,
            hasDistinctNightBase = false
        ),
        "koeln" to CityTariff(
            cityId = "koeln",
            displayName = "Köln",
            effectiveLabel = "01.06.2026",
            baseDayCents = 490L,
            baseNightCents = 490L,
            perKmDayCents = 290L,
            perKmNightCents = 290L,
            hasDistinctNightRate = false,
            hasDistinctNightBase = false
        ),
        "neuss" to CityTariff(
            cityId = "neuss",
            displayName = "Neuss",
            effectiveLabel = "01.12.2024",
            baseDayCents = 390L,
            baseNightCents = 390L,
            perKmDayCents = 270L,
            perKmNightCents = 270L,
            hasDistinctNightRate = false,
            hasDistinctNightBase = false
        ),
        "viersen" to CityTariff(
            cityId = "viersen",
            displayName = "Viersen",
            effectiveLabel = "01.02.2025",
            baseDayCents = 470L,
            baseNightCents = 470L,
            perKmDayCents = 280L,
            perKmNightCents = 310L,
            hasDistinctNightRate = true,
            hasDistinctNightBase = false
        ),
        "krefeld" to CityTariff(
            cityId = "krefeld",
            displayName = "Krefeld",
            effectiveLabel = "Basisband / Base band",
            baseDayCents = 420L,
            baseNightCents = 470L,
            perKmDayCents = 270L,
            perKmNightCents = 270L,
            hasDistinctNightRate = false,
            hasDistinctNightBase = true
        )
    )

    fun forCity(cityId: String): CityTariff {
        val normalized = cityId.trim()
            .lowercase(Locale.ROOT)
            .replace("ä", "ae")
            .replace("ö", "oe")
            .replace("ü", "ue")
            .replace("ß", "ss")
            .replace(Regex("[\\s_-]+"), "")
        return all[normalized] ?: all.getValue("moenchengladbach")
    }

    fun formatEuro(cents: Long, language: AppLanguage): String {
        val eur = cents / 100.0
        return if (language == AppLanguage.DE) {
            String.format(Locale.GERMAN, "%.2f €", eur)
        } else {
            String.format(Locale.US, "€%.2f", eur)
        }
    }

    fun formatEuroCompact(cents: Long, language: AppLanguage): String {
        return if (cents % 100L == 0L) {
            val whole = cents / 100L
            if (language == AppLanguage.DE) "$whole €" else "€$whole"
        } else {
            formatEuro(cents, language)
        }
    }
}
