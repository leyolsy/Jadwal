package com.example.jadwal.update

/** Numeric release ordering. Both tag and installed version may carry suffixes and build metadata. */
data class SemVer(val major: Int, val minor: Int, val patch: Int) : Comparable<SemVer> {

    override fun compareTo(other: SemVer): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    companion object {
        private val LEADING_V = Regex("^[vV]")

        /** Missing, non-numeric and extra fields become 0 / are ignored; suffixes are dropped. */
        fun parse(raw: String): SemVer =
            parseFields(raw.trim().replaceFirst(LEADING_V, "").substringBefore('-').substringBefore('+'))

        fun isNewer(remoteTag: String, currentVersion: String): Boolean =
            parse(remoteTag) > parse(currentVersion)

        private fun parseFields(value: String): SemVer {
            val fields = value.split('.')
            return SemVer(
                major = fields.getOrNull(0)?.toIntOrNull() ?: 0,
                minor = fields.getOrNull(1)?.toIntOrNull() ?: 0,
                patch = fields.getOrNull(2)?.toIntOrNull() ?: 0,
            )
        }
    }
}
