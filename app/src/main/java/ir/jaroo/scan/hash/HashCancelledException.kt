package ir.jaroo.scan.hash

/**
 * Thrown when a hash is abandoned because the scan was cancelled or paused.
 *
 * This is deliberately not a coroutine [kotlinx.coroutines.CancellationException]:
 * a battery pause must stop the work cooperatively and keep the scan session
 * resumable, while a genuinely cancelled coroutine still propagates.
 */
class HashCancelledException : Exception("hashing cancelled")
