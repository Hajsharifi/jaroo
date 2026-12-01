package ir.jaroo.data.db.entity

/**
 * Journal state of one trash entry.
 *
 * The file move happens outside a database transaction, so a crash can land
 * between "the row says it is happening" and "the row says it is done".
 * Writing [MOVING] / [RESTORING] / [PURGING] *before* touching the filesystem
 * gives startup recovery enough information to finish or undo the operation.
 *
 * The `isRestored` / `isPurged` booleans stay as the user-facing truth for
 * queries; every terminal state write keeps them in sync.
 */
object TrashState {
    const val MOVING = "MOVING"
    const val TRASHED = "TRASHED"
    const val RESTORING = "RESTORING"
    const val RESTORED = "RESTORED"
    const val PURGING = "PURGING"
    const val PURGED = "PURGED"

    /** States that a crash could have interrupted. */
    val IN_FLIGHT = listOf(MOVING, RESTORING, PURGING)
}
