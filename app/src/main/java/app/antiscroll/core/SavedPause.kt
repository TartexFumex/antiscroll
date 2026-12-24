package app.antiscroll.core

/** Pause en cours, enregistrée pour qu'elle survive à un redémarrage du service ou du téléphone. */
data class SavedPause(val untilMs: Long, val cause: BlockReason) {
    companion object {
        /** "1766570000000|SESSION_LIMIT" */
        fun encode(p: SavedPause): String = "${p.untilMs}|${p.cause.name}"

        fun decode(s: String): SavedPause? {
            val parts = s.split('|')
            if (parts.size != 2) return null
            val cause = BlockReason.entries.firstOrNull { it.name == parts[1] } ?: return null
            return SavedPause(parts[0].toLongOrNull() ?: return null, cause)
        }
    }
}
