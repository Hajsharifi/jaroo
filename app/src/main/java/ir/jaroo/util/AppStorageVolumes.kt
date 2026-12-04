package ir.jaroo.util

/**
 * The storage volumes Android has to be asked about before an app's real
 * footprint is visible.
 *
 * Android only reports an app's media (the files under `Android/media/<pkg>`)
 * when the queried volume hosts the primary shared storage, and it only reports
 * the app's private data when the queried volume is the default internal
 * storage. Asking one volume and ignoring the other is what made the
 * app-storage screen come up empty.
 */
object AppStorageVolumes {

    /** AOSP `StorageManager.UUID_DEFAULT`: the default internal storage (`/data`). */
    const val INTERNAL_UUID = "41217664-9172-527a-b3d5-edabb50a7d69"

    /** AOSP `StorageManager.UUID_PRIMARY_PHYSICAL_`: hosts the emulated shared storage. */
    const val PRIMARY_PHYSICAL_UUID = "0f95a519-dae7-5abf-9519-fbd6209e05fd"

    enum class Kind { INTERNAL, SHARED }

    data class Candidate(val uuid: String, val kind: Kind)

    /**
     * The volumes to query, in order, without duplicates.
     *
     * @param primaryVolumeUuid uuid of the primary shared-storage volume, if known.
     * @param sharedStorageUuid uuid Android reported for the shared storage, if known.
     */
    fun candidates(
        primaryVolumeUuid: String?,
        sharedStorageUuid: String?
    ): List<Candidate> {
        val chosen = LinkedHashMap<String, Candidate>()

        fun add(uuid: String?, kind: Kind) {
            val trimmed = uuid?.trim().orEmpty()
            if (trimmed.isEmpty()) return
            chosen.putIfAbsent(trimmed, Candidate(trimmed, kind))
        }

        add(INTERNAL_UUID, Kind.INTERNAL)
        add(sharedStorageUuid, Kind.SHARED)
        add(primaryVolumeUuid, Kind.SHARED)
        if (chosen.none { it.value.kind == Kind.SHARED }) {
            add(PRIMARY_PHYSICAL_UUID, Kind.SHARED)
        }
        return chosen.values.toList()
    }
}
