package ui.ask

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import io.mockk.unmockkAll
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.scent.project.data.mapper.A2uiMessageMapper
import org.scent.project.data.repository.safeApiCall
import org.scent.project.domain.error.AppError
import org.scent.project.domain.repository.AskSurfaceRepository
import org.scent.project.domain.surface.SurfaceAction
import org.scent.project.domain.surface.SurfaceMessage
import org.scent.project.domain.surface.SurfaceRating
import org.scent.project.domain.usecase.SendAskActionUseCase
import org.scent.project.domain.usecase.StartAskUseCase
import org.scent.project.domain.util.Result
import org.scent.project.domain.util.asLeft
import org.scent.project.domain.util.asRight
import ui.surface.ASK_SURFACE_ID
import ui.surface.AskFixtures
import ui.surface.SurfaceEvent
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AskViewModelTest {
    private val startAsk = mockk<StartAskUseCase>()
    private val sendAskAction = mockk<SendAskActionUseCase>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var viewModel: AskViewModel

    private fun batch(json: String): List<SurfaceMessage> =
        requireNotNull(A2uiMessageMapper.decodeBatch(json).getOrNull())

    private val questions = batch(AskFixtures.QUESTIONS)
    private val results = batch(AskFixtures.RESULTS)

    private fun showing() = assertIs<AskPhase.Showing>(viewModel.uiState.value.phase)

    private fun answerEvent() = SurfaceEvent.ActionTriggered(ASK_SURFACE_ID, "submit")

    private fun editEvent() = SurfaceEvent.ActionTriggered(ASK_SURFACE_ID, "summary")

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        viewModel = AskViewModel(startAsk, sendAskAction, timestamp = { "2026-10-20T10:00:00Z" })
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private fun askAndShowQuestions() {
        coEvery { startAsk("a gift for my dad") } returns questions.asRight()
        viewModel.onQueryChange("a gift for my dad")
        viewModel.submit()
    }

    @Test
    fun `submit shows the surface the server composed`() {
        askAndShowQuestions()

        assertEquals(ASK_SURFACE_ID, showing().surface.id)
        assertNull(showing().pending)
    }

    @Test
    fun `a failed ask lands on Failed and keeps the query`() {
        coEvery { startAsk(any()) } returns AppError.NetworkError.NoConnection().asLeft()
        viewModel.onQueryChange("a gift for my dad")

        viewModel.submit()

        assertIs<AppError.NetworkError.NoConnection>(assertIs<AskPhase.Failed>(viewModel.uiState.value.phase).error)
        assertEquals("a gift for my dad", viewModel.uiState.value.query)
    }

    @Test
    fun `a rejected batch lands on Failed`() {
        // updateComponents for a surface that was never created is rejected whole.
        coEvery { startAsk(any()) } returns questions.drop(1).asRight()
        viewModel.onQueryChange("a gift for my dad")

        viewModel.submit()

        assertIs<AppError.SurfaceError.Invalid>(assertIs<AskPhase.Failed>(viewModel.uiState.value.phase).error)
    }

    @Test
    fun `an invalid query sets queryError and never reaches the repository`() {
        val repository = mockk<AskSurfaceRepository>()
        viewModel = AskViewModel(StartAskUseCase(repository), sendAskAction, timestamp = { "now" })
        viewModel.onQueryChange("   ")

        viewModel.submit()

        assertIs<AppError.ValidationError.RequiredFieldEmpty>(viewModel.uiState.value.queryError)
        assertEquals(AskPhase.Entry, viewModel.uiState.value.phase)
        coVerify(exactly = 0) { repository.ask(any()) }
    }

    @Test
    fun `editing the query clears its error`() {
        val repository = mockk<AskSurfaceRepository>()
        viewModel = AskViewModel(StartAskUseCase(repository), sendAskAction, timestamp = { "now" })
        viewModel.submit()

        viewModel.onQueryChange("a gift")

        assertNull(viewModel.uiState.value.queryError)
    }

    @Test
    fun `asking again replaces the previous surface in one step`() {
        askAndShowQuestions()
        val secondId = "ask-second"
        coEvery { startAsk("something fresh") } returns
            batch(AskFixtures.QUESTIONS.replace(ASK_SURFACE_ID, secondId)).asRight()
        viewModel.onQueryChange("something fresh")

        viewModel.submit()

        assertEquals(secondId, showing().surface.id)
    }

    @Test
    fun `asking again with the same surface id still applies because the old one is deleted first`() {
        askAndShowQuestions()
        coEvery { startAsk("again") } returns questions.asRight()
        viewModel.onQueryChange("again")

        viewModel.submit()

        assertEquals(ASK_SURFACE_ID, showing().surface.id)
    }

    @Test
    fun `a value change edits the surface data`() {
        askAndShowQuestions()

        viewModel.onSurfaceEvent(SurfaceEvent.ValueChanged(ASK_SURFACE_ID, "/answers/family", JsonPrimitive("FRESH")))

        val data = showing().surface.data.toString()
        assertTrue(""""family":"FRESH"""" in data, data)
    }

    @Test
    fun `answer_questions sends the edited answers and applies the reply`() {
        askAndShowQuestions()
        viewModel.onSurfaceEvent(SurfaceEvent.ValueChanged(ASK_SURFACE_ID, "/answers/family", JsonPrimitive("FRESH")))
        val sent = slot<SurfaceAction>()
        coEvery { sendAskAction(capture(sent)) } returns results.asRight()

        viewModel.onSurfaceEvent(answerEvent())

        assertEquals("answer_questions", sent.captured.name)
        assertEquals("2026-10-20T10:00:00Z", sent.captured.timestamp)
        assertEquals(JsonPrimitive("FRESH"), sent.captured.context["family"])
        assertTrue("Cedar & Smoke" in showing().surface.data.toString())
        assertNull(showing().pending)
    }

    @Test
    fun `edit_answers sends the action and shows the reply`() {
        askAndShowQuestions()
        coEvery { sendAskAction(any()) } returns results.asRight()
        viewModel.onSurfaceEvent(answerEvent())
        val sent = slot<SurfaceAction>()
        coEvery { sendAskAction(capture(sent)) } returns questions.drop(1).asRight()

        viewModel.onSurfaceEvent(editEvent())

        assertEquals("edit_answers", sent.captured.name)
        assertNull(showing().pending)
        assertNull(showing().actionError)
    }

    @Test
    fun `the pending kind follows the action`() =
        runTest {
            askAndShowQuestions()
            val gate = CompletableDeferred<Result<List<SurfaceMessage>>>()
            coEvery { sendAskAction(any()) } coAnswers { gate.await() }

            viewModel.onSurfaceEvent(answerEvent())
            assertEquals(Pending.ANSWERING, showing().pending)
            gate.complete(results.asRight())
            assertNull(showing().pending)

            val editGate = CompletableDeferred<Result<List<SurfaceMessage>>>()
            coEvery { sendAskAction(any()) } coAnswers { editGate.await() }
            viewModel.onSurfaceEvent(editEvent())
            assertEquals(Pending.EDITING, showing().pending)
        }

    @Test
    fun `a second tap while an action is pending sends once and edits are ignored`() =
        runTest {
            askAndShowQuestions()
            val gate = CompletableDeferred<Result<List<SurfaceMessage>>>()
            coEvery { sendAskAction(any()) } coAnswers { gate.await() }

            viewModel.onSurfaceEvent(answerEvent())
            viewModel.onSurfaceEvent(answerEvent())
            viewModel.onSurfaceEvent(
                SurfaceEvent.ValueChanged(ASK_SURFACE_ID, "/answers/family", JsonPrimitive("FRESH")),
            )
            gate.complete(results.asRight())

            coVerify(exactly = 1) { sendAskAction(any()) }
            assertFalse("FRESH" in showing().surface.data.toString())
        }

    @Test
    fun `a failed action keeps the surface and answers and retry resends the same action`() {
        askAndShowQuestions()
        viewModel.onSurfaceEvent(SurfaceEvent.ValueChanged(ASK_SURFACE_ID, "/answers/family", JsonPrimitive("FRESH")))
        val sent = mutableListOf<SurfaceAction>()
        coEvery { sendAskAction(capture(sent)) } returns AppError.NetworkError.Timeout().asLeft()

        viewModel.onSurfaceEvent(answerEvent())

        assertIs<AppError.NetworkError.Timeout>(showing().actionError)
        assertNull(showing().pending)
        assertTrue(""""family":"FRESH"""" in showing().surface.data.toString())

        coEvery { sendAskAction(capture(sent)) } returns results.asRight()
        viewModel.retry()

        assertEquals(2, sent.size)
        assertEquals(sent[0], sent[1])
        assertNull(showing().actionError)
    }

    @Test
    fun `retry after a failed ask asks again with the kept query`() {
        coEvery { startAsk("a gift for my dad") } returns AppError.NetworkError.Timeout().asLeft()
        viewModel.onQueryChange("a gift for my dad")
        viewModel.submit()
        coEvery { startAsk("a gift for my dad") } returns questions.asRight()

        viewModel.retry()

        assertEquals(ASK_SURFACE_ID, showing().surface.id)
    }

    @Test
    fun `a component with no action sets actionError and keeps the surface without calling the server`() {
        askAndShowQuestions()
        val before = showing().surface

        viewModel.onSurfaceEvent(SurfaceEvent.ActionTriggered(ASK_SURFACE_ID, "heading"))

        assertIs<AppError.SurfaceError.Invalid>(showing().actionError)
        assertEquals(before, showing().surface)
        coVerify(exactly = 0) { sendAskAction(any()) }
    }

    private fun showResults(resultsBatch: List<SurfaceMessage> = results) {
        askAndShowQuestions()
        coEvery { sendAskAction(any()) } returns resultsBatch.asRight()
        viewModel.onSurfaceEvent(answerEvent())
        coEvery { sendAskAction(any()) } throws AssertionError("a card tap must not reach the server")
    }

    private fun cardEvent() = SurfaceEvent.ActionTriggered(ASK_SURFACE_ID, "card_1")

    private fun rate(value: String) {
        val rating = if (value == "up") SurfaceRating.UP else SurfaceRating.DOWN
        viewModel.onSurfaceEvent(SurfaceEvent.RatingChosen(ASK_SURFACE_ID, "provenance", rating))
    }

    @Test
    fun `a rating chosen on a component that cannot be rated sets actionError and sends nothing`() =
        runTest {
            showResults(batch(AskFixtures.RESULTS_AI_UNAVAILABLE))

            viewModel.onSurfaceEvent(SurfaceEvent.RatingChosen(ASK_SURFACE_ID, "provenance", SurfaceRating.UP))

            assertIs<AppError.SurfaceError.Invalid>(showing().actionError)
            coVerify(exactly = 1) { sendAskAction(any()) }
        }

    private fun storedRating() =
        showing()
            .surface.data.jsonObject["feedback"]
            ?.jsonObject
            ?.get("rating")

    @Test
    fun `rating the reasons sends rate_reasons with the rating and keeps the results on screen`() =
        runTest {
            showResults()
            val gate = CompletableDeferred<Result<List<SurfaceMessage>>>()
            val sent = slot<SurfaceAction>()
            coEvery { sendAskAction(capture(sent)) } coAnswers { gate.await() }
            val before = showing().surface

            rate("up")

            assertEquals("rate_reasons", sent.captured.name)
            assertEquals(JsonPrimitive("up"), sent.captured.context["rating"])
            assertNull(showing().pending)
            assertEquals(before.nodes, showing().surface.nodes)
            gate.complete(emptyList<SurfaceMessage>().asRight())
            assertEquals(JsonPrimitive("up"), storedRating())
        }

    @Test
    fun `a failed rating clears the chosen thumb and shows no error`() =
        runTest {
            showResults()
            coEvery { sendAskAction(any()) } returns AppError.NetworkError.Timeout().asLeft()

            rate("down")

            assertEquals(JsonNull, storedRating() ?: JsonNull)
            assertNull(showing().actionError)
            assertNull(showing().pending)
        }

    @Test
    fun `a rating never becomes the action retry resends`() =
        runTest {
            showResults()
            val sent = mutableListOf<SurfaceAction>()
            coEvery { sendAskAction(capture(sent)) } returns AppError.NetworkError.Timeout().asLeft()
            viewModel.onSurfaceEvent(editEvent())
            coEvery { sendAskAction(capture(sent)) } returns emptyList<SurfaceMessage>().asRight()
            rate("up")

            viewModel.retry()

            assertEquals(listOf("edit_answers", "rate_reasons", "edit_answers"), sent.map { it.name })
        }

    @Test
    fun `a rating while another action is with the server is ignored`() =
        runTest {
            showResults()
            val gate = CompletableDeferred<Result<List<SurfaceMessage>>>()
            coEvery { sendAskAction(any()) } coAnswers { gate.await() }
            viewModel.onSurfaceEvent(editEvent())

            rate("up")

            assertEquals(Pending.EDITING, showing().pending)
            assertEquals(JsonNull, storedRating())
            coVerify(exactly = 2) { sendAskAction(any()) }
        }

    @Test
    fun `Try again on an unavailable note resends through the answering state`() =
        runTest {
            showResults(batch(AskFixtures.RESULTS_AI_UNAVAILABLE))
            val gate = CompletableDeferred<Result<List<SurfaceMessage>>>()
            val sent = slot<SurfaceAction>()
            coEvery { sendAskAction(capture(sent)) } coAnswers { gate.await() }

            viewModel.onSurfaceEvent(SurfaceEvent.ActionTriggered(ASK_SURFACE_ID, "provenance"))

            assertEquals("retry_ask", sent.captured.name)
            assertEquals(Pending.ANSWERING, showing().pending)
            gate.complete(results.asRight())
            assertNull(showing().pending)
        }

    @Test
    fun `tapping a result card emits its listing id once and does not touch the server or the phase`() =
        runTest {
            showResults()
            val opened = mutableListOf<Int>()
            backgroundScope.launch(testDispatcher) { viewModel.openListing.toList(opened) }
            val before = showing()

            viewModel.onSurfaceEvent(cardEvent())

            assertEquals(listOf(7), opened)
            assertEquals(before, showing())
            assertNull(showing().pending)
            assertNull(showing().actionError)
            coVerify(exactly = 1) { sendAskAction(any()) }
        }

    @Test
    fun `a card tap never becomes the action retry resends`() =
        runTest {
            showResults()
            viewModel.onSurfaceEvent(cardEvent())

            viewModel.retry()

            coVerify(exactly = 1) { sendAskAction(any()) }
        }

    @Test
    fun `a card tap while an action is pending is ignored`() =
        runTest {
            askAndShowQuestions()
            val gate = CompletableDeferred<Result<List<SurfaceMessage>>>()
            coEvery { sendAskAction(any()) } coAnswers { gate.await() }
            viewModel.onSurfaceEvent(answerEvent())
            val opened = mutableListOf<Int>()
            backgroundScope.launch(testDispatcher) { viewModel.openListing.toList(opened) }

            viewModel.onSurfaceEvent(cardEvent())
            gate.complete(results.asRight())

            assertTrue(opened.isEmpty())
        }

    @Test
    fun `each tap emits the id of the card tapped`() =
        runTest {
            showResults()
            val opened = mutableListOf<Int>()
            backgroundScope.launch(testDispatcher) { viewModel.openListing.toList(opened) }

            viewModel.onSurfaceEvent(SurfaceEvent.ActionTriggered(ASK_SURFACE_ID, "card_2"))
            viewModel.onSurfaceEvent(SurfaceEvent.ActionTriggered(ASK_SURFACE_ID, "card_3"))

            assertEquals(listOf(8, 9), opened)
        }

    @Test
    fun `a card whose listing id does not resolve sets actionError, keeps the surface and opens nothing`() =
        runTest {
            val badId = batch(AskFixtures.RESULTS.replace(""""listingId":7,""", """"listingId":"7","""))
            showResults(badId)
            val opened = mutableListOf<Int>()
            backgroundScope.launch(testDispatcher) { viewModel.openListing.toList(opened) }
            val before = showing().surface

            viewModel.onSurfaceEvent(cardEvent())

            assertTrue(opened.isEmpty())
            assertIs<AppError.SurfaceError.Invalid>(showing().actionError)
            assertEquals(before, showing().surface)
            coVerify(exactly = 1) { sendAskAction(any()) }
        }

    @Test
    fun `asking shows Asking while the use case runs and Showing once it completes`() =
        runTest {
            val gate = CompletableDeferred<Result<List<SurfaceMessage>>>()
            coEvery { startAsk(any()) } coAnswers { gate.await() }
            viewModel.onQueryChange("a gift for my dad")

            viewModel.submit()
            assertEquals(AskPhase.Asking, viewModel.uiState.value.phase)
            gate.complete(questions.asRight())

            assertEquals(ASK_SURFACE_ID, showing().surface.id)
        }

    @Test
    fun `a failed re-ask from Showing replaces the surface with Failed and retry asks again`() {
        askAndShowQuestions()
        coEvery { startAsk("again") } returns AppError.NetworkError.NoConnection().asLeft()
        viewModel.onQueryChange("again")

        viewModel.submit()

        assertIs<AppError.NetworkError.NoConnection>(assertIs<AskPhase.Failed>(viewModel.uiState.value.phase).error)
        assertEquals("again", viewModel.uiState.value.query)
        coEvery { startAsk("again") } returns questions.asRight()
        viewModel.retry()
        assertEquals(ASK_SURFACE_ID, showing().surface.id)
    }

    @Test
    fun `an action reply the reducer rejects keeps the surface and sets actionError`() {
        askAndShowQuestions()
        val before = showing().surface
        val foreign = batch(AskFixtures.RESULTS.replace(ASK_SURFACE_ID, "ask-other"))
        coEvery { sendAskAction(any()) } returns foreign.asRight()

        viewModel.onSurfaceEvent(answerEvent())

        assertIs<AppError.SurfaceError.Invalid>(showing().actionError)
        assertEquals(before, showing().surface)
        assertNull(showing().pending)
    }

    @Test
    fun `startOver returns to the empty entry and keeps the query`() {
        askAndShowQuestions()

        viewModel.startOver()

        assertEquals(AskPhase.Entry, viewModel.uiState.value.phase)
        assertEquals("a gift for my dad", viewModel.uiState.value.query)
    }

    // A request that never answers, made the way the repository makes one: through the real safeApiCall,
    // with the call itself on an engine dispatcher. Cancelling it reaches the ViewModel only once the engine
    // winds down (runCurrent), after the round trip that replaced it has set its state, which is when a
    // swallowed cancellation would write an error over that state.
    private fun TestScope.neverAnswers(): suspend () -> Result<List<SurfaceMessage>> {
        val engine = StandardTestDispatcher(testScheduler)
        return {
            safeApiCall(
                onHttpError = { AppError.Unknown().asLeft() },
            ) { withContext(engine) { awaitCancellation() } }
        }
    }

    @Test
    fun `startOver during an ask lands on the entry and never on Failed`() =
        runTest {
            val hang = neverAnswers()
            coEvery { startAsk(any()) } coAnswers { hang() }
            viewModel.onQueryChange("a gift for my dad")
            viewModel.submit()
            runCurrent()

            viewModel.startOver()
            runCurrent()

            assertEquals(AskPhase.Entry, viewModel.uiState.value.phase)
        }

    @Test
    fun `a new ask that cancels an action round trip shows no action error`() =
        runTest {
            askAndShowQuestions()
            val hang = neverAnswers()
            coEvery { sendAskAction(any()) } coAnswers { hang() }
            viewModel.onSurfaceEvent(answerEvent())
            runCurrent()

            viewModel.submit()
            runCurrent()

            assertNull(showing().actionError)
            assertNull(showing().pending)
        }

    @Test
    fun `a round trip that runs long is flagged slow and the flag clears when it ends`() =
        runTest {
            val gate = CompletableDeferred<Result<List<SurfaceMessage>>>()
            coEvery { startAsk(any()) } coAnswers { gate.await() }
            viewModel.onQueryChange("a gift for my dad")

            viewModel.submit()
            advanceTimeBy(ASK_SLOW_AFTER_MS - 1)
            assertFalse(viewModel.uiState.value.isSlow)
            advanceTimeBy(2)
            assertTrue(viewModel.uiState.value.isSlow)
            gate.complete(questions.asRight())

            assertFalse(viewModel.uiState.value.isSlow)
        }
}
