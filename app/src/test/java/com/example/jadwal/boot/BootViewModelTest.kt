package com.example.jadwal.boot

import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BootViewModelTest {

    private val mainDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loading becomes ready after the loader runs off main`() = runTest(mainDispatcher) {
        var dispatched = false
        val ioDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatched = true
                block.run()
            }
        }
        var readyStartOnHome: Boolean? = null
        val expected = BootSnapshot(BootSettings("dark", "navy", 11), startOnHome = true)

        val viewModel = BootViewModel(
            loader = { expected },
            onReady = { readyStartOnHome = it },
            ioDispatcher = ioDispatcher,
        )

        assertEquals(BootState.Loading, viewModel.state.value)
        advanceUntilIdle()

        assertTrue("the loader was never dispatched through the IO dispatcher", dispatched)
        assertEquals(BootState.Ready(expected.settings, true), viewModel.state.value)
        assertEquals(true, readyStartOnHome)
    }

    @Test
    fun `a throwing store lands on failed and retry recovers`() = runTest(mainDispatcher) {
        val ioDispatcher = StandardTestDispatcher(testScheduler)
        var attempts = 0
        val expected = BootSnapshot(BootSettings("system", "default", 9), startOnHome = false)

        val viewModel = BootViewModel(
            loader = {
                attempts++
                if (attempts == 1) throw IllegalStateException("datastore is unreadable")
                expected
            },
            ioDispatcher = ioDispatcher,
        )

        advanceUntilIdle()
        val failed = viewModel.state.value
        assertTrue("expected Failed, got $failed", failed is BootState.Failed)
        assertEquals("datastore is unreadable", (failed as BootState.Failed).message)

        viewModel.retry()
        advanceUntilIdle()

        assertEquals(BootState.Ready(expected.settings, false), viewModel.state.value)
        assertEquals(2, attempts)
    }

    @Test
    fun `retry is ignored while ready`() = runTest(mainDispatcher) {
        val ioDispatcher = StandardTestDispatcher(testScheduler)
        var attempts = 0
        val expected = BootSnapshot(BootSettings("light", "copper", 8), startOnHome = true)

        val viewModel = BootViewModel(
            loader = {
                attempts++
                expected
            },
            ioDispatcher = ioDispatcher,
        )

        advanceUntilIdle()
        viewModel.retry()
        advanceUntilIdle()

        assertTrue(viewModel.state.value is BootState.Ready)
        assertEquals(1, attempts)
    }
}
