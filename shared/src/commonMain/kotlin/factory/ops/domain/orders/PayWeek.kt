package factory.ops.domain.orders

object PayWeek {
    fun startOf(date: String): String? {
        val day = epochDay(date) ?: return null
        return fromEpoch(day - (day + 3).mod(7))
    }

    fun endOf(start: String): String? {
        val day = epochDay(start) ?: return null
        if (startOf(start) != start) return null
        return fromEpoch(day + 6)
    }

    fun shift(start: String, weeks: Int): String? {
        val day = epochDay(start) ?: return null
        if (startOf(start) != start) return null
        return fromEpoch(day + weeks * 7)
    }

    fun contains(start: String, date: String): Boolean {
        val end = endOf(start) ?: return false
        val day = dateOrNull(date) ?: return false
        return day >= start && day <= end
    }

    private fun dateOrNull(raw: String): String? {
        val match = Regex("""^(\d{4})-(\d{2})-(\d{2})$""").matchEntire(raw.trim()) ?: return null
        val year = match.groupValues[1].toInt()
        val month = match.groupValues[2].toInt()
        val day = match.groupValues[3].toInt()
        if (month !in 1..12) return null
        val leap = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)
        val days = when (month) {
            2 -> if (leap) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
        if (day !in 1..days) return null
        return raw.trim()
    }

    private fun epochDay(raw: String): Int? {
        val date = dateOrNull(raw) ?: return null
        val year = date.substring(0, 4).toInt()
        val month = date.substring(5, 7).toInt()
        val day = date.substring(8, 10).toInt()
        val shiftedYear = year - if (month <= 2) 1 else 0
        val era = if (shiftedYear >= 0) shiftedYear / 400 else (shiftedYear - 399) / 400
        val yearOfEra = shiftedYear - era * 400
        val dayOfYear = (153 * (month + if (month > 2) -3 else 9) + 2) / 5 + day - 1
        val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
        return era * 146097 + dayOfEra - 719468
    }

    private fun fromEpoch(epoch: Int): String {
        val shifted = epoch + 719468
        val era = if (shifted >= 0) shifted / 146097 else (shifted - 146096) / 146097
        val dayOfEra = shifted - era * 146097
        val yearOfEra = (dayOfEra - dayOfEra / 1460 + dayOfEra / 36524 - dayOfEra / 146096) / 365
        var year = yearOfEra + era * 400
        val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
        val monthPart = (5 * dayOfYear + 2) / 153
        val day = dayOfYear - (153 * monthPart + 2) / 5 + 1
        val month = if (monthPart < 10) monthPart + 3 else monthPart - 9
        if (month <= 2) year += 1
        return year.toString().padStart(4, '0') +
            "-" + month.toString().padStart(2, '0') +
            "-" + day.toString().padStart(2, '0')
    }
}
