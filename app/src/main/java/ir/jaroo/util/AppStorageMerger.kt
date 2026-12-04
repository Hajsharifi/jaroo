package ir.jaroo.util

/**
 * Adds up the sizes Android reports for one app across several storage volumes.
 *
 * The internal volume and the shared-storage volume hold different files of the
 * same app, so the app's real footprint is the sum of both.
 */
object AppStorageMerger {

    /**
     * @param perVolume entries per storage volume uuid.
     * @return one entry per package, with every volume's bytes added together.
     */
    fun merge(perVolume: Map<String, List<AppStorageEntry>>): List<AppStorageEntry> {
        val merged = LinkedHashMap<String, AppStorageEntry>()

        perVolume.forEach { (_, entries) ->
            entries.forEach { entry ->
                val existing = merged[entry.packageName]
                merged[entry.packageName] = if (existing == null) {
                    entry
                } else {
                    existing.copy(
                        label = betterLabel(existing, entry),
                        dataBytes = existing.dataBytes + entry.dataBytes,
                        cacheBytes = existing.cacheBytes + entry.cacheBytes,
                        appBytes = existing.appBytes + entry.appBytes
                    )
                }
            }
        }

        return merged.values.toList()
    }

    /** A readable app name beats the raw package name, whichever volume had it. */
    private fun betterLabel(existing: AppStorageEntry, incoming: AppStorageEntry): String {
        val existingIsRaw = existing.label.isBlank() || existing.label == existing.packageName
        val incomingIsBetter = incoming.label.isNotBlank() && incoming.label != incoming.packageName
        return if (existingIsRaw && incomingIsBetter) incoming.label else existing.label
    }
}
