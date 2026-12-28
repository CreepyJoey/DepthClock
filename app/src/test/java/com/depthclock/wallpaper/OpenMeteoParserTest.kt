package com.depthclock.wallpaper

import com.depthclock.wallpaper.data.weather.OpenMeteoParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class OpenMeteoParserTest {

    @Test
    fun parsesForecastAndFormatsUnits() {
        val sampleJson = """
            {
              "latitude": 51.5,
              "longitude": -0.12,
              "current": {
                "time": "2026-12-28T14:00",
                "temperature_2m": 10.0,
                "weather_code": 2
              }
            }
        """.trimIndent()

        val snap = OpenMeteoParser.parseForecast(sampleJson, "London", 123456L)
        assertNotNull(snap)
        assertEquals("London", snap!!.cityName)
        assertEquals("Partly Cloudy", snap.conditionLabel())
        assertEquals("10°C", snap.formatTemperature(useFahrenheit = false))
        assertEquals("50°F", snap.formatTemperature(useFahrenheit = true))
    }

    @Test
    fun parsesGeocodingCityResults() {
        val sampleGeo = """
            {
              "results": [
                {
                  "name": "Tokyo",
                  "country": "Japan",
                  "admin1": "Tokyo",
                  "latitude": 35.6895,
                  "longitude": 139.69171
                }
              ]
            }
        """.trimIndent()

        val results = OpenMeteoParser.parseGeocoding(sampleGeo)
        assertEquals(1, results.size)
        assertEquals("Tokyo, Tokyo, Japan", results.first().displayLabel)
    }
}
