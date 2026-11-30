package net.grandou.rappels.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ItemIconsTest {
    private val all = ICON_LIBRARY.flatMap { it.icons.toList() }

    @Test fun keysLabelsAndDrawingsAreUnique() {
        assertEquals(all.size, all.map { it.key }.toSet().size)
        assertEquals(all.size, all.map { it.label }.toSet().size)
        assertEquals(all.size, all.map { it.res }.toSet().size)
    }

    @Test fun unknownKeyShowsNoIcon() {
        assertNull(findItemIcon(null))
        assertNull(findItemIcon("from_a_newer_version"))
        assertEquals("Chat", findItemIcon("cat")?.label)
    }
}
