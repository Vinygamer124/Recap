package com.personalrecap.app.core.database

/** What we keep and for how long. Aggregates are small, so they are kept indefinitely. */
object RetentionPolicy {
    /** Raw foreground sessions are only needed to re-aggregate recent days. */
    const val SESSION_RETENTION_DAYS = 90L
}
