package com.gymdays.app.domain

object Bmi {
    enum class Category {
        UNDERWEIGHT,
        NORMAL,
        OVERWEIGHT,
        OBESE,
    }

    fun compute(
        kg: Double,
        cm: Int?,
    ): Double? {
        if (cm == null || cm <= 0 || !kg.isFinite() || kg <= 0) return null
        val metres = cm / 100.0
        return kg / (metres * metres)
    }

    fun category(bmi: Double): Category =
        when {
            bmi < 18.5 -> Category.UNDERWEIGHT
            bmi < 25 -> Category.NORMAL
            bmi < 30 -> Category.OVERWEIGHT
            else -> Category.OBESE
        }
}
