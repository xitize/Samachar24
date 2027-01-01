package com.kshitiz.samachar24

import com.kshitiz.samachar24.util.Pradesh
import org.junit.Assert.assertEquals
import org.junit.Test

class PradeshTest {

    private fun detect(title: String) = Pradesh.detectPradesh(newsItem("1", "Online Khabar", title))

    @Test
    fun ignoresPlaceNamesInsideOtherWords() {
        listOf("Flood danger rises", "Banker arrested", "दोबारा निर्वाचन हुने").forEach {
            assertEquals(it, Pradesh.ALL, detect(it))
        }
    }

    @Test
    fun matchesWholeWords() {
        assertEquals(Pradesh.LUMBINI, detect("Bus accident in Dang, two injured"))
        assertEquals(Pradesh.MADHESH, detect("बारा: कारखानामा आगलागी"))
        assertEquals(Pradesh.KOSHI, detect("प्रदेश १ को बजेट"))
    }

    @Test
    fun matchesPlaceNamesWithNepaliSuffixes() {
        assertEquals(Pradesh.GANDAKI, detect("पोखरामा पर्यटक बढे"))
        assertEquals(Pradesh.BAGMATI, detect("काठमाडौँबाट उडान"))
        assertEquals(Pradesh.MADHESH, detect("जनकपुरवासीलाई राहत"))
        assertEquals(Pradesh.KARNALI, detect("सुर्खेतसम्मको सडक"))
    }
}
