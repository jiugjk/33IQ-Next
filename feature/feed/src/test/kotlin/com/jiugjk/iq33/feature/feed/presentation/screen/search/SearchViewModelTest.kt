package com.jiugjk.iq33.feature.feed.presentation.screen.search

import com.jiugjk.iq33.feature.base.domain.result.Result
import com.jiugjk.iq33.feature.feed.domain.model.QuestionSummary
import com.jiugjk.iq33.feature.feed.domain.usecase.SearchQuestionsUseCase
import com.jiugjk.iq33.library.network.IqLoginRequiredException
import com.jiugjk.iq33.library.testutils.CoroutinesTestDispatcherExtension
import com.jiugjk.iq33.library.testutils.InstantTaskExecutorExtension
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.amshove.kluent.shouldBeEqualTo
import org.amshove.kluent.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@OptIn(ExperimentalCoroutinesApi::class)
@ExtendWith(InstantTaskExecutorExtension::class, CoroutinesTestDispatcherExtension::class)
class SearchViewModelTest {
    private val searchQuestionsUseCase = mockk<SearchQuestionsUseCase>()
    private val sut = SearchViewModel(searchQuestionsUseCase)

    @Test
    fun `a login page preserves the query and only login success resumes the search`() =
        runTest {
            coEvery { searchQuestionsUseCase("推理", 1) } returns
                Result.Failure(IqLoginRequiredException()) andThen Result.Success(listOf(question()))
            sut.onQueryChange("推理")
            advanceUntilIdle()
            sut.uiStateFlow.value.results shouldBeEqualTo SearchResults.Error(SearchError.LOGIN_REQUIRED)
            sut.uiStateFlow.value.query shouldBeEqualTo "推理"
            coVerify(exactly = 1) { searchQuestionsUseCase("推理", 1) }

            sut.onLoginSuccess()
            advanceUntilIdle()
            sut.onLoginSuccess()
            advanceUntilIdle()
            sut.uiStateFlow.value.results shouldBeEqualTo SearchResults.Content(listOf(question()))
            coVerify(exactly = 2) { searchQuestionsUseCase("推理", 1) }
        }

    @Test
    fun `an expired session on page two retains page one and resumes the correct page`() =
        runTest {
            val second = question().copy(id = 2)
            coEvery { searchQuestionsUseCase("推理", 1) } returns Result.Success(listOf(question()))
            coEvery { searchQuestionsUseCase("推理", 2) } returns
                Result.Failure(IqLoginRequiredException()) andThen Result.Success(listOf(second))
            sut.onQueryChange("推理")
            advanceUntilIdle()
            sut.onEndReached()
            advanceUntilIdle()
            sut.uiStateFlow.value.loadMoreError shouldBeEqualTo SearchError.LOGIN_REQUIRED
            sut.uiStateFlow.value.results shouldBeEqualTo SearchResults.Content(listOf(question()))
            sut.uiStateFlow.value.canStartLoadMore shouldBeEqualTo false

            sut.onLoginSuccess()
            advanceUntilIdle()
            sut.uiStateFlow.value.results shouldBeEqualTo SearchResults.Content(listOf(question(), second))
            sut.uiStateFlow.value.page shouldBeEqualTo 2
            coVerify(exactly = 1) { searchQuestionsUseCase("推理", 1) }
        }

    @Test
    fun `ordinary failures stay retryable and do not request a login`() =
        runTest {
            coEvery { searchQuestionsUseCase("推理", 1) } returns Result.Failure()
            sut.onQueryChange("推理")
            advanceUntilIdle()
            sut.onLoginSuccess()
            advanceUntilIdle()
            sut.uiStateFlow.value.results shouldBeEqualTo SearchResults.Error(SearchError.REQUEST_FAILED)
            coVerify(exactly = 1) { searchQuestionsUseCase("推理", 1) }
        }

    @Test
    fun `the query is part of the state, so the field can be restored from it`() =
        runTest {
            coEvery { searchQuestionsUseCase(any(), any()) } returns Result.Success(listOf(question()))

            sut.onQueryChange("推理")
            advanceUntilIdle()

            sut.uiStateFlow.value.query shouldBeEqualTo "推理"
            sut.uiStateFlow.value.results shouldBeInstanceOf SearchResults.Content::class
        }

    @Test
    fun `a result for a query the user has moved on from is discarded`() =
        runTest {
            val stale = SearchAction.SearchSuccess("旧词", listOf(question()))
            coEvery { searchQuestionsUseCase(any(), any()) } returns Result.Success(emptyList())
            sut.onQueryChange("新词")
            advanceUntilIdle()

            val before = sut.uiStateFlow.value

            stale.reduce(before) shouldBeEqualTo before
        }

    @Test
    fun `clearing the query resets the results without searching for an empty string`() =
        runTest {
            coEvery { searchQuestionsUseCase(any(), any()) } returns Result.Success(listOf(question()))
            sut.onQueryChange("推理")
            advanceUntilIdle()

            sut.onQueryChange("")
            advanceUntilIdle()

            sut.uiStateFlow.value.query shouldBeEqualTo ""
            sut.uiStateFlow.value.results shouldBeInstanceOf SearchResults.Idle::class
        }

    @Test
    fun `re-submitting the query already on screen does not search again`() =
        runTest {
            var calls = 0
            coEvery { searchQuestionsUseCase(any(), any()) } coAnswers {
                calls++
                Result.Success(listOf(question()))
            }

            sut.onQueryChange("推理")
            advanceUntilIdle()
            sut.onQueryChange("推理")
            advanceUntilIdle()

            calls shouldBeEqualTo 1
        }

    private fun question() = QuestionSummary(id = 1, title = "题", tags = emptyList(), upvoteCount = 0, commentCount = 0)
}
