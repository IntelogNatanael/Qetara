package com.example.wifidrop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiveProgressNotificationTest : LocalizedResourcesTest() {
    @Test fun fastReceivePublishesImmediatelyAndLimitsProgressToOncePerSecond() {
        val throttle = ReceiveProgressNotificationThrottle()
        val publishedAt = (0L..10_000L).filter(throttle::shouldPublish)

        assertEquals((0L..10_000L step 1_000).toList(), publishedAt)
    }

    @Test fun nextReceivePublishesImmediatelyEvenWhenPreviousFileJustFinished() {
        val throttle = ReceiveProgressNotificationThrottle()
        assertTrue(throttle.shouldPublish(4_000L))
        assertFalse(throttle.shouldPublish(4_100L))
        throttle.reset()
        assertTrue(throttle.shouldPublish(4_101L))
    }

    @Test fun terminalNotificationBypassesProgressThrottleAndNextFileStartsFresh() {
        val throttle = ReceiveProgressNotificationThrottle()
        val active = TransferRuntimeState(receiving = true, receiverProgress = 0.5f)
        assertTrue(throttle.shouldPublish(0L))
        assertFalse(throttle.shouldPublish(1L))

        for (terminal in listOf(
            appString(R.string.rt_received_file, "document.pdf"),
            appString(R.string.rt_error_file_error),
            appString(R.string.rt_transfer_canceled_by_user),
            appString(R.string.rt_session_stopped_notification)
        )) {
            assertEquals(terminal, buildTransferNotificationText(active, terminal))
        }
        throttle.reset()
        assertTrue(throttle.shouldPublish(2L))
    }

    @Test fun unknownReceiveSizeDoesNotInventAZeroPercentProgress() {
        val state = TransferRuntimeState(receiving = true, receiverFileName = "document.pdf")
        for (locale in listOf("es", "en")) {
            useAppLocale(locale)
            assertEquals(appString(R.string.rt_receiving_file, "document.pdf"), buildTransferNotificationText(state))
            assertEquals(appString(R.string.rt_preparing_receive),
                buildTransferNotificationText(state.copy(receiverFileName = null)))
        }
    }

    @Test fun pausedReceiveKeepsPauseTextAndResumedReceiveUsesCurrentProgress() {
        val state = TransferRuntimeState(receiving = true, receiverProgress = 0.75f, receiverAverageBps = 0L)
        assertEquals(appString(R.string.rt_transfers_paused), buildTransferNotificationText(state.copy(paused = true)))
        assertEquals(appString(R.string.rt_notification_receiving, 75, formatTransferRate(0L)),
            buildTransferNotificationText(state))
    }
}
