package com.example.jadwal.notifications

/**
 * Outcome of one scheduling pass, persisted under [com.example.jadwal.data.StoreKeys.LAST_SCHEDULE_RESULT]
 * so the Home warning survives a restart (plan §4.5-5).
 *
 * [Denied] means exact alarms are not permitted: every alarm was still armed, but
 * inexactly. [Partial] means some entries were skipped and the rest were armed.
 * [Invalid] means there was no usable timetable data to schedule.
 */
sealed interface ScheduleResult {
    data object Success : ScheduleResult

    data object Denied : ScheduleResult

    data class Partial(val failedEntries: List<String>) : ScheduleResult

    data class Invalid(val reason: String) : ScheduleResult

    /** Stable single-line grammar, deliberately not JSON. */
    fun toStorageValue(): String = when (this) {
        Success -> SUCCESS
        Denied -> DENIED
        is Partial -> "$PARTIAL_PREFIX${failedEntries.size}$PARTIAL_SUFFIX"
        is Invalid -> "$INVALID_PREFIX$reason"
    }

    companion object {
        private const val SUCCESS = "success"
        private const val DENIED = "denied"
        private const val PARTIAL_PREFIX = "partial: "
        private const val PARTIAL_SUFFIX = " entries failed"
        private const val INVALID_PREFIX = "invalid: "
        private val partialValue = Regex("""partial: \d+ entries failed""")

        /**
         * Parses [toStorageValue] output. Returns null for null, blank, or unknown values.
         *
         * The grammar keeps only the number of failures, so a reloaded [Partial] has no
         * entry names; it is still a [Partial] and the warning remains visible.
         */
        fun fromStorageValue(raw: String?): ScheduleResult? {
            val value = raw?.trim().orEmpty()
            return when {
                value == SUCCESS -> Success
                value == DENIED -> Denied
                partialValue.matches(value) -> Partial(emptyList())
                value.startsWith(INVALID_PREFIX) ->
                    value.removePrefix(INVALID_PREFIX).trim().takeIf { it.isNotEmpty() }?.let(::Invalid)
                else -> null
            }
        }
    }
}
