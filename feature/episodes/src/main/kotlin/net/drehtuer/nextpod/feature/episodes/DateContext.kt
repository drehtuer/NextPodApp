// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.feature.episodes

import java.time.ZoneId

/** The zone and the year the dates of a list are written for. */
internal data class DateContext(val zone: ZoneId, val currentYear: Int)
