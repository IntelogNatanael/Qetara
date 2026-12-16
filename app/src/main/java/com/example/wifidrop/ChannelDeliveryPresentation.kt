package com.example.wifidrop

internal fun channelDeliverySummaryText(summary: ChannelDeliverySummary): String {
    if (summary.totalCount == 0) return appString(R.string.channel_delivery_local_only)
    return buildList {
        if (summary.deliveredCount > 0) add(appQuantityString(R.plurals.channel_delivery_confirmed,
            summary.deliveredCount, summary.deliveredCount))
        if (summary.pendingCount > 0) add(appQuantityString(R.plurals.channel_delivery_pending,
            summary.pendingCount, summary.pendingCount))
        if (summary.failedCount > 0) add(appQuantityString(R.plurals.channel_delivery_unconfirmed,
            summary.failedCount, summary.failedCount))
        if (summary.canceledCount > 0) add(appQuantityString(R.plurals.channel_delivery_canceled,
            summary.canceledCount, summary.canceledCount))
    }.joinToString(" · ")
}
