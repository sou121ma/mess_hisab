package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.local.entity.MealSession
import java.math.BigDecimal

class Converters {
    @TypeConverter
    fun fromBigDecimal(value: BigDecimal?): String? = value?.toPlainString()

    @TypeConverter
    fun toBigDecimal(value: String?): BigDecimal? = value?.let { BigDecimal(it) }

    @TypeConverter
    fun fromMealSession(session: MealSession?): String? = session?.name

    @TypeConverter
    fun toMealSession(value: String?): MealSession? = value?.let { MealSession.valueOf(it) }
}
