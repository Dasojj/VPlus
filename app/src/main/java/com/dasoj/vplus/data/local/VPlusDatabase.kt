package com.dasoj.vplus.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.time.Instant
import java.time.LocalDate

class DateConverters {
    @TypeConverter fun localDateToString(value: LocalDate?): String? = value?.toString()
    @TypeConverter fun stringToLocalDate(value: String?): LocalDate? = value?.let(LocalDate::parse)
    @TypeConverter fun instantToString(value: Instant?): String? = value?.toString()
    @TypeConverter fun stringToInstant(value: String?): Instant? = value?.let(Instant::parse)
}

@Database(
    entities = [
        AssetAccountEntity::class, CreditCardEntity::class, DebtEntity::class, DebtPaymentEntity::class,
        IncomeEntity::class, RequiredPaymentEntity::class, ExpenseEntity::class, SubscriptionEntity::class,
        BalanceSnapshotEntity::class, CorrectionEntity::class, TaskEntity::class, EveningPlanEntity::class,
        CreditCardPaymentEntity::class, CreditCardFeeEntity::class, FinancialStrategyEntity::class,
        WishlistEntity::class,
        ProjectionSnapshotEntity::class,
    ],
    version = 7,
    exportSchema = true,
)
@TypeConverters(DateConverters::class)
abstract class VPlusDatabase : RoomDatabase() {
    abstract fun dao(): VPlusDao
}
