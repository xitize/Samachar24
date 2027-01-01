package com.kshitiz.samachar24.util

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/**
 * Lightweight Bikram Sambat (BS) date converter for contemporary dates (BS 2076–2087 / AD 2019–2031).
 */
object NepaliDateConverter {

    private val bsMonths = arrayOf(
        "वैशाख", "जेठ", "असार", "साउन", "भदौ", "असोज",
        "कात्तिक", "मंसिर", "पुस", "माघ", "फागुन", "चैत"
    )

    private val nepaliDigits = charArrayOf('०', '१', '२', '३', '४', '५', '६', '७', '८', '९')

    // Days in each BS month [Baisakh..Chaitra]
    private val bsMonthDays = mapOf(
        2076 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2077 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 29, 31),
        2078 to intArrayOf(31, 31, 31, 32, 31, 31, 30, 29, 30, 29, 30, 30),
        2079 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30),
        2080 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 29, 30, 30),
        2081 to intArrayOf(31, 31, 32, 32, 31, 30, 30, 30, 29, 30, 30, 30),
        2082 to intArrayOf(31, 31, 32, 31, 31, 30, 30, 30, 29, 30, 30, 30),
        2083 to intArrayOf(31, 31, 32, 31, 31, 30, 30, 30, 29, 30, 30, 30),
        2084 to intArrayOf(31, 31, 32, 31, 31, 30, 30, 30, 29, 30, 30, 30),
        2085 to intArrayOf(31, 32, 31, 32, 30, 31, 30, 30, 29, 30, 30, 30),
        2086 to intArrayOf(31, 32, 31, 32, 31, 30, 30, 30, 29, 30, 30, 30),
        2087 to intArrayOf(31, 31, 32, 31, 31, 31, 30, 29, 30, 29, 30, 30)
    )

    // Reference anchor: 2020-04-13 AD == 2077-01-01 BS (Baisakh 1, 2077)
    private const val REF_AD_YEAR = 2020
    private const val REF_AD_MONTH = Calendar.APRIL
    private const val REF_AD_DAY = 13
    private const val REF_BS_YEAR = 2077

    private val monthNumbers = listOf(
        listOf("वैशाख", "बैशाख"), listOf("जेठ", "जेष्ठ"), listOf("असार", "आषाढ"), listOf("साउन", "श्रावण"),
        listOf("भदौ", "भाद्र"), listOf("असोज", "आश्विन"), listOf("कात्तिक", "कार्तिक"), listOf("मंसिर", "मङ्सिर"),
        listOf("पुस", "पुष", "पौष"), listOf("माघ"), listOf("फागुन", "फाल्गुन"), listOf("चैत", "चैत्र")
    ).flatMapIndexed { index, names -> names.map { it to index } }.toMap()

    fun toLatinDigits(text: String): String =
        text.map { ch -> if (ch in nepaliDigits) '0' + nepaliDigits.indexOf(ch) else ch }.joinToString("")

    /** Converts a BS date as outlets write it, such as २०८३ पुष १७, to `yyyy-MM-dd`. Null if it isn't a date. */
    fun toAdDate(year: String, month: String, day: String): String? {
        val bsYear = toLatinDigits(year).toIntOrNull()?.takeIf { it >= REF_BS_YEAR } ?: return null
        val bsMonth = monthNumbers[month] ?: return null
        val bsDay = toLatinDigits(day).toIntOrNull() ?: return null
        val monthLengths = bsMonthDays[bsYear] ?: return null
        if (bsDay !in 1..monthLengths[bsMonth]) return null

        val daysFromReference = (REF_BS_YEAR until bsYear).sumOf { bsMonthDays.getValue(it).sum() } +
            monthLengths.take(bsMonth).sum() + bsDay - 1
        val date = GregorianCalendar(REF_AD_YEAR, REF_AD_MONTH, REF_AD_DAY)
        date.add(Calendar.DAY_OF_MONTH, daysFromReference)
        return String.format(
            Locale.ROOT, "%04d-%02d-%02d",
            date[Calendar.YEAR], date[Calendar.MONTH] + 1, date[Calendar.DAY_OF_MONTH]
        )
    }

    fun toNepaliDigits(number: Int): String {
        return number.toString().map { ch ->
            if (ch in '0'..'9') nepaliDigits[ch - '0'] else ch
        }.joinToString("")
    }

    fun getTodayBsString(): String {
        val nepalTz = TimeZone.getTimeZone("Asia/Kathmandu")
        val now = Calendar.getInstance(nepalTz).apply {
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val ref = Calendar.getInstance(nepalTz).apply {
            set(REF_AD_YEAR, REF_AD_MONTH, REF_AD_DAY, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val diffDays = ((now.timeInMillis - ref.timeInMillis) / (24L * 60L * 60L * 1000L)).toInt()
        if (diffDays < 0) return ""

        var bsYear = REF_BS_YEAR
        var bsMonth = 0
        var bsDay = 1
        var remaining = diffDays

        while (remaining > 0) {
            val monthLengths = bsMonthDays[bsYear] ?: return ""
            val daysInMonth = monthLengths[bsMonth]
            if (remaining >= daysInMonth - bsDay + 1) {
                remaining -= (daysInMonth - bsDay + 1)
                bsDay = 1
                bsMonth++
                if (bsMonth >= 12) {
                    bsMonth = 0
                    bsYear++
                }
            } else {
                bsDay += remaining
                remaining = 0
            }
        }

        return "${bsMonths[bsMonth]} ${toNepaliDigits(bsDay)}, ${toNepaliDigits(bsYear)}"
    }
}
