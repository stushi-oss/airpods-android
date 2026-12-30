package app.airpodsandroid.probe.core

import java.util.Locale

/** Keeps the hardware address only as an in-memory lookup key; callers receive an alias. */
class AddressAliasRegistry {
    private val aliases = mutableMapOf<String, String>()
    private var nextBle = 1
    private var nextClassic = 1

    @Synchronized
    fun aliasFor(rawAddress: String?, kind: Kind = Kind.BLE): String {
        val key = rawAddress?.trim()?.uppercase(Locale.ROOT).orEmpty()
        val lookup = if (key.isEmpty()) "<unavailable>" else "${kind.name}:$key"
        return aliases.getOrPut(lookup) {
            when (kind) {
                Kind.BLE -> "A${nextBle++}"
                Kind.CLASSIC -> "C${nextClassic++}"
            }
        }
    }

    @Synchronized
    fun aliasesIssued(kind: Kind): Int = when (kind) {
        Kind.BLE -> nextBle - 1
        Kind.CLASSIC -> nextClassic - 1
    }

    enum class Kind { BLE, CLASSIC }
}
