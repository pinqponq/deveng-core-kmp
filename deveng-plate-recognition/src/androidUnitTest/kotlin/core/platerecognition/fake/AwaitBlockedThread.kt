package core.platerecognition.fake

import java.util.concurrent.TimeUnit

private const val TIMEOUT_SECONDS = 5L

/** Returns when [thread] waits for a lock or has ended, so a test can check what it did not do yet. */
internal fun awaitBlockedOrFinished(thread: Thread) {
    val deadlineNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS)
    while (thread.state != Thread.State.BLOCKED && thread.isAlive && System.nanoTime() < deadlineNanos) {
        Thread.yield()
    }
}
