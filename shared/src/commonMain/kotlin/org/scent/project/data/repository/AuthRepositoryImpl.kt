package org.scent.project.data.repository

import io.ktor.client.plugins.ResponseException
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import org.scent.project.data.local.TokenStorage
import org.scent.project.data.local.dao.UserDao
import org.scent.project.data.mapper.AuthMapper.toAuthUser
import org.scent.project.data.mapper.toUserEntity
import org.scent.project.data.remote.api.AuthApi
import org.scent.project.data.remote.dto.LoginRequest
import org.scent.project.data.remote.dto.RegisterRequest
import org.scent.project.domain.error.AppError
import org.scent.project.domain.model.AuthState
import org.scent.project.domain.model.AuthUser
import org.scent.project.domain.repository.AuthRepository
import org.scent.project.domain.util.Result
import org.scent.project.domain.util.asLeft
import org.scent.project.domain.util.asRight
import org.scent.project.domain.validation.Validator
import org.scent.project.domain.validation.ValidatorContract

class AuthRepositoryImpl(
    private val api: AuthApi,
    private val tokenStorage: TokenStorage,
    private val userDao: UserDao,
    private val validator: ValidatorContract = Validator,
) : AuthRepository {
    @Suppress("ktlint:standard:backing-property-naming") // exposed via overridden observeAuthState(), not a property
    private val _authState = MutableStateFlow<AuthState>(AuthState.Unknown)

    /** Seeds Room so UserRepository.getProfileFlow resolves for the signed-in user. */
    private suspend fun cacheProfile(user: AuthUser) {
        userDao.upsertUser(user.toUserEntity())
    }

    // -------------------------------------------------------------------------
    // observeAuthState
    // -------------------------------------------------------------------------

    override fun observeAuthState(): Flow<AuthState> =
        _authState.onStart {
            if (_authState.value is AuthState.Unknown) {
                hydrateFromStorage()
            }
        }

    /**
     * Reads the stored token and, if present, validates it against the backend.
     * Called once when the first collector subscribes and state is still [AuthState.Unknown].
     */
    private suspend fun hydrateFromStorage() {
        val tokenResult = tokenStorage.getToken()
        val token = tokenResult.getOrNull()

        if (token == null) {
            // No token stored — user is not authenticated
            _authState.value = AuthState.Unauthenticated
            return
        }

        // Token present — verify it with the backend
        try {
            val meResponse = api.getCurrentUser(token)
            val userResult = meResponse.toAuthUser(token)
            userResult.fold(
                ifLeft = {
                    // Parse error on a stored token — token is present but server returned
                    // malformed data. Treat the session as invalid and force re-login.
                    tokenStorage.clearToken()
                    _authState.value = AuthState.Unauthenticated
                },
                ifRight = { user ->
                    cacheProfile(user)
                    _authState.value = AuthState.Authenticated(user)
                },
            )
        } catch (e: ResponseException) {
            if (e.response.status == HttpStatusCode.Unauthorized) tokenStorage.clearToken()
            // TODO(fix/session-lifecycle): any other status (a Render cold start answers 502/503) signs the
            //  user out though the token may still be good. It must not stay Unknown: that is the splash
            //  gate and nothing retries hydration. Keep the session and retry instead.
            _authState.value = AuthState.Unauthenticated
        } catch (e: CancellationException) {
            // The collector left mid-hydration. State stays Unknown, so the next collector hydrates again.
            throw e
        } catch (e: Exception) {
            // Network / timeout / parse errors during hydration.
            // Decision: Safe default to Unauthenticated to allow user to try logging in again
            // or use the app in offline mode if supported.
            _authState.value = AuthState.Unauthenticated
        }
    }

    // -------------------------------------------------------------------------
    // register
    // -------------------------------------------------------------------------

    override suspend fun register(
        email: String,
        password: String,
        username: String,
        displayName: String,
    ): Result<AuthUser> {
        // Validate inputs before any network call
        validator.validateEmail(email).onLeft { return it.asLeft() }
        validator.validatePassword(password).onLeft { return it.asLeft() }
        validator.validateUsername(username).onLeft { return it.asLeft() }
        validator.validateDisplayName(displayName).onLeft { return it.asLeft() }

        return safeApiCall(
            onHttpError = { status ->
                when (status) {
                    409 -> AppError.AuthError.UserAlreadyExists().asLeft()
                    else -> AppError.NetworkError.ServerError(statusCode = status).asLeft()
                }
            },
        ) {
            val response =
                api.register(
                    RegisterRequest(
                        email = email,
                        password = password,
                        username = username,
                        displayName = displayName,
                    ),
                )
            val userResult = response.toAuthUser()
            userResult.fold(
                ifLeft = { it.asLeft() },
                ifRight = { user ->
                    tokenStorage.saveToken(user.token)
                    cacheProfile(user)
                    _authState.value = AuthState.Authenticated(user)
                    user.asRight()
                },
            )
        }
    }

    // -------------------------------------------------------------------------
    // login
    // -------------------------------------------------------------------------

    override suspend fun login(
        email: String,
        password: String,
    ): Result<AuthUser> {
        // Validate inputs before any network call
        validator.validateEmail(email).onLeft { return it.asLeft() }
        validator.validatePassword(password).onLeft { return it.asLeft() }

        return safeApiCall(
            onHttpError = { status ->
                when (status) {
                    401 -> AppError.AuthError.InvalidCredentials().asLeft()
                    else -> AppError.NetworkError.ServerError(statusCode = status).asLeft()
                }
            },
        ) {
            val response = api.login(LoginRequest(email = email, password = password))
            val userResult = response.toAuthUser()
            userResult.fold(
                ifLeft = { it.asLeft() },
                ifRight = { user ->
                    tokenStorage.saveToken(user.token)
                    cacheProfile(user)
                    _authState.value = AuthState.Authenticated(user)
                    user.asRight()
                },
            )
        }
    }

    // -------------------------------------------------------------------------
    // getCurrentUser
    // -------------------------------------------------------------------------

    override suspend fun getCurrentUser(): Result<AuthUser> {
        val tokenResult = tokenStorage.getToken()
        val token =
            tokenResult.getOrNull()
                ?: return AppError.AuthError.Unauthorized().asLeft()

        return safeApiCall(
            onHttpError = { status ->
                when (status) {
                    401 -> {
                        tokenStorage.clearToken()
                        _authState.value = AuthState.Unauthenticated
                        AppError.AuthError.TokenExpired().asLeft()
                    }
                    404 -> AppError.AuthError.Unauthorized().asLeft()
                    else -> AppError.NetworkError.ServerError(statusCode = status).asLeft()
                }
            },
        ) {
            val meResponse = api.getCurrentUser(token)
            val userResult = meResponse.toAuthUser(token)
            userResult.fold(
                ifLeft = { it.asLeft() },
                ifRight = { user ->
                    cacheProfile(user)
                    _authState.value = AuthState.Authenticated(user)
                    user.asRight()
                },
            )
        }
    }

    // -------------------------------------------------------------------------
    // logout
    // -------------------------------------------------------------------------

    override suspend fun logout(): Result<Unit> {
        val clearResult = tokenStorage.clearToken()
        if (clearResult.isLeft) return clearResult
        _authState.value = AuthState.Unauthenticated
        return Unit.asRight()
    }
}
