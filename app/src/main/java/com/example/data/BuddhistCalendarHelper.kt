package com.example.data

import android.icu.util.ChineseCalendar
import java.util.Calendar

data class BuddhistDayInfo(
    val gregorianYear: Int,
    val gregorianMonthOneBased: Int,
    val gregorianDay: Int,
    val buddhistEraYear: Int,
    val ganZhiYear: String,
    val lunarMonth: Int,
    val lunarDay: Int,
    val isLeapMonth: Boolean,
    val lunarMonthLabel: String,
    val lunarDayShortLabel: String,
    val holyDayTwoChar: String?,
    val holyDayShort: String?,
    val holyDayFull: String?,
    val isTenZhaiDay: Boolean,
    val isShuoWang: Boolean
) {
    /**
     * Selective, uncluttered sub-label for the monthly calendar grid:
     * - Major Buddhas/Bodhisattvas holy days -> crisp 2-char label (e.g. "浴佛", "观音", "成道")
     * - Shuo / Wang (Lunar 1st or 15th) -> lunar month name (e.g. "冬月") or "十五"
     * - Ten Vegetarian Days (十斋日) -> single serene character "斋"
     * - Ordinary days -> null (pure negative space so important observances stand out)
     */
    val selectiveCellLabel: String?
        get() = when {
            holyDayTwoChar != null -> holyDayTwoChar
            lunarDay == 1 -> lunarMonthLabel
            lunarDay == 15 -> "十五"
            isTenZhaiDay -> "斋"
            else -> null
        }

    /**
     * Complete descriptive line shown when selecting any date on the calendar.
     */
    val fullSummary: String
        get() = buildString {
            append("佛历 ${buddhistEraYear} 年 · 农历${lunarMonthLabel}${lunarDayShortLabel}")
            if (holyDayFull != null) {
                append(" · ")
                append(holyDayFull)
            }
            if (isTenZhaiDay) {
                append(" · 十斋日")
            }
        }
}

/**
 * Offline Han Chinese Buddhist & Lunar Calendar calculator backed by Android's ICU ChineseCalendar.
 * Computes Buddhist Era (CE + 544), Lunar dates, Shuo/Wang, Ten Vegetarian Days (十斋日),
 * 17 major Buddhist commemoration days, and upcoming observance lookahead with zero network calls.
 */
object BuddhistCalendarHelper {

    private data class HolyDayEntry(
        val twoChar: String,
        val shortTitle: String,
        val fullTitle: String
    )

    private val heavenlyStems = arrayOf("甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸")
    private val earthlyBranches = arrayOf("子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥")

    private val lunarMonthNames = arrayOf(
        "正月", "二月", "三月", "四月", "五月", "六月",
        "七月", "八月", "九月", "十月", "冬月", "腊月"
    )

    private val lunarDayNames = arrayOf(
        "初一", "初二", "初三", "初四", "初五", "初六", "初七", "初八", "初九", "初十",
        "十一", "十二", "十三", "十四", "十五", "十六", "十七", "十八", "十九", "二十",
        "廿一", "廿二", "廿三", "廿四", "廿五", "廿六", "廿七", "廿八", "廿九", "三十"
    )

    fun getBuddhistEraYear(gregorianYear: Int): Int = gregorianYear + 544

    fun getDayInfo(year: Int, monthZeroBased: Int, dayOfMonth: Int): BuddhistDayInfo {
        val gregCal = Calendar.getInstance().apply {
            clear()
            set(year, monthZeroBased, dayOfMonth, 12, 0, 0)
        }
        val millis = gregCal.timeInMillis

        val chineseCal = ChineseCalendar().apply {
            timeInMillis = millis
        }

        val cycleYear = chineseCal.get(ChineseCalendar.YEAR)
        val stemIdx = ((cycleYear - 1) % 10 + 10) % 10
        val branchIdx = ((cycleYear - 1) % 12 + 12) % 12
        val ganZhi = "${heavenlyStems[stemIdx]}${earthlyBranches[branchIdx]}年"

        val lunarMonthZero = chineseCal.get(ChineseCalendar.MONTH).coerceIn(0, 11)
        val lunarMonth = lunarMonthZero + 1
        val lunarDay = chineseCal.get(ChineseCalendar.DAY_OF_MONTH).coerceIn(1, 30)
        val isLeap = chineseCal.get(ChineseCalendar.IS_LEAP_MONTH) == 1

        val daysInCurrentLunarMonth = computeLunarMonthLength(millis, lunarDay)

        val monthPrefix = if (isLeap) "闰" else ""
        val lunarMonthLabel = "$monthPrefix${lunarMonthNames[lunarMonthZero]}"
        val lunarDayShort = lunarDayNames[lunarDay - 1]

        val holyEntry = if (!isLeap) {
            resolveBuddhistHolyDay(lunarMonth, lunarDay, daysInCurrentLunarMonth)
        } else {
            null
        }

        // Ten Vegetarian Days (《地藏经》十斋日):
        // 1, 8, 14, 15, 18, 23, 24, and last 3 days of the lunar month (28,29,30 for 30-day; 27,28,29 for 29-day)
        val isFixedZhai = lunarDay == 1 || lunarDay == 8 || lunarDay == 14 ||
            lunarDay == 15 || lunarDay == 18 || lunarDay == 23 || lunarDay == 24
        val isMonthEndZhai = lunarDay >= (daysInCurrentLunarMonth - 2)
        val isTenZhai = isFixedZhai || isMonthEndZhai

        return BuddhistDayInfo(
            gregorianYear = year,
            gregorianMonthOneBased = monthZeroBased + 1,
            gregorianDay = dayOfMonth,
            buddhistEraYear = getBuddhistEraYear(year),
            ganZhiYear = ganZhi,
            lunarMonth = lunarMonth,
            lunarDay = lunarDay,
            isLeapMonth = isLeap,
            lunarMonthLabel = lunarMonthLabel,
            lunarDayShortLabel = lunarDayShort,
            holyDayTwoChar = holyEntry?.twoChar,
            holyDayShort = holyEntry?.shortTitle,
            holyDayFull = holyEntry?.fullTitle,
            isTenZhaiDay = isTenZhai,
            isShuoWang = lunarDay == 1 || lunarDay == 15
        )
    }

    /** A short date-free hint so the journal doesn't repeat the selected day's lunar date. */
    fun getNextObservanceHint(year: Int, monthZeroBased: Int, dayOfMonth: Int): String? {
        val today = getDayInfo(year, monthZeroBased, dayOfMonth)
        if (today.holyDayFull != null || today.isTenZhaiDay) return null

        // Look ahead up to 15 days for the next holy day or Ten-Zhai observance
        val probeCal = Calendar.getInstance().apply {
            clear()
            set(year, monthZeroBased, dayOfMonth, 12, 0, 0)
        }
        for (offset in 1..15) {
            probeCal.add(Calendar.DAY_OF_MONTH, 1)
            val nextInfo = getDayInfo(
                probeCal.get(Calendar.YEAR),
                probeCal.get(Calendar.MONTH),
                probeCal.get(Calendar.DAY_OF_MONTH)
            )
            if (nextInfo.holyDayShort != null) {
                val whenStr = if (offset == 1) "明日" else "${offset}日后"
                return "${whenStr}${nextInfo.holyDayShort}"
            }
            if (nextInfo.isTenZhaiDay) {
                val whenStr = if (offset == 1) "明日" else "${offset}日后"
                return "${whenStr}十斋"
            }
        }
        return null
    }

    private fun computeLunarMonthLength(currentNoonMillis: Long, currentLunarDay: Int): Int {
        val probe = ChineseCalendar()
        val offsetTo30 = 30 - currentLunarDay
        if (offsetTo30 == 0) return 30
        probe.timeInMillis = currentNoonMillis + offsetTo30 * 86_400_000L
        return if (probe.get(ChineseCalendar.DAY_OF_MONTH) == 30) 30 else 29
    }

    private fun resolveBuddhistHolyDay(
        lunarMonth: Int,
        lunarDay: Int,
        monthLength: Int
    ): HolyDayEntry? {
        val isLastDayOfMonth = lunarDay == monthLength
        return when {
            lunarMonth == 1 && lunarDay == 1 -> HolyDayEntry("弥勒", "弥勒诞", "弥勒菩萨圣诞")
            lunarMonth == 2 && lunarDay == 8 -> HolyDayEntry("出家", "释迦出家", "释迦牟尼佛出家日")
            lunarMonth == 2 && lunarDay == 15 -> HolyDayEntry("涅槃", "佛涅槃", "释迦牟尼佛涅槃日")
            lunarMonth == 2 && lunarDay == 19 -> HolyDayEntry("观音", "观音诞", "观世音菩萨圣诞")
            lunarMonth == 2 && lunarDay == 21 -> HolyDayEntry("普贤", "普贤诞", "普贤菩萨圣诞")
            lunarMonth == 4 && lunarDay == 4 -> HolyDayEntry("文殊", "文殊诞", "文殊菩萨圣诞")
            lunarMonth == 4 && lunarDay == 8 -> HolyDayEntry("浴佛", "浴佛节", "释迦牟尼佛圣诞（浴佛节）")
            lunarMonth == 6 && lunarDay == 3 -> HolyDayEntry("韦驮", "韦驮诞", "韦驮菩萨圣诞")
            lunarMonth == 6 && lunarDay == 19 -> HolyDayEntry("成道", "观音成道", "观世音菩萨成道日")
            lunarMonth == 7 && lunarDay == 13 -> HolyDayEntry("势至", "势至诞", "大势至菩萨圣诞")
            lunarMonth == 7 && lunarDay == 15 -> HolyDayEntry("盂兰", "欢喜日", "佛欢喜日（盂兰盆节）")
            lunarMonth == 7 && isLastDayOfMonth -> HolyDayEntry("地藏", "地藏诞", "地藏王菩萨圣诞")
            lunarMonth == 9 && lunarDay == 19 -> HolyDayEntry("观音", "观音出家", "观世音菩萨出家日")
            lunarMonth == 9 && isLastDayOfMonth -> HolyDayEntry("药师", "药师诞", "药师琉璃光如来圣诞")
            lunarMonth == 11 && lunarDay == 17 -> HolyDayEntry("弥陀", "弥陀诞", "阿弥陀佛圣诞")
            lunarMonth == 12 && lunarDay == 8 -> HolyDayEntry("成道", "成道日", "释迦牟尼佛成道日（腊八）")
            lunarMonth == 12 && lunarDay == 29 -> HolyDayEntry("华严", "华严诞", "华严菩萨圣诞")
            else -> null
        }
    }
}
