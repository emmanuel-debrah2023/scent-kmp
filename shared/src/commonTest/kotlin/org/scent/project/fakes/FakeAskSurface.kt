package org.scent.project.fakes

import org.scent.project.domain.error.AppError
import org.scent.project.domain.repository.AskSurfaceRepository
import org.scent.project.domain.surface.SurfaceAction
import org.scent.project.domain.surface.SurfaceMessage
import org.scent.project.domain.util.Result
import org.scent.project.domain.util.asLeft

class FakeAskSurfaceRepository : AskSurfaceRepository {
    var result: Result<List<SurfaceMessage>> = AppError.Unknown().asLeft()
    var askCalls = 0
    var lastQuery: String? = null
    var lastAction: SurfaceAction? = null

    override suspend fun ask(query: String): Result<List<SurfaceMessage>> {
        askCalls++
        lastQuery = query
        return result
    }

    override suspend fun sendAction(action: SurfaceAction): Result<List<SurfaceMessage>> {
        lastAction = action
        return result
    }
}
