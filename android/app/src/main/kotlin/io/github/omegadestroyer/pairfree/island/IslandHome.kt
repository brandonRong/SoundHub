// SPDX-License-Identifier: GPL-3.0-only
package io.github.omegadestroyer.pairfree.island

import android.content.Intent
import io.github.omegadestroyer.pairfree.MainActivity
import io.github.omegadestroyer.pairfree.bluetooth.AppleSupport
import io.github.omegadestroyer.pairfree.hub
import io.github.omegadestroyer.pairfree.status.StatusService

/** The system owns media routing. We only release PairFree's control socket. */
class IslandHome : IslandActivity() {
    override fun openAudio(slot: Int, address: String?) {
        if (IslandModels.isAirPods(slot) && !AppleSupport.opensChannel()) {
            openMedia(slot, address)
            return
        }
        startActivity(Intent(this, MainActivity::class.java)
            .putExtra("island", true)
            .putExtra("target", address))
    }

    override fun releaseAudio() {
        StatusService.stop(this)
        hub.connection.disconnect()
    }
}
