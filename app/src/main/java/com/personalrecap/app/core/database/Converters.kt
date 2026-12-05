package com.personalrecap.app.core.database

import androidx.room.TypeConverter
import com.personalrecap.app.core.model.CollectionSource
import com.personalrecap.app.core.model.DataAvailability
import com.personalrecap.app.core.model.MilestoneType

class Converters {
    @TypeConverter fun sourceToString(v: CollectionSource): String = v.name
    @TypeConverter fun stringToSource(v: String): CollectionSource = CollectionSource.valueOf(v)
    @TypeConverter fun availabilityToString(v: DataAvailability): String = v.name
    @TypeConverter fun stringToAvailability(v: String): DataAvailability = DataAvailability.valueOf(v)
    @TypeConverter fun milestoneToString(v: MilestoneType): String = v.name
    @TypeConverter fun stringToMilestone(v: String): MilestoneType = MilestoneType.valueOf(v)
}
