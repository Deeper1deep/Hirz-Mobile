package com.deeper.hirz.service

/**
 * How often each app has been in front while some window could not be named, so that the
 * diagnostic says it once. Both lists are bounded: window numbers never stop growing.
 */
internal class UnnamedLooks(private val limit: Int) {

    private class Seen {
        var looks = 0
        val left = LinkedHashSet<Int>()
    }

    private val apps = object : LinkedHashMap<String, Seen>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Seen>) = size > MAX_APPS
    }

    val appCount: Int get() = apps.size

    fun windowCount(app: String): Int = apps[app]?.left?.size ?: 0

    /** True on the look at which [app]'s unnamed windows are given up on. */
    fun look(app: String, unsure: Set<Int>): Boolean {
        val seen = apps.getOrPut(app) { Seen() }
        val fresh = unsure - seen.left
        if (fresh.isEmpty()) {
            seen.looks = 0
            return false
        }
        if (++seen.looks < limit) return false
        seen.looks = 0
        seen.left += fresh
        while (seen.left.size > MAX_WINDOWS) seen.left.remove(seen.left.first())
        return true
    }

    companion object {
        const val MAX_APPS = 32
        const val MAX_WINDOWS = 16
    }
}
