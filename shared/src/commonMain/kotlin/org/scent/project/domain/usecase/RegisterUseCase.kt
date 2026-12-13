package org.scent.project.domain.usecase

import org.scent.project.domain.model.AuthUser
import org.scent.project.domain.repository.AuthRepository
import org.scent.project.domain.util.Result
import org.scent.project.domain.validation.Validator

/**
 * Validates the form in the order it is shown (username, email, display name, password), then registers.
 * The first invalid field returns its error without a network call.
 */
open class RegisterUseCase(
    private val repository: AuthRepository,
) {
    open suspend operator fun invoke(
        email: String,
        password: String,
        username: String,
        displayName: String,
    ): Result<AuthUser> =
        Validator
            .validateUsername(username)
            .flatMap { Validator.validateEmail(email) }
            .flatMap { Validator.validateDisplayName(displayName) }
            .flatMap { Validator.validatePassword(password) }
            .flatMap { repository.register(email, password, username, displayName) }
}
