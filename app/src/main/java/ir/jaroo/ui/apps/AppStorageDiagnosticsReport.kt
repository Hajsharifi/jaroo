package ir.jaroo.ui.apps

import ir.jaroo.scan.metadata.AppStorageDiagnostics

/** Plain-text report the user can copy and send when app storage is empty. */
object AppStorageDiagnosticsReport {

    fun format(diagnostics: AppStorageDiagnostics): String = buildString {
        appendLine("Jaroo app storage diagnostics")
        appendLine("permissionGranted=${diagnostics.permissionGranted}")
        appendLine("appOp=${diagnostics.appOpLabel} (${diagnostics.appOpMode})")
        appendLine("packages=${diagnostics.packageCount}")
        appendLine("success=${diagnostics.successCount}")
        appendLine("failures=${diagnostics.failureCount}")
        appendLine("method=${diagnostics.usedMethod}")
        appendLine("uuid=${diagnostics.usedUuid}")
        appendLine("lastError=${diagnostics.lastError ?: "-"}")
        appendLine("volumes:")
        diagnostics.volumes.forEach { volume ->
            appendLine(
                "  - ${volume.description} uuid=${volume.uuid} " +
                    "primary=${volume.isPrimary} state=${volume.state}"
            )
        }
    }
}
