package com.dasoj.vplus.data.repository

import com.dasoj.vplus.data.local.EveningPlanEntity
import com.dasoj.vplus.data.local.TaskEntity
import com.dasoj.vplus.data.local.VPlusDao
import kotlinx.coroutines.flow.Flow
import com.dasoj.vplus.data.local.WishlistEntity

class PlanningRepository(private val dao: VPlusDao) {
    fun tasks(): Flow<List<TaskEntity>> = dao.observeTasks()
    fun eveningPlans(): Flow<List<EveningPlanEntity>> = dao.observeEveningPlans()
    fun wishlist(): Flow<List<WishlistEntity>> = dao.wishlistFlow()
    suspend fun saveTask(task: TaskEntity) = dao.upsertTask(task)
    suspend fun saveEveningPlan(plan: EveningPlanEntity) = dao.upsertEveningPlan(plan)
    suspend fun saveWishlist(item: WishlistEntity) = dao.upsertWishlist(item)
}
