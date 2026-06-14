package com.dasoj.vplus.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `credit_card_payments` (`id` TEXT NOT NULL, `cardId` TEXT NOT NULL, `date` TEXT NOT NULL, `amount` INTEGER NOT NULL, `isPaid` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `credit_card_fees` (`id` TEXT NOT NULL, `cardId` TEXT NOT NULL, `date` TEXT NOT NULL, `amount` INTEGER NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `financial_strategies` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `targetDate` TEXT, `targetAmount` INTEGER, `comfortMonthlyBudget` INTEGER, `desiredEndBalance` INTEGER, `minimumReserve` INTEGER, `preserveGracePeriod` INTEGER NOT NULL, `minimizeInterest` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `wishlist` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `amount` INTEGER NOT NULL, `category` TEXT NOT NULL, `preferredSourceId` TEXT, `createdAt` TEXT NOT NULL, `plannedDate` TEXT, PRIMARY KEY(`id`))")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `credit_cards` ADD COLUMN `cashAdvanceAprBasisPoints` INTEGER")
        db.execSQL("ALTER TABLE `credit_cards` ADD COLUMN `lateFeeFixed` INTEGER")
        db.execSQL("ALTER TABLE `credit_cards` ADD COLUMN `cashAdvanceFeeFixed` INTEGER")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `financial_strategies` ADD COLUMN `unexpectedReserveFixed` INTEGER")
        db.execSQL("ALTER TABLE `financial_strategies` ADD COLUMN `unexpectedReservePercentBasisPoints` INTEGER")
        db.execSQL("ALTER TABLE `financial_strategies` ADD COLUMN `unexpectedReserveBasedOnHistory` INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `projection_history` (`id` TEXT NOT NULL, `generatedAt` TEXT NOT NULL, `horizonEnd` TEXT NOT NULL, `endBalance` INTEGER NOT NULL, `desiredDailyLimit` INTEGER, `criticalDailyLimit` INTEGER, `primaryState` TEXT NOT NULL, `confidence` TEXT NOT NULL, PRIMARY KEY(`id`))")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `asset_accounts` ADD COLUMN `withdrawalPenalty` INTEGER")
        db.execSQL("ALTER TABLE `asset_accounts` ADD COLUMN `availableFromDate` TEXT")
        db.execSQL("ALTER TABLE `credit_cards` ADD COLUMN `lastStatementDate` TEXT")
        db.execSQL("ALTER TABLE `debts` ADD COLUMN `penaltyFixed` INTEGER")
        db.execSQL("ALTER TABLE `debts` ADD COLUMN `earlyRepaymentFeeFixed` INTEGER")
        db.execSQL("ALTER TABLE `required_payments` ADD COLUMN `delayPenaltyFixed` INTEGER")
        db.execSQL("ALTER TABLE `required_payments` ADD COLUMN `allowedSourceIds` TEXT")
        db.execSQL("ALTER TABLE `required_payments` ADD COLUMN `cashOnly` INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `financial_strategies` ADD COLUMN `minimumLivingMonthlyBudget` INTEGER")
        db.execSQL("ALTER TABLE `financial_strategies` ADD COLUMN `postDebtComfortMonthlyBudget` INTEGER")
    }
}
