package com.personalrecap.app.feature.widgets

import android.content.Context
import android.content.res.Configuration
import androidx.core.graphics.drawable.toBitmap
import com.personalrecap.app.core.common.TimeUtils
import com.personalrecap.app.core.database.dao.AppUsageSummary
import com.personalrecap.app.core.model.AppLanguage
import com.personalrecap.app.core.model.DataAvailability
import com.personalrecap.app.domain.model.Period
import com.personalrecap.app.domain.model.PeriodResolver
import com.personalrecap.app.domain.model.RankSort
import com.personalrecap.app.domain.usecase.ObserveAppRankingUseCase
import com.personalrecap.app.domain.usecase.ObserveOverviewUseCase
import com.personalrecap.app.domain.usecase.OverviewBuilder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Clock
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/** Applies the app's language to a plain Context so widget strings match the in-app language. */
object LocaleContext {
    fun wrap(base: Context, language: AppLanguage?): Context {
        val tag = language?.tag
            ?: if (base.resources.configuration.locales[0].language == "vi") "vi" else "en"
        val config = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
        return base.createConfigurationContext(config)
    }
}

/** One-shot reads of real stored data for widgets. On any failure it degrades to "no data". */
@Singleton
class WidgetRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val overview: ObserveOverviewUseCase,
    private val ranking: ObserveAppRankingUseCase,
    private val clock: Clock,
) {
    suspend fun snapshot(period: Period, topApps: Int): WidgetSnapshot = withContext(Dispatchers.IO) {
        try {
            val o = overview(period).first()
            val apps = if (topApps > 0) {
                ranking(period, RankSort.DURATION).first().items.take(topApps).map { toApp(it.summary) }
            } else emptyList()
            WidgetSnapshot(period, o, apps)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            empty(period)
        }
    }

    private fun empty(period: Period): WidgetSnapshot {
        val today = TimeUtils.epochDayOf(clock.millis(), clock.zone)
        val range = PeriodResolver.current(period, today)
        return WidgetSnapshot(
            period,
            OverviewBuilder.build(period, range, today, emptyList(), emptyList(), emptyList(), DataAvailability.UNKNOWN, null),
            emptyList(),
        )
    }

    private fun toApp(s: AppUsageSummary): WidgetApp = try {
        val pm = context.packageManager
        val ai = pm.getApplicationInfo(s.packageName, 0)
        WidgetApp(s.packageName, pm.getApplicationLabel(ai).toString(), pm.getApplicationIcon(ai).toBitmap(72, 72), s.totalMs)
    } catch (_: Exception) {
        WidgetApp(s.packageName, s.packageName, null, s.totalMs)
    }
}
