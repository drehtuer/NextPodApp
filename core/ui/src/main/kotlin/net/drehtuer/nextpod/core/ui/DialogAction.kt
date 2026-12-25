// SPDX-License-Identifier: GPL-3.0-or-later

package net.drehtuer.nextpod.core.ui

/**
 * One button of a [NextPodDialog].
 *
 * @property destructive in the error colour, for what cannot be taken back on this phone.
 */
data class DialogAction(val label: String, val destructive: Boolean = false, val onClick: () -> Unit)
