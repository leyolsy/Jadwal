package com.example.jadwal.deeplink

import android.content.Intent
import android.net.Uri
import com.example.jadwal.MainActivity
import com.example.jadwal.boot.JadwalApplication
import com.example.jadwal.domain.MinuteOfDay
import com.example.jadwal.domain.TimingProfile
import com.example.jadwal.domain.TimingProfileCodec
import com.example.jadwal.domain.TimingSlot
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityIntakeTest {

    private val app: JadwalApplication = RuntimeEnvironment.getApplication() as JadwalApplication
    private val bus: DeeplinkBus get() = app.container.deeplinkBus

    @Test
    fun `cold launch delivers one profile and only once`() {
        val link = profileLink("Morning")
        val controller = launch(viewIntent(link))

        awaitPending(1)
        val inbound = receive()
        assertEquals("Morning", (inbound as Inbound.Profile).profile.name)
        assertNoMore()

        controller.destroy()
    }

    @Test
    fun `recreate does not re-deliver the launch intent`() {
        val controller = launch(viewIntent(profileLink("Morning")))
        awaitPending(1)

        controller.recreate()
        Thread.sleep(300)
        assertEquals(1, bus.pendingCount())

        assertEquals("Morning", (receive() as Inbound.Profile).profile.name)
        assertNoMore()

        controller.destroy()
    }

    @Test
    fun `singleTop re-delivery is ignored while the payload waits`() {
        val link = profileLink("Morning")
        val controller = launch(viewIntent(link))
        awaitPending(1)

        controller.newIntent(viewIntent(link))
        Thread.sleep(300)
        assertEquals(1, bus.pendingCount())

        assertEquals("Morning", (receive() as Inbound.Profile).profile.name)
        assertNoMore()

        controller.destroy()
    }

    @Test
    fun `a new intent after consumption is delivered`() {
        val controller = launch(viewIntent(profileLink("Morning")))
        awaitPending(1)
        assertEquals("Morning", (receive() as Inbound.Profile).profile.name)

        controller.newIntent(viewIntent(profileLink("Evening")))
        awaitPending(1)

        assertEquals("Evening", (receive() as Inbound.Profile).profile.name)
        assertNoMore()

        controller.destroy()
    }

    @Test
    fun `a bare data extra is wrapped as a profile payload`() {
        val profile = profile("Morning")
        val controller = launch(
            Intent(app, MainActivity::class.java).putExtra("payload", TimingProfileCodec.encode(profile)),
        )

        awaitPending(1)
        assertEquals("Morning", (receive() as Inbound.Profile).profile.name)

        controller.destroy()
    }

    private fun profile(name: String) = TimingProfile(
        id = "profile-1",
        name = name,
        slots = linkedMapOf(
            1 to TimingSlot(MinuteOfDay.of(7 * 60 + 20), MinuteOfDay.of(8 * 60 + 5)),
        ),
    )

    private fun profileLink(name: String): String =
        "jadwal://profile?data=${TimingProfileCodec.encode(profile(name))}"

    private fun viewIntent(link: String) =
        Intent(Intent.ACTION_VIEW, Uri.parse(link)).setClass(app, MainActivity::class.java)

    private fun launch(intent: Intent): ActivityController<MainActivity> =
        Robolectric.buildActivity(MainActivity::class.java, intent).setup()

    private fun receive(): Inbound = runBlocking {
        withTimeout(TimeUnit.SECONDS.toMillis(5)) { bus.current.first { it != null }!!.let { bus.complete(it); it.inbound } }
    }

    private fun assertNoMore() {
        assertNull(runBlocking { withTimeoutOrNull(300) { bus.current.first { it != null }!!.let { bus.complete(it); it.inbound } } })
    }

    private fun awaitPending(expected: Int) {
        val deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(5)
        while (System.currentTimeMillis() < deadline) {
            if (bus.pendingCount() == expected) return
            Thread.sleep(10)
        }
        fail("expected $expected pending inbound item(s), got ${bus.pendingCount()}")
    }
}
