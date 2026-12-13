package org.scent.project.domain.usecase

import org.scent.project.domain.model.AuthUser
import org.scent.project.domain.repository.AuthRepository
import org.scent.project.domain.util.Result
import org.scent.project.domain.validation.Validator

/** Validates the credentials, then signs in; the first invalid field returns its error without a network call. */
open class LoginUseCase(
    private val repository: AuthRepository,
) {
    open suspend operator fun invoke(
        email: String,
        password: String,
    ): Result<AuthUser> =
        Validator
            .validateEmail(email)
            .flatMap { Validator.validatePassword(password) }
            .flatMap { repository.login(email, password) }
}
