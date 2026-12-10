package com.markduenas.markdownviewer

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ContentBridgeTest {

    @AfterTest
    fun reset() {
        // Drain anything still pending, then detach, so the singleton is clean for the next test.
        ContentBridge.setListener { }
        ContentBridge.setListener(null)
    }

    @Test
    fun deliverWithListenerCallsItImmediately() {
        val received = mutableListOf<InitialContent>()
        ContentBridge.setListener { received += it }

        ContentBridge.deliver("# Hi", "hi.md")

        assertEquals(listOf(InitialContent("# Hi", "hi.md")), received)
    }

    @Test
    fun deliverBeforeListenerIsHeldUntilListenerAttaches() {
        ContentBridge.deliver("# Early", "early.md")
        val received = mutableListOf<InitialContent>()

        ContentBridge.setListener { received += it }

        assertEquals(listOf(InitialContent("# Early", "early.md")), received)
    }

    @Test
    fun pendingContentIsDeliveredOnlyOnce() {
        ContentBridge.deliver("# Once", "once.md")
        val first = mutableListOf<InitialContent>()
        val second = mutableListOf<InitialContent>()

        ContentBridge.setListener { first += it }
        ContentBridge.setListener { second += it }

        assertEquals(1, first.size)
        assertTrue(second.isEmpty())
    }

    @Test
    fun onlyLatestPendingContentIsKept() {
        ContentBridge.deliver("old", "old.md")
        ContentBridge.deliver("new", "new.md")
        val received = mutableListOf<InitialContent>()

        ContentBridge.setListener { received += it }

        assertEquals(listOf(InitialContent("new", "new.md")), received)
    }

    @Test
    fun detachedListenerNoLongerReceivesContent() {
        val received = mutableListOf<InitialContent>()
        ContentBridge.setListener { received += it }
        ContentBridge.setListener(null)

        ContentBridge.deliver("later", "later.md")

        assertTrue(received.isEmpty())
    }
}
