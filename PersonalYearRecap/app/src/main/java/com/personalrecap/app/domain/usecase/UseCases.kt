package com.personalrecap.app.domain.usecase

import com.personalrecap.app.core.common.TimeUtils
import com.personalrecap.app.core.database.AppDatabase
import com.personalrecap.app.core.model.CollectionSource
import com.personalrecap.app.domain.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import java.time.Clock
import javax.inject.Inject

class ObserveOverviewUseCase @Inject constructor(private val repo: StatsRepository) {
    operator fun invoke(period: Period): Flow<Overview> {
        val today = repo.today()
        val range = PeriodResolver.current(period, today)
        val prev = PeriodResolver.previous(period, range)
        return combine(
            repo.observeDaily(range), repo.observeDaily(prev), repo.observeAppTotals(range), repo.status,
        ) { daily, previous, apps, status ->
            val meta = status.getValue(CollectionSource.USAGE_STATS)
            OverviewBuilder.build(period, range, today, daily, previous, apps, meta.availability, meta.firstDataEpochDay)
        }.flowOn(Dispatchers.Default)
    }
}

class ObserveAppRankingUseCase @Inject constructor(private val repo: StatsRepository) {
    operator fun invoke(period: Period, sort: RankSort): Flow<AppRanking> {
        val range = PeriodResolver.current(period, repo.today())
        val prev = PeriodResolver.previous(period, range)
        return combine(repo.observeAppTotals(range), repo.observeAppTotals(prev)) { cur, previous ->
            RankingBuilder.build(cur, previous, sort)
        }.flowOn(Dispatchers.Default)
    }
}

class ObserveHabitsUseCase @Inject constructor(private val repo: StatsRepository) {
    operator fun invoke(period: Period): Flow<Habits> {
        val today = repo.today()
        val range = PeriodResolver.current(period, today)
        return combine(repo.observeHourly(range), repo.observeDaily(range), repo.status) { hourly, daily, status ->
            HabitsBuilder.build(period, range, today, hourly, daily, status.getValue(CollectionSource.SCREEN_EVENTS).availability)
        }.flowOn(Dispatchers.Default)
    }
}

class ObserveNotificationRecapUseCase @Inject constructor(private val repo: StatsRepository) {
    operator fun invoke(period: Period): Flow<NotificationRecap> {
        val today = repo.today()
        val range = PeriodResolver.current(period, today)
        return combine(repo.observeNotifications(range), repo.status) { rows, status ->
            NotificationRecapBuilder.build(period, range, today, rows, status.getValue(CollectionSource.NOTIFICATIONS))
        }.flowOn(Dispatchers.Default)
    }
}

class ObserveBatteryRecapUseCase @Inject constructor(private val repo: StatsRepository) {
    operator fun invoke(period: Period): Flow<BatteryRecap> {
        val today = repo.today()
        val range = PeriodResolver.current(period, today)
        return combine(repo.observeBattery(range), repo.status) { rows, status ->
            BatteryRecapBuilder.build(period, range, today, rows, status.getValue(CollectionSource.BATTERY))
        }.flowOn(Dispatchers.Default)
    }
}

class ObserveRecapUseCase @Inject constructor(
    private val overview: ObserveOverviewUseCase,
    private val ranking: ObserveAppRankingUseCase,
    private val habits: ObserveHabitsUseCase,
    private val notifications: ObserveNotificationRecapUseCase,
    private val battery: ObserveBatteryRecapUseCase,
    private val repo: StatsRepository,
) {
    operator fun invoke(period: Period): Flow<RecapData> {
        val a = combine(overview(period), ranking(period, RankSort.DURATION), habits(period)) { o, r, h -> Triple(o, r, h) }
        val b = combine(notifications(period), battery(period), repo.observeMilestones()) { n, bt, m -> Triple(n, bt, m) }
        return combine(a, b) { x, y ->
            RecapData(period, x.first, x.second.items.take(5), x.third, y.first, y.second, y.third)
        }
    }
}

/** Recomputes milestones from stored rows; called at the end of each successful sync. */
class MilestoneUpdater @Inject constructor(private val db: AppDatabase, private val clock: Clock) {
    suspend fun update(nowMs: Long) {
        val first = db.dailyStatsDao().firstDay() ?: return
        val today = TimeUtils.epochDayOf(nowMs, clock.zone)
        val daily = db.dailyStatsDao().getRange(first, today)
        val top = db.appUsageDao().topPackage(first, today)
        db.milestoneDao().upsertAll(MilestoneCalculator.compute(daily, top, today, nowMs))
    }
}
