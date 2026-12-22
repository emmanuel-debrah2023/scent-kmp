# Agent Instructions for Fragrance Social Commerce Android App

> **UI platform rules:** which component to use, Material 3 / Apple HIG rules, and Android-vs-iOS behaviour live in [`platform-guidelines.md`](platform-guidelines.md).

## Project Context
You are working on a Kotlin-based Android application for a fragrance social commerce platform. The app uses Jetpack Compose, MVVM architecture, and Kotlin Multiplatform for shared business logic.

## Core Architecture Principles

### 1. Null Safety and Serialization Strategy

**CRITICAL**: Balance between null safety and real-world API reliability. Use nullable properties defensively for API responses, but enforce non-null contracts in domain models.

#### API Data Transfer Objects (DTOs) - Nullable by Default
```kotlin
// shared/src/commonMain/kotlin/data/dto/ApiDtos.kt

/**
 * API DTOs should use nullable properties to handle:
 * - Unreliable server responses
 * - Missing fields in API responses
 * - Backward compatibility with API changes
 * - Malformed JSON without crashing
 */

@Serializable
data class FragranceDto(
    val id: String? = null,                    // Nullable - server might not return it
    val name: String? = null,                  // Nullable - handle missing data
    val brand: String? = null,
    val description: String? = null,
    @SerialName("image_urls")
    val imageUrls: List<String>? = null,       // Nullable list
    @SerialName("release_year")
    val releaseYear: Int? = null,
    val gender: String? = null,
    val concentration: String? = null,
    @SerialName("top_notes")
    val topNotes: List<String>? = null,
    @SerialName("middle_notes")
    val middleNotes: List<String>? = null,
    @SerialName("base_notes")
    val baseNotes: List<String>? = null,
    @SerialName("main_accords")
    val mainAccords: List<String>? = null,
    @SerialName("average_rating")
    val averageRating: Double? = null,
    @SerialName("review_count")
    val reviewCount: Int? = null,
    @SerialName("fragella_id")
    val fragellaId: String? = null
)

@Serializable
data class UserDto(
    val id: String? = null,
    val username: String? = null,
    @SerialName("display_name")
    val displayName: String? = null,
    val email: String? = null,
    @SerialName("profile_image_url")
    val profileImageUrl: String? = null,
    val bio: String? = null,
    val location: String? = null,
    @SerialName("follower_count")
    val followerCount: Int? = null,
    @SerialName("following_count")
    val followingCount: Int? = null,
    @SerialName("created_at")
    val createdAt: Long? = null,
    @SerialName("is_verified_seller")
    val isVerifiedSeller: Boolean? = null
)

@Serializable
data class PostDto(
    val id: String? = null,
    @SerialName("user_id")
    val userId: String? = null,
    @SerialName("content_format")
    val contentFormat: String? = null,          // String, not enum - handle unknown values
    @SerialName("text_content")
    val textContent: String? = null,
    @SerialName("media_urls")
    val mediaUrls: List<String>? = null,
    @SerialName("fragrance_ids")
    val fragranceIds: List<String>? = null,
    val hashtags: List<String>? = null,
    @SerialName("like_count")
    val likeCount: Int? = null,
    @SerialName("comment_count")
    val commentCount: Int? = null,
    @SerialName("share_count")
    val shareCount: Int? = null,
    @SerialName("created_at")
    val createdAt: Long? = null,
    @SerialName("listing_data")
    val listingData: List<PostListingDto>? = null
)

@Serializable
data class PostListingDto(
    @SerialName("fragrance_id")
    val fragranceId: String? = null,
    val price: Double? = null,
    val condition: String? = null,
    @SerialName("is_negotiable")
    val isNegotiable: Boolean? = null
)

@Serializable
data class ApiResponseDto<T>(
    val success: Boolean? = null,
    val data: T? = null,
    val error: String? = null,
    val message: String? = null,               // Additional error details
    val timestamp: Long? = null
)
```

#### Domain Models - Non-Null with Defaults
```kotlin
// shared/src/commonMain/kotlin/domain/model/DomainModels.kt

/**
 * Domain models enforce business rules and data integrity.
 * Use non-null properties with sensible defaults.
 * Never expose nullable properties to UI layer unless semantically meaningful.
 */

data class Fragrance(
    val id: String,
    val name: String,
    val brand: String,
    val imageUrls: List<String> = emptyList(),
    val description: String = "",
    val releaseYear: Int? = null,              // Legitimately unknown - keep nullable
    val gender: FragranceGender = FragranceGender.UNISEX,
    val concentration: String = "",
    val topNotes: List<String> = emptyList(),
    val middleNotes: List<String> = emptyList(),
    val baseNotes: List<String> = emptyList(),
    val mainAccords: List<String> = emptyList(),
    val averageRating: Double = 0.0,
    val reviewCount: Int = 0,
    val fragellaId: String? = null
)

enum class FragranceGender {
    MASCULINE, FEMININE, UNISEX;
    
    companion object {
        fun fromString(value: String?): FragranceGender {
            return when (value?.lowercase()) {
                "masculine", "male", "men" -> MASCULINE
                "feminine", "female", "women" -> FEMININE
                else -> UNISEX
            }
        }
    }
}

data class User(
    val id: Int,
    val username: String,
    val displayName: String,
    val email: String,
    val profileImageUrl: String = "",
    val bio: String = "",
    val location: String = "",
    val followerCount: Int = 0,
    val followingCount: Int = 0,
    val createdAt: Long,
    val isVerifiedSeller: Boolean = false
)

data class Post(
    val id: String,
    val userId: String,
    val contentFormat: ContentFormat,
    val textContent: String = "",
    val mediaUrls: List<String> = emptyList(),
    val fragranceIds: List<String>,            // Non-empty list required
    val hashtags: List<String> = emptyList(),
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    val shareCount: Int = 0,
    val createdAt: Long,
    val listingData: List<PostListing> = emptyList()
)

enum class ContentFormat {
    TEXT, PHOTO, VIDEO;
    
    companion object {
        fun fromString(value: String?): ContentFormat {
            return when (value?.uppercase()) {
                "TEXT" -> TEXT
                "PHOTO", "IMAGE" -> PHOTO
                "VIDEO" -> VIDEO
                else -> TEXT // Default fallback
            }
        }
    }
}

data class PostListing(
    val fragranceId: String,
    val price: Double,
    val condition: String,
    val isNegotiable: Boolean = false
)
```

#### Wire Contract Names Live in `contracts`

**CRITICAL**: Any name both the client and the server put on the wire is defined once, in the `contracts` module. That covers DTOs and, just as importantly, the things DTOs don't: query parameter names, path segments and header names. `shared` and `server` both depend on `contracts`, so a single constant is the only copy either side can read.

```kotlin
// contracts/src/commonMain/kotlin/org/scent/project/data/remote/api/FragranceQueryParams.kt
object FragranceQueryParams {
    const val QUERY = "query"
    const val CURSOR = "cursor"
    const val LIMIT = "limit"
}

// Client: shared/.../data/remote/api/FragranceApi.kt
parameter(FragranceQueryParams.QUERY, query)

// Server: server/.../routing/FragranceRoutes.kt
call.request.queryParameters[FragranceQueryParams.QUERY]
```

A shared constant stops the two sides drifting apart, but a rename of the constant still changes the wire silently for every other caller (Maestro flows, curl scripts, older builds). So the client-side API test pins the **literal** string, not the constant:

```kotlin
// shared/src/commonTest/.../data/remote/api/FragranceApiTest.kt
assertEquals("baccarat", lastUrl?.parameters?.get("query"))   // ✅ literal pins the wire
assertNull(lastUrl?.parameters?.get("q"))
```

Server route tests may use the constant. A server test that calls the route with a hand-written name proves nothing about what the client sends; that gap is how `?q=` versus `?query=` shipped.

#### Mapper Pattern - Safe Conversion from DTO to Domain

**CRITICAL**: All DTO to Domain conversions MUST return `Either<AppError, DomainModel>`

```kotlin
// shared/src/commonMain/kotlin/data/mapper/FragranceMapper.kt

object FragranceMapper {
    
    /**
     * Maps nullable DTO to non-null Domain model.
     * Returns Left(AppError.NetworkError.ParseError) if required fields are missing.
     */
    fun FragranceDto.toDomain(): Result<Fragrance> {
        // Validate required fields
        if (id.isNullOrBlank()) {
            return AppError.NetworkError.ParseError(
                message = "Fragrance ID is missing from server response"
            ).asLeft()
        }
        
        if (name.isNullOrBlank()) {
            return AppError.NetworkError.ParseError(
                message = "Fragrance name is missing from server response"
            ).asLeft()
        }
        
        if (brand.isNullOrBlank()) {
            return AppError.NetworkError.ParseError(
                message = "Fragrance brand is missing from server response"
            ).asLeft()
        }
        
        return Fragrance(
            id = id,
            name = name,
            brand = brand,
            imageUrls = imageUrls?.filterNotNull() ?: emptyList(),
            description = description ?: "",
            releaseYear = releaseYear,
            gender = FragranceGender.fromString(gender),
            concentration = concentration ?: "",
            topNotes = topNotes?.filterNotNull() ?: emptyList(),
            middleNotes = middleNotes?.filterNotNull() ?: emptyList(),
            baseNotes = baseNotes?.filterNotNull() ?: emptyList(),
            mainAccords = mainAccords?.filterNotNull() ?: emptyList(),
            averageRating = averageRating ?: 0.0,
            reviewCount = reviewCount ?: 0,
            fragellaId = fragellaId
        ).asRight()
    }
    
    /**
     * Maps list of DTOs, filtering out invalid entries.
     * Never crashes - always returns a valid list (potentially empty).
     */
    fun List<FragranceDto>.toDomainList(): List<Fragrance> {
        return mapNotNull { dto ->
            dto.toDomain().getOrNull()
        }
    }
}

object UserMapper {
    
    fun UserDto.toDomain(): Result<User> {
        if (id.isNullOrBlank()) {
            return AppError.NetworkError.ParseError(
                message = "User ID is missing"
            ).asLeft()
        }
        
        if (username.isNullOrBlank()) {
            return AppError.NetworkError.ParseError(
                message = "Username is missing"
            ).asLeft()
        }
        
        if (email.isNullOrBlank()) {
            return AppError.NetworkError.ParseError(
                message = "Email is missing"
            ).asLeft()
        }
        
        if (createdAt == null) {
            return AppError.NetworkError.ParseError(
                message = "Created timestamp is missing"
            ).asLeft()
        }
        
        return User(
            id = id,
            username = username,
            displayName = displayName ?: username, // Fallback to username
            email = email,
            profileImageUrl = profileImageUrl ?: "",
            bio = bio ?: "",
            location = location ?: "",
            followerCount = followerCount ?: 0,
            followingCount = followingCount ?: 0,
            createdAt = createdAt,
            isVerifiedSeller = isVerifiedSeller ?: false
        ).asRight()
    }
}

object PostMapper {
    
    fun PostDto.toDomain(): Result<Post> {
        if (id.isNullOrBlank()) {
            return AppError.NetworkError.ParseError(
                message = "Post ID is missing"
            ).asLeft()
        }
        
        if (userId.isNullOrBlank()) {
            return AppError.NetworkError.ParseError(
                message = "User ID is missing"
            ).asLeft()
        }
        
        if (fragranceIds.isNullOrEmpty()) {
            return AppError.NetworkError.ParseError(
                message = "Post must have at least one fragrance linked"
            ).asLeft()
        }
        
        if (createdAt == null) {
            return AppError.NetworkError.ParseError(
                message = "Created timestamp is missing"
            ).asLeft()
        }
        
        return Post(
            id = id,
            userId = userId,
            contentFormat = ContentFormat.fromString(contentFormat),
            textContent = textContent ?: "",
            mediaUrls = mediaUrls?.filterNotNull() ?: emptyList(),
            fragranceIds = fragranceIds.filterNotNull(),
            hashtags = hashtags?.filterNotNull() ?: emptyList(),
            likeCount = likeCount ?: 0,
            commentCount = commentCount ?: 0,
            shareCount = shareCount ?: 0,
            createdAt = createdAt,
            listingData = listingData?.mapNotNull { it.toPostListing() } ?: emptyList()
        ).asRight()
    }
    
    private fun PostListingDto.toPostListing(): PostListing? {
        val fragranceId = fragranceId ?: return null
        val price = price ?: return null
        val condition = condition ?: return null
        
        return PostListing(
            fragranceId = fragranceId,
            price = price,
            condition = condition,
            isNegotiable = isNegotiable ?: false
        )
    }
}
```

#### Mapper Placement: Data Mappers vs UI Mappers

Scent has two kinds of mapper, and each lives with the layer that owns its output:

| Mapper | Converts | Lives in | Returns |
|---|---|---|---|
| Data mapper | DTO or Room entity → domain model | `shared/.../data/mapper/<Model>Mapper.kt` | `Either<AppError, T>` (the input is untrusted) |
| UI mapper | domain model → `*Ui` model for one screen | `composeApp/.../ui/<feature>/<Feature>Mapper.kt`, next to the screen and ViewModel | the `*Ui` model directly (domain models are already valid) |

A UI mapper owns every display decision: formatted strings, plurals, accessibility labels, star counts, placeholder choice. Composables render its output and nothing else.

```kotlin
// composeApp/src/commonMain/kotlin/ui/home/VideoPostMapper.kt
data class VideoPostUi(/* display-ready fields */)

internal fun Post.toVideoPostUi(likeOverride: LikeResult? = null): VideoPostUi
```

- ✅ One `<Feature>Mapper.kt` per screen feature (`AskUiMapper`, `CommunityFeedMapper`, `VideoPostMapper`, `HomeFragrancesMapper`), with `internal` or `private` extension functions.
- ✅ A `*Ui` model used by a shared `ui/components` composable lives beside that component, so components never depend on a feature package. The feature mapper still produces it.
- ❌ Don't put UI mapping in `shared/data/mapper`; display strings are not a data-layer concern.
- ❌ Don't map inside a screen file or a ViewModel. A private `toXUiModel()` at the bottom of `XScreen.kt` belongs in `XMapper.kt`.

#### Repository Implementation with Safe Mapping

```kotlin
// shared/src/commonMain/kotlin/data/repository/FragranceRepositoryImpl.kt

class FragranceRepositoryImpl(
    private val apiClient: ApiClient,
    private val cachedFragranceDao: CachedFragranceDao
) : FragranceRepository {
    
    override suspend fun searchFragrances(
        query: String,
        cursor: String?,
        limit: Int
    ): Result<List<Fragrance>> {
        return try {
            val response: ApiResponseDto<List<FragranceDto>> = 
                apiClient.searchFragrances(query, cursor, limit)
            
            // Handle nullable API response
            if (response.success != true) {
                return AppError.NetworkError.ServerError(
                    statusCode = 0,
                    message = response.error ?: response.message ?: "Unknown error"
                ).asLeft()
            }
            
            val dtos = response.data ?: emptyList()
            
            // Safely map DTOs to domain models
            // Invalid entries are filtered out, not causing crashes
            val fragrances = dtos.toDomainList()
            
            // Even if all DTOs were invalid, return empty list (not an error)
            fragrances.asRight()
            
        } catch (e: SerializationException) {
            AppError.NetworkError.ParseError(
                message = "Failed to parse server response: ${e.message}",
                cause = e
            ).asLeft()
        } catch (e: UnknownHostException) {
            AppError.NetworkError.NoConnection().asLeft()
        } catch (e: SocketTimeoutException) {
            AppError.NetworkError.Timeout().asLeft()
        } catch (e: Exception) {
            AppError.Unknown(
                message = "Unexpected error: ${e.message}",
                cause = e
            ).asLeft()
        }
    }
    
    override suspend fun getFragranceById(id: String): Result<Fragrance> {
        return try {
            val response: ApiResponseDto<FragranceDto> = 
                apiClient.getFragrance(id)
            
            if (response.success != true) {
                return AppError.ContentError.FragranceNotFound(
                    fragranceId = id
                ).asLeft()
            }
            
            val dto = response.data
            if (dto == null) {
                return AppError.ContentError.FragranceNotFound(
                    fragranceId = id
                ).asLeft()
            }
            
            // Map DTO to domain - returns Either
            dto.toDomain()
            
        } catch (e: SerializationException) {
            AppError.NetworkError.ParseError(
                message = "Failed to parse fragrance data",
                cause = e
            ).asLeft()
        } catch (e: Exception) {
            AppError.Unknown(
                message = "Failed to fetch fragrance: ${e.message}",
                cause = e
            ).asLeft()
        }
    }
}
```

#### JSON Configuration for Lenient Parsing

```kotlin
// shared/src/commonMain/kotlin/network/JsonConfig.kt

val JsonConfig = Json {
    // Lenient parsing - don't crash on malformed JSON
    isLenient = true
    
    // Ignore unknown keys - API might add new fields
    ignoreUnknownKeys = true
    
    // Don't crash if server sends null for non-nullable field
    coerceInputValues = true
    
    // Use defaults when values are missing
    encodeDefaults = true
    
    // Pretty print for debugging
    prettyPrint = BuildConfig.DEBUG
    
    // Handle polymorphic types
    classDiscriminator = "type"
}

// Usage in Ktor client
HttpClient(OkHttp) {
    install(ContentNegotiation) {
        json(JsonConfig)
    }
}
```

### 2. Null Safety Best Practices

#### ✅ DO: Use Nullable DTOs with Safe Mapping
```kotlin
// ✅ CORRECT: DTO is nullable, domain is not
@Serializable
data class FragranceDto(
    val id: String? = null,      // Nullable - might be missing
    val name: String? = null
)

data class Fragrance(
    val id: String,              // Non-null - required for business logic
    val name: String
)

fun FragranceDto.toDomain(): Result<Fragrance> {
    if (id == null || name == null) {
        return AppError.NetworkError.ParseError().asLeft()
    }
    return Fragrance(id, name).asRight()
}
```

#### ✅ DO: Provide Sensible Defaults
```kotlin
// ✅ CORRECT: Non-null with defaults
data class User(
    val id: Int,
    val username: String,
    val bio: String = "",                    // Default empty string
    val profileImageUrl: String = "",        // Default empty string
    val followerCount: Int = 0,              // Default to zero
    val tags: List<String> = emptyList()     // Default empty list
)
```

#### ✅ DO: Use Nullable Only When Semantically Meaningful
```kotlin
// ✅ CORRECT: Nullable when absence has meaning
data class Fragrance(
    val id: String,
    val name: String,
    val releaseYear: Int? = null,            // Nullable - legitimately unknown
    val discontinuedDate: Long? = null       // Nullable - not all are discontinued
)
```

#### ❌ DON'T: Use Non-Null DTOs
```kotlin
// ❌ WRONG: Will crash if server doesn't send field
@Serializable
data class FragranceDto(
    val id: String,              // Crash if missing!
    val name: String             // Crash if missing!
)
```

#### ❌ DON'T: Expose Nullable Domain Models to UI
```kotlin
// ❌ WRONG: UI has to null-check everything
data class Fragrance(
    val id: String?,             // UI must handle null
    val name: String?,           // UI must handle null
    val brand: String?           // UI must handle null
)

// ✅ CORRECT: UI gets clean, non-null data
data class Fragrance(
    val id: String,
    val name: String,
    val brand: String
)
```

#### ❌ DON'T: Use !! (Force Unwrap)
```kotlin
// ❌ WRONG: Can crash at runtime
val name = dto.name!!        // Crash if null

// ✅ CORRECT: Handle null safely
val name = dto.name ?: "Unknown"
```

### 3. Safe Collection Handling

```kotlin
// ✅ CORRECT: Filter out nulls, never crash
@Serializable
data class PostDto(
    val tags: List<String?>? = null
)

fun PostDto.toDomain(): Post {
    return Post(
        // Handle nullable list and nullable elements
        tags = tags?.filterNotNull() ?: emptyList()
    )
}

// ✅ CORRECT: Safe iteration
fun processFragrances(fragrances: List<FragranceDto>?) {
    fragrances?.forEach { dto ->
        dto.toDomain().onRight { fragrance ->
            // Only process valid fragrances
        }
    }
}
```

### 4. Error Handling for Parse Failures

```kotlin
sealed class AppError {
    // ... existing errors ...
    
    sealed class NetworkError : AppError() {
        data class ParseError(
            override val message: String = "Failed to parse server response",
            override val cause: Throwable? = null,
            val fieldName: String? = null,           // Which field failed
            val receivedValue: String? = null        // What value was received
        ) : NetworkError()
    }
}

// Usage in mapper
fun FragranceDto.toDomain(): Result<Fragrance> {
    if (id.isNullOrBlank()) {
        return AppError.NetworkError.ParseError(
            message = "Fragrance ID is required but was missing",
            fieldName = "id",
            receivedValue = id
        ).asLeft()
    }
    // ... rest of mapping
}
```

---

## Core Architecture Principles (Continued)

**CRITICAL**: All operations that can fail MUST use `Either<AppError, T>` pattern. Never throw exceptions for expected failures.

#### Error Type Hierarchy
```kotlin
// shared/src/commonMain/kotlin/domain/error/AppError.kt
sealed class AppError {
    abstract val message: String
    abstract val cause: Throwable?
    
    // Network Errors
    sealed class NetworkError : AppError() {
        data class NoConnection(
            override val message: String = "No internet connection available",
            override val cause: Throwable? = null
        ) : NetworkError()
        
        data class Timeout(
            override val message: String = "Request timed out. Please try again",
            override val cause: Throwable? = null
        ) : NetworkError()
        
        data class ServerError(
            val statusCode: Int,
            override val message: String = "Server error occurred (Code: $statusCode)",
            override val cause: Throwable? = null
        ) : NetworkError()
        
        data class ParseError(
            override val message: String = "Failed to parse server response",
            override val cause: Throwable? = null
        ) : NetworkError()
    }
    
    // Authentication Errors
    sealed class AuthError : AppError() {
        data class InvalidCredentials(
            override val message: String = "Invalid email or password",
            override val cause: Throwable? = null
        ) : AuthError()
        
        data class UserAlreadyExists(
            override val message: String = "An account with this email already exists",
            override val cause: Throwable? = null
        ) : AuthError()
        
        data class TokenExpired(
            override val message: String = "Your session has expired. Please login again",
            override val cause: Throwable? = null
        ) : AuthError()
        
        data class Unauthorized(
            override val message: String = "You are not authorized to perform this action",
            override val cause: Throwable? = null
        ) : AuthError()
    }
    
    // Validation Errors
    sealed class ValidationError : AppError() {
        data class InvalidEmail(
            override val message: String = "Please enter a valid email address",
            override val cause: Throwable? = null
        ) : ValidationError()
        
        data class PasswordTooShort(
            val minLength: Int = 8,
            override val message: String = "Password must be at least $minLength characters",
            override val cause: Throwable? = null
        ) : ValidationError()
        
        data class RequiredFieldEmpty(
            val fieldName: String,
            override val message: String = "$fieldName is required",
            override val cause: Throwable? = null
        ) : ValidationError()
        
        data class InvalidInput(
            val fieldName: String,
            override val message: String = "Invalid $fieldName",
            override val cause: Throwable? = null
        ) : ValidationError()
    }
    
    // Content Errors
    sealed class ContentError : AppError() {
        data class FragranceNotFound(
            val fragranceId: String,
            override val message: String = "Fragrance not found",
            override val cause: Throwable? = null
        ) : ContentError()
        
        data class PostNotFound(
            val postId: String,
            override val message: String = "Post not found",
            override val cause: Throwable? = null
        ) : ContentError()
        
        data class UploadFailed(
            override val message: String = "Failed to upload media. Please try again",
            override val cause: Throwable? = null
        ) : ContentError()
        
        data class InsufficientPermissions(
            override val message: String = "You don't have permission to perform this action",
            override val cause: Throwable? = null
        ) : ContentError()
    }
    
    // Storage Errors
    sealed class StorageError : AppError() {
        data class ReadFailed(
            override val message: String = "Failed to read data from storage",
            override val cause: Throwable? = null
        ) : StorageError()
        
        data class WriteFailed(
            override val message: String = "Failed to save data",
            override val cause: Throwable? = null
        ) : StorageError()
        
        data class CacheMiss(
            override val message: String = "Data not found in cache",
            override val cause: Throwable? = null
        ) : StorageError()
    }
    
    // Generic/Unknown Errors
    data class Unknown(
        override val message: String = "An unexpected error occurred",
        override val cause: Throwable? = null
    ) : AppError()
}
```

#### Either Type Implementation
```kotlin
// shared/src/commonMain/kotlin/domain/util/Either.kt
sealed class Either<out L, out R> {
    data class Left<out L>(val value: L) : Either<L, Nothing>()
    data class Right<out R>(val value: R) : Either<Nothing, R>()
    
    val isRight get() = this is Right<R>
    val isLeft get() = this is Left<L>
    
    fun <L> left(a: L) = Left(a)
    fun <R> right(b: R) = Right(b)
    
    inline fun <C> fold(ifLeft: (L) -> C, ifRight: (R) -> C): C =
        when (this) {
            is Left -> ifLeft(value)
            is Right -> ifRight(value)
        }
    
    inline fun <C> map(f: (R) -> C): Either<L, C> =
        when (this) {
            is Left -> Left(value)
            is Right -> Right(f(value))
        }
    
    inline fun <C> flatMap(f: (R) -> Either<L, C>): Either<L, C> =
        when (this) {
            is Left -> Left(value)
            is Right -> f(value)
        }
    
    inline fun onRight(action: (R) -> Unit): Either<L, R> {
        if (this is Right) action(value)
        return this
    }
    
    inline fun onLeft(action: (L) -> Unit): Either<L, R> {
        if (this is Left) action(value)
        return this
    }
    
    fun getOrNull(): R? = when (this) {
        is Right -> value
        is Left -> null
    }
    
    fun leftOrNull(): L? = when (this) {
        is Left -> value
        is Right -> null
    }
}

// Convenience functions
fun <R> R.asRight(): Either<Nothing, R> = Either.Right(this)
fun <L> L.asLeft(): Either<L, Nothing> = Either.Left(this)

// Type alias for common use case
typealias Result<T> = Either<AppError, T>
```

### 2. Repository Pattern with Either

**ALL repository methods MUST return `Either<AppError, T>`**

```kotlin
// shared/src/commonMain/kotlin/domain/repository/FragranceRepository.kt
interface FragranceRepository {
    suspend fun searchFragrances(
        query: String,
        cursor: String? = null,
        limit: Int = 20
    ): Result<List<Fragrance>>
    
    suspend fun getFragranceById(id: String): Result<Fragrance>
    
    suspend fun getSimilarFragrances(id: String): Result<List<Fragrance>>
}

// Implementation example
class FragranceRepositoryImpl(
    private val apiClient: ApiClient,
    private val localCache: FragranceCache
) : FragranceRepository {
    
    override suspend fun searchFragrances(
        query: String,
        cursor: String?,
        limit: Int
    ): Result<List<Fragrance>> {
        return try {
            // Try cache first
            val cached = localCache.search(query, cursor, limit)
            if (cached.isNotEmpty()) {
                return cached.asRight()
            }
            
            // Fetch from API
            val response = apiClient.searchFragrances(query, cursor, limit)
            
            when {
                response.isSuccessful && response.data != null -> {
                    localCache.save(response.data)
                    response.data.asRight()
                }
                response.statusCode == 404 -> {
                    emptyList<Fragrance>().asRight()
                }
                response.statusCode in 500..599 -> {
                    AppError.NetworkError.ServerError(
                        statusCode = response.statusCode,
                        message = response.message ?: "Server error"
                    ).asLeft()
                }
                else -> {
                    AppError.NetworkError.ParseError(
                        message = "Failed to parse response"
                    ).asLeft()
                }
            }
        } catch (e: UnknownHostException) {
            AppError.NetworkError.NoConnection().asLeft()
        } catch (e: SocketTimeoutException) {
            AppError.NetworkError.Timeout().asLeft()
        } catch (e: CancellationException) {
            // The caller left. Rethrow, or the cancelled call returns a Left that its caller may still act on.
            throw e
        } catch (e: Exception) {
            AppError.Unknown(
                message = "Unexpected error: ${e.message}",
                cause = e
            ).asLeft()
        }
    }
}
```

In the app this conversion lives in one place, `safeApiCall`, and the shared `HttpClient` sets
`expectSuccess = true` so a non-2xx reply throws `ResponseException` and reaches the repository's
`onHttpError` mapping. A repository never reads a raw status off a successful response.

### 3. ViewModel Error Handling

**ALL ViewModels MUST handle errors properly and expose UI state**

```kotlin
// android/src/main/kotlin/ui/base/UiState.kt
sealed class UiState<out T> {
    object Idle : UiState<Nothing>()
    object Loading : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(val error: AppError) : UiState<Nothing>()
}

// android/src/main/kotlin/ui/base/BaseViewModel.kt
abstract class BaseViewModel : ViewModel() {
    
    private val _error = MutableSharedFlow<AppError>()
    val error: SharedFlow<AppError> = _error.asSharedFlow()
    
    protected fun handleError(error: AppError) {
        viewModelScope.launch {
            _error.emit(error)
        }
    }
    
    protected fun <T> Either<AppError, T>.handleResult(
        onSuccess: (T) -> Unit,
        onError: ((AppError) -> Unit)? = null
    ) {
        fold(
            ifLeft = { error ->
                onError?.invoke(error) ?: handleError(error)
            },
            ifRight = { data ->
                onSuccess(data)
            }
        )
    }
}

// Example ViewModel
class HomeViewModel(
    private val postRepository: PostRepository,
    private val fragranceRepository: FragranceRepository
) : BaseViewModel() {
    
    private val _uiState = MutableStateFlow<UiState<HomeScreenData>>(UiState.Idle)
    val uiState: StateFlow<UiState<HomeScreenData>> = _uiState.asStateFlow()
    
    fun loadFeed(refresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            
            postRepository.refreshFeed(limit = 20)
                .handleResult(
                    // refreshFeed only writes the cache; the posts reach the UI
                    // through getFeedFlow() (see "Repository Layer: Flow SSOT").
                    onSuccess = { },
                    onError = { error ->
                        _uiState.value = UiState.Error(error)
                        handleError(error)
                    }
                )
        }
    }
    
    fun searchFragrances(query: String) {
        if (query.isBlank()) {
            handleError(
                AppError.ValidationError.RequiredFieldEmpty("Search query")
            )
            return
        }
        
        viewModelScope.launch {
            fragranceRepository.searchFragrances(query)
                .handleResult(
                    onSuccess = { fragrances ->
                        // Handle success
                    },
                    onError = { error ->
                        // Error automatically handled by base class
                    }
                )
        }
    }
}
```

#### Exception: multi-phase A2UI surface screens

`UiState<T>` assumes a screen goes Idle, Loading, then Success or Error, and that
Error replaces the body. An A2UI surface screen does not fit: the server composes
a surface, the user edits it (answers a question, moves a slider), and each action
is a further round trip. If that round trip fails, the surface and the user's
edits must stay on screen with a retry. Mapping this onto `UiState.Loading` /
`UiState.Error` would throw them away.

So a screen that drives a server-composed surface through repeated round trips
(the Ask tab, and later surface screens of the same shape) may expose one
`StateFlow<XUiState>` with a sealed `phase`, in place of `UiState<T>`:

```kotlin
data class AskUiState(
    val query: String = "",
    val queryError: AppError.ValidationError? = null,
    val phase: AskPhase = AskPhase.Entry,
)

sealed interface AskPhase {
    data object Entry : AskPhase
    data object Asking : AskPhase
    data class Showing(val surface: Surface, val pending: Pending?, val actionError: AppError?) : AskPhase
    data class Failed(val error: AppError) : AskPhase
}
```

The exception is narrow. The screen must still follow every other rule here:
- One read-only `StateFlow` backed by a private `MutableStateFlow`.
- `phase` is sealed, its failure cases carry an `AppError`, and it encodes loading,
  so there is no separate `isLoading` / `errorMessage`. A flag the phase cannot
  express (for example "slow after 5 s") is allowed.
- Failures live in the state, so the screen can show them next to the retry.
- A failed *follow-up action* on a showing surface keeps the surface and the user's
  edits. A failed *fresh top-level request* (for example a new ask while a surface
  is showing) is a new request, not a follow-up, so it may replace the surface with
  a failure phase. Keep the request input (the query) so the retry costs nothing.
- Field-level validation held beside the phase (for example `queryError`) is
  allowed; it is not an `errorMessage` string.
- Results are consumed with `handleResult`. The reducer's `SurfaceState` stays
  private to the ViewModel, or is resolved into the phase.
- A part of the screen that is a plain load-then-show, with nothing to preserve,
  still uses `UiState<T>`.
- ViewModel tests assert each phase transition, including a failed round trip that
  keeps the prior surface and answers.

If a surface screen only loads once and shows the result, it is not a case for
this exception: use `UiState<T>`.

### 4. Composable Error Handling

#### Base Error Screen Component
```kotlin
// android/src/main/kotlin/ui/components/error/ErrorScreen.kt
@Composable
fun BaseErrorScreen(
    error: AppError,
    onRetry: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val errorInfo = remember(error) { error.toErrorInfo() }
    
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = errorInfo.icon,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.error
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = errorInfo.title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Text(
            text = error.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        if (onRetry != null) {
            Button(
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth(0.6f)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Try Again")
            }
        }
        
        if (onDismiss != null) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onDismiss) {
                Text("Dismiss")
            }
        }
    }
}

data class ErrorInfo(
    val title: String,
    val icon: ImageVector
)

fun AppError.toErrorInfo(): ErrorInfo = when (this) {
    is AppError.NetworkError.NoConnection -> ErrorInfo(
        title = "No Internet Connection",
        icon = Icons.Default.WifiOff
    )
    is AppError.NetworkError.Timeout -> ErrorInfo(
        title = "Request Timed Out",
        icon = Icons.Default.HourglassEmpty
    )
    is AppError.NetworkError.ServerError -> ErrorInfo(
        title = "Server Error",
        icon = Icons.Default.Error
    )
    is AppError.AuthError.TokenExpired -> ErrorInfo(
        title = "Session Expired",
        icon = Icons.Default.Lock
    )
    is AppError.AuthError.InvalidCredentials -> ErrorInfo(
        title = "Invalid Credentials",
        icon = Icons.Default.Lock
    )
    is AppError.ValidationError -> ErrorInfo(
        title = "Invalid Input",
        icon = Icons.Default.Warning
    )
    is AppError.ContentError.FragranceNotFound -> ErrorInfo(
        title = "Fragrance Not Found",
        icon = Icons.Default.SearchOff
    )
    else -> ErrorInfo(
        title = "Something Went Wrong",
        icon = Icons.Default.Error
    )
}
```

#### Inline Error Display
```kotlin
// android/src/main/kotlin/ui/components/error/InlineError.kt
@Composable
fun InlineErrorMessage(
    error: AppError,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Error,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(24.dp)
            )
            
            Spacer(modifier = Modifier.width(12.dp))
            
            Text(
                text = error.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            
            if (onDismiss != null) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss",
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}
```

#### Snackbar Error Display
```kotlin
// android/src/main/kotlin/ui/components/error/ErrorSnackbar.kt
@Composable
fun ErrorSnackbarHost(
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = modifier
    ) { data ->
        Snackbar(
            snackbarData = data,
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            actionColor = MaterialTheme.colorScheme.error
        )
    }
}

// Extension function for ViewModels
fun SnackbarHostState.showError(
    error: AppError,
    actionLabel: String? = null,
    scope: CoroutineScope
) {
    scope.launch {
        showSnackbar(
            message = error.message,
            actionLabel = actionLabel,
            duration = SnackbarDuration.Short
        )
    }
}
```

### 5. Screen-Level Error Handling Pattern

```kotlin
// android/src/main/kotlin/ui/home/HomeScreen.kt
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    
    // Observe errors from ViewModel
    LaunchedEffect(Unit) {
        viewModel.error.collect { error ->
            snackbarHostState.showError(
                error = error,
                actionLabel = if (error is AppError.NetworkError) "Retry" else null,
                scope = scope
            )
        }
    }
    
    Scaffold(
        snackbarHost = { ErrorSnackbarHost(snackbarHostState) }
    ) { padding ->
        when (val state = uiState) {
            is UiState.Idle -> {
                // Initial state
            }
            
            is UiState.Loading -> {
                LoadingIndicator()
            }
            
            is UiState.Success -> {
                HomeContent(
                    data = state.data,
                    onRefresh = { viewModel.loadFeed(refresh = true) }
                )
            }
            
            is UiState.Error -> {
                BaseErrorScreen(
                    error = state.error,
                    onRetry = { viewModel.loadFeed(refresh = true) }
                )
            }
        }
    }
}
```

### 6. Form Validation with Either

```kotlin
// shared/src/commonMain/kotlin/domain/validation/Validator.kt
object Validator {
    
    fun validateEmail(email: String): Result<String> {
        return when {
            email.isBlank() -> AppError.ValidationError.RequiredFieldEmpty("Email").asLeft()
            !email.matches(Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) -> 
                AppError.ValidationError.InvalidEmail().asLeft()
            else -> email.asRight()
        }
    }
    
    fun validatePassword(password: String): Result<String> {
        return when {
            password.isBlank() -> AppError.ValidationError.RequiredFieldEmpty("Password").asLeft()
            password.length < 8 -> AppError.ValidationError.PasswordTooShort().asLeft()
            else -> password.asRight()
        }
    }
    
    fun validateUsername(username: String): Result<String> {
        return when {
            username.isBlank() -> AppError.ValidationError.RequiredFieldEmpty("Username").asLeft()
            username.length < 3 -> AppError.ValidationError.InvalidInput(
                fieldName = "Username",
                message = "Username must be at least 3 characters"
            ).asLeft()
            !username.matches(Regex("^[a-zA-Z0-9_]+$")) -> AppError.ValidationError.InvalidInput(
                fieldName = "Username",
                message = "Username can only contain letters, numbers, and underscores"
            ).asLeft()
            else -> username.asRight()
        }
    }
}
```

---

## Repository Layer: Two Shapes for Two Patterns

**See ADR 0001** for the complete architectural decision. Scent's repository layer supports two valid method shapes; both return `Either<AppError, T>`. The shape decision only changes the outer wrapper, never the error boundary (see §2 above).

### Two Repository Shapes: Suspend vs Flow SSOT

| Shape | Signature | Use for |
|-------|-----------|---------|
| **Suspend (one-shot)** | `suspend fun ...(): Either<AppError, T>` | Auth, search, mutations (create, update, delete, follow/unfollow, purchase). Anything with a clear start and end triggered by the user once. |
| **Flow SSOT** | `fun get<X>Flow(...): Flow<Either<AppError, T>>` | Feed, Marketplace (listings + detail), all Profile tabs (Posts, Collection, My Listings, Reviews, Followers/Following). Reads where a user watches the same data change on-screen, or another screen's write should reflect without a manual re-fetch. |

### Naming Convention
- Flow-returning methods **end in Flow suffix** — `getFeedFlow`, `getListingsFlow`, `getUserReviewsFlow` — not an observe-prefix. This keeps the verb consistent with existing `get...` convention; the suffix signals the return type differs.

### Mechanics: Flow SSOT Architecture

For Flow SSOT methods:

1. **Room is the single source of truth** — the only thing the UI observes.
2. **Network calls are writers, not readers** — a fetch upserts into Room; Room's Flow-returning DAO query re-emits to every collector automatically.
3. **Never return data from a network call directly** — write it to Room and let the existing Flow carry it.

#### Example: Feed Flow SSOT

```kotlin
// shared/src/commonMain/kotlin/domain/repository/PostRepository.kt
interface PostRepository {
    // Mutation — stays suspend, one-shot
    suspend fun createPost(request: CreatePostRequest): Result<Post>

    // Live-sensitive read — Flow SSOT, Room-backed. Observes only; never fetches.
    fun getFeedFlow(): Flow<Result<List<Post>>>

    // Writers — replace the first page, or append the next one by server cursor
    suspend fun refreshFeed(limit: Int = DEFAULT_PAGE_SIZE): Result<Unit>
    suspend fun loadMoreFeed(limit: Int = DEFAULT_PAGE_SIZE): Result<Unit>
}

// Implementation sketch
class PostRepositoryImpl(
    private val apiClient: ApiClient,
    private val postDao: PostDao
) : PostRepository {

    override suspend fun createPost(request: CreatePostRequest): Result<Post> {
        // Unchanged: suspend + Either (see §2)
        val response = apiClient.createPost(request)
        return if (response.isSuccessful && response.data != null) {
            response.data.toDomain().asRight()
        } else {
            AppError.Network(response.error).asLeft()
        }
    }

    // The server's next-page cursor, kept from the last page written
    private var nextCursor: String? = null

    override fun getFeedFlow(): Flow<Result<List<Post>>> =
        postDao.getFeed() // Room Flow query — local DB is the only reader
            .map { entities -> entities.map { it.toDomain() }.asRight() }
            .catch { e -> emit(AppError.Unknown(cause = e).asLeft()) }

    override suspend fun refreshFeed(limit: Int): Result<Unit> =
        safeApiCall { apiClient.getFeed(cursor = null, limit = limit) }.map { page ->
            postDao.replaceFeed(page.posts.map { it.toEntity() }) // triggers re-emission
            nextCursor = page.nextCursor
        }

    override suspend fun loadMoreFeed(limit: Int): Result<Unit> {
        val cursor = nextCursor ?: return Unit.asRight() // feed exhausted
        return safeApiCall { apiClient.getFeed(cursor = cursor, limit = limit) }.map { page ->
            postDao.upsertAll(page.posts.map { it.toEntity() })
            nextCursor = page.nextCursor
        }
    }
    // A failed write returns its Left to the caller; the Flow keeps rendering the
    // last good Room state, so the ViewModel shows the error as a snackbar.
}
```

### Discipline: When NOT to Convert to Flow SSOT

Don't convert a method to Flow SSOT just for consistency with a neighboring method — the two-shape split is intentional. If a method is genuinely one-shot (a mutation, or a read no other screen needs to see update live), it stays suspend. Mixing shapes intentionally is correct; mixing them accidentally is an antipattern.

#### Room Cache-Invalidation Rules

When using Flow SSOT, Room's correctness depends entirely on upsert logic. **Critical rules:**

1. **Upsert must be exhaustive** — `insertOrReplace` or `insertOrUpdate` replaces the entire old entity; use `insertOrReplace` for list views where you're paginating, never do a partial column update that leaves old data behind.
2. **Deletion must be explicit** — if a network fetch returns a list of 10 items but last time had 15, explicitly delete the 5 missing ones or they'll render stale. (Corollary: pagination with `LIMIT` and `OFFSET` requires careful ordering and deduplication.)
3. **Cascade deletes** — if you delete a Post, decide whether Comments/Likes stay or cascade; document the rule at the DAO level.

---

## Navigation Architecture for Compose Multiplatform

**CRITICAL**: Since official Compose Multiplatform Navigation is not yet stable, use simple state-based navigation for now, designed for easy migration to official navigation later. The app uses a **bottom-nav / tabbed** structure: each tab owns an isolated back stack, and switching tabs preserves each tab's position.

### 1. Tab and Route Definitions (Current Approach)

The top-level navigation surface is a fixed set of four tabs. Each tab owns its own sealed route hierarchy listing **only** the destinations reachable within that tab's stack.

#### Tab Definition
```kotlin
// composeApp/src/commonMain/kotlin/navigation/Tab.kt
sealed interface Tab {
    data object Home : Tab
    data object Marketplace : Tab
    data object Search : Tab
    data object Profile : Tab

    companion object {
        val ROOT: Tab = Home                 // the tab back-press falls through to
        val all: List<Tab> = listOf(Home, Marketplace, Search, Profile)
    }
}
```

#### Per-Tab Route Definitions
```kotlin
// composeApp/src/commonMain/kotlin/navigation/Routes.kt

// Home — the short-form video feed and everything reachable from it.
sealed interface HomeRoute {
    data object Feed : HomeRoute
    data class PostDetail(val postId: String) : HomeRoute
    data class UserProfile(val userId: String) : HomeRoute          // shared destination
    data class FragranceDetail(val fragranceId: String) : HomeRoute  // shared destination
}

// Marketplace — the e-commerce section.
sealed interface MarketplaceRoute {
    data object Browse : MarketplaceRoute
    data class ListingDetail(val listingId: String) : MarketplaceRoute  // shared destination
    data class FragranceDetail(val fragranceId: String) : MarketplaceRoute // shared destination
    data object Cart : MarketplaceRoute
    data object Checkout : MarketplaceRoute
}

// Search — searches ALL content types (fragrances, listings, posts/users),
// not just marketplace items. Result rows navigate into shared detail screens.
sealed interface SearchRoute {
    data object Query : SearchRoute
    data class Results(val query: String) : SearchRoute
    data class FragranceDetail(val fragranceId: String) : SearchRoute  // shared destination
    data class ListingDetail(val listingId: String) : SearchRoute      // shared destination
    data class UserProfile(val userId: String) : SearchRoute           // shared destination
}

// Profile — all user / settings related screens.
sealed interface ProfileRoute {
    data object Profile : ProfileRoute
    data object Settings : ProfileRoute
    data object EditProfile : ProfileRoute
    data object MyListings : ProfileRoute
}
```

#### ✅ Shared Destinations Are Intentionally Duplicated

`FragranceDetail`, `ListingDetail`, and `UserProfile` appear in multiple tab hierarchies **by design**. Do NOT extract them into a shared `DetailRoute` sealed interface.

**Rationale:**
- Each tab's back stack stays fully self-contained and type-safe.
- Back navigation and up-navigation targets stay unambiguous per tab — "fragrance detail reached from Search" and "from Marketplace" can carry different back-stack context.
- A shared `DetailRoute` reintroduces "which tab does this detail belong to?" ambiguity and complicates the typed per-tab `NavigationState`.

Accept the verbosity. Revisit this decision **only** if the shared-detail set grows large (many more shared destinations than tab-specific ones).

### 2. Per-Tab Navigation State

Each tab gets its **own** `NavigationState` instance holding an isolated back stack. `Route` is the common upper bound for all per-tab route hierarchies — keep it as a generic so each state instance is typed to its tab's routes.

```kotlin
// composeApp/src/commonMain/kotlin/navigation/NavigationState.kt
class NavigationState<Route>(private val root: Route) {
    private val _currentScreen = mutableStateOf(root)
    val currentScreen: State<Route> = _currentScreen

    private val _backStack = mutableStateListOf<Route>()

    /** True when this tab's stack is above its root (i.e. there is somewhere to pop to). */
    val canGoBack: Boolean get() = _backStack.isNotEmpty()

    /** True when this tab is sitting at its root screen. */
    val isAtRoot: Boolean get() = _backStack.isEmpty()

    fun navigateTo(screen: Route) {
        _backStack.add(_currentScreen.value)
        _currentScreen.value = screen
    }

    /** Pops one entry. Returns false when already at root (nothing to pop). */
    fun goBack(): Boolean {
        val previous = _backStack.removeLastOrNull() ?: return false
        _currentScreen.value = previous
        return true
    }

    fun popToRoot() {
        _backStack.clear()
        _currentScreen.value = root
    }
}
```

### 3. App-Level Navigator (Ties the Tabs Together)

A single `AppNavigator` holds one `NavigationState` per tab in a `Map<Tab, NavigationState<*>>`, tracks the active tab, and centralises the global back-press policy.

```kotlin
// composeApp/src/commonMain/kotlin/navigation/AppNavigator.kt
class AppNavigator {
    private val _activeTab = mutableStateOf<Tab>(Tab.ROOT)
    val activeTab: State<Tab> = _activeTab

    // One isolated back stack per tab.
    val home = NavigationState<HomeRoute>(HomeRoute.Feed)
    val marketplace = NavigationState<MarketplaceRoute>(MarketplaceRoute.Browse)
    val search = NavigationState<SearchRoute>(SearchRoute.Query)
    val profile = NavigationState<ProfileRoute>(ProfileRoute.Profile)

    private val states: Map<Tab, NavigationState<*>> = mapOf(
        Tab.Home to home,
        Tab.Marketplace to marketplace,
        Tab.Search to search,
        Tab.Profile to profile,
    )

    private fun stateFor(tab: Tab): NavigationState<*> = states.getValue(tab)

    /** Tapping a bottom-nav item. Re-tapping the active tab pops it to root (standard behaviour). */
    fun selectTab(tab: Tab) {
        if (tab == _activeTab.value) {
            stateFor(tab).popToRoot()
        } else {
            _activeTab.value = tab
        }
    }

    /**
     * Global back-press policy:
     *  1. If the active tab can pop within its own stack, pop it.
     *  2. Else, if we're not on the ROOT (Home) tab, switch to Home.
     *  3. Else (Home tab, at its root) return false. The host disables its back handler here
     *     (see [canHandleBack]) so the system performs back-to-home itself.
     */
    fun onBackPressed(): Boolean {
        val active = _activeTab.value
        val activeState = stateFor(active)

        if (activeState.canGoBack) {
            activeState.goBack()
            return true
        }

        if (active != Tab.ROOT) {
            _activeTab.value = Tab.ROOT
            return true
        }

        // On Home tab, already at root → nothing to do; the platform owns back.
        return false
    }

    /** Snapshot-state read: false exactly when [onBackPressed] would return false. */
    val canHandleBack: Boolean
        get() = stateFor(_activeTab.value).canGoBack || _activeTab.value != Tab.ROOT
}
```

**Back-press policy (explicit):**

| Situation | Result |
|---|---|
| Active tab has entries in its back stack | Pop one screen within the tab |
| Active tab is at its root, and it is **not** Home | Switch to the Home tab |
| Home tab, at its root | Return `false` → the host's back handler is **disabled** (`canHandleBack == false`) and the system performs back-to-home |

The handler is off at Home root, and the host never calls `finish()`, because the Android 13+ back-to-home animation only plays when no back callback is enabled, and `finish()` on the root activity discards the warm start.

### 4. Navigation Host

The host renders the active tab's current screen, wires the bottom bar to `selectTab`, and routes the platform back gesture through `onBackPressed`.

```kotlin
// composeApp/src/commonMain/kotlin/navigation/AppNavigation.kt
@Composable
fun AppNavigation(
    navigator: AppNavigator = remember { AppNavigator() },
) {
    val activeTab by navigator.activeTab

    // Route the system back gesture through the global policy, but only while there is something to
    // handle. At Home root the handler is disabled so the system runs its own back-to-home animation.
    // SystemBackHandler is an expect/actual: androidMain wraps the activity BackHandler, iosMain maps
    // to the native edge swipe.
    SystemBackHandler(enabled = navigator.canHandleBack) {
        navigator.onBackPressed()
    }

    Scaffold(
        bottomBar = {
            AppBottomBar(
                activeTab = activeTab,
                onTabSelected = navigator::selectTab,
            )
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (activeTab) {
                Tab.Home -> HomeTabHost(navigator.home)
                Tab.Marketplace -> MarketplaceTabHost(navigator.marketplace)
                Tab.Search -> SearchTabHost(navigator.search)
                Tab.Profile -> ProfileTabHost(navigator.profile)
            }
        }
    }
}
```

Each tab host is a `when` over its own route type — for example:

```kotlin
@Composable
private fun HomeTabHost(state: NavigationState<HomeRoute>) {
    when (val screen = state.currentScreen.value) {
        is HomeRoute.Feed -> FeedScreen(
            onOpenPost = { state.navigateTo(HomeRoute.PostDetail(it)) },
            onOpenFragrance = { state.navigateTo(HomeRoute.FragranceDetail(it)) },
            onOpenUser = { state.navigateTo(HomeRoute.UserProfile(it)) },
        )
        is HomeRoute.PostDetail -> PostDetailScreen(
            postId = screen.postId,
            onBackClick = { state.goBack() },
        )
        is HomeRoute.FragranceDetail -> FragranceDetailScreen(
            fragranceId = screen.fragranceId,
            onBackClick = { state.goBack() },
        )
        is HomeRoute.UserProfile -> UserProfileScreen(
            userId = screen.userId,
            onBackClick = { state.goBack() },
        )
    }
}
```

### 5. Navigation Best Practices

#### ✅ DO: Pass Navigation Callbacks Down
```kotlin
@Composable
fun ParentScreen(
    onNavigateToDetail: (String) -> Unit
) {
    ChildComponent(
        onItemClick = onNavigateToDetail
    )
}
```

#### ❌ DON'T: Navigate from Deep Components
```kotlin
// ❌ WRONG: Deep component shouldn't know about navigation state
@Composable
fun DeepChildComponent(state: NavigationState<HomeRoute>) {
    Button(
        onClick = { state.navigateTo(HomeRoute.Feed) }
    ) { Text("Navigate") }
}

// ✅ CORRECT: Use callbacks
@Composable
fun DeepChildComponent(onNavigate: () -> Unit) {
    Button(onClick = onNavigate) { Text("Navigate") }
}
```

#### ✅ DO: Keep Shared Destinations Duplicated Per Tab
Navigate to the **current tab's own** copy of a shared destination, so the entry stays on that tab's stack:
```kotlin
// Inside the Search tab, opening a fragrance stays within Search's stack:
onOpenFragrance = { id -> searchState.navigateTo(SearchRoute.FragranceDetail(id)) }

// Inside Marketplace, the same tap uses Marketplace's own route:
onOpenFragrance = { id -> marketplaceState.navigateTo(MarketplaceRoute.FragranceDetail(id)) }
```

## Actions Bundling Pattern (Composable Callbacks)

**CRITICAL**: If a screen-level composable would take **5 or more** callback
parameters for a single interaction surface (a screen, a card, a dialog),
bundle them into a dedicated `Actions` data class instead of declaring them
individually. Below 5, individual lambda params are fine — don't bundle
prematurely.

### Why

- Constructor/param lists stop growing unbounded as features are added.
- Previews collapse from N empty lambdas to one `Actions.noOp()`.
- Grouping documents intent — related callbacks read as a unit instead of
  a flat list with no structure.

### Rule

```
5+ callbacks on one composable → group into a data class named <Screen>Actions
< 5 callbacks → keep as individual params
```

### Pattern

```kotlin
data class ProfileActions(
    val onToggleFollow: () -> Unit,
    val onSelectTab: (ProfileTab) -> Unit,
    val onLogout: () -> Unit,
    val onNavigateToFollowers: () -> Unit,
    val onNavigateToFollowing: () -> Unit,
    val onNavigateToFragrance: (fragranceId: Int) -> Unit,
) {
    companion object {
        /** No-op instance for @Preview composables. */
        fun noOp() = ProfileActions(
            onToggleFollow = {},
            onSelectTab = {},
            onLogout = {},
            onNavigateToFollowers = {},
            onNavigateToFollowing = {},
            onNavigateToFragrance = {},
        )
    }
}

@Composable
fun ProfileScreen(
    userId: Int,
    user: User,
    // ...other state params stay individual — this pattern only applies to callbacks
    actions: ProfileActions,
) { /* ... */ }
```

### Sub-flow grouping

If a subset of callbacks belongs to a self-contained sub-flow within the
screen — not just "callbacks that happen to live on this screen," but ones
that share a source (one ViewModel) and a destination (one sub-composable) —
give that subset its own nested `Actions` class rather than flattening
everything into the top-level one. Scent's own profile screen is the worked
example: the listings tab's unlist/relist/create/edit calls all originate
from `ProfileListingsViewModel` and all flow into `listingsTabContent`, so
they nest as `ListingActions` — which itself nests the delete-confirmation
dialog's request/confirm/dismiss triad, since that's a sub-flow of a
sub-flow:

```kotlin
data class ProfileActions(
    val onToggleFollow: () -> Unit,
    val onSelectTab: (ProfileTab) -> Unit,
    val onLogout: () -> Unit,
    val onNavigateToFollowers: () -> Unit,
    val onNavigateToFollowing: () -> Unit,
    val onNavigateToFragrance: (fragranceId: Int) -> Unit,
    val listings: ListingActions,
)

data class ListingActions(
    val onUnlist: (listingId: Int) -> Unit,
    val onRelist: (listingId: Int) -> Unit,
    val onCreate: () -> Unit,
    val onEdit: (listingId: Int) -> Unit,
    val deleteConfirm: DeleteConfirmActions,
)

data class DeleteConfirmActions(
    val onRequest: (listingId: Int) -> Unit,
    val onConfirm: () -> Unit,
    val onDismiss: () -> Unit,
)
```

Group by "what part of the screen/state machine this belongs to," not just
"all callbacks on this screen." A sub-flow with its own source ViewModel and
destination composable — the listings tab, a dialog's request/confirm/dismiss
triad — is a natural unit; unrelated top-level actions (follow toggle,
navigation) aren't — but both still belong under the screen's own `Actions`
type.

### ✅ DO
- ✅ Name the class `<ScreenOrComponent>Actions`
- ✅ Provide a `noOp()` companion factory for previews
- ✅ Nest sub-flow actions as their own type when they form a natural unit
  (request/confirm/dismiss, etc.)
- ✅ Wire each field to a `viewModel::method` reference at the call site for
  readability

### ❌ DON'T
- ❌ Don't bundle when there are fewer than 5 callbacks — adds indirection
  for no benefit
- ❌ Don't create one giant `Actions` class that mixes unrelated concerns
  across multiple screens
- ❌ Don't put non-callback state (UiState, IDs, flags) inside an `Actions`
  class — it's for function references only

## State Bundling Pattern (Composable Tab/Section State)

**CRITICAL**: If a screen-level composable would take **5 or more** `UiState`
(or other read-model) parameters describing independent tabs or sections,
bundle them into a dedicated `<Screen>State` data class instead of declaring
them individually. Below 5, individual state params are fine — don't bundle
prematurely.

This is the state-side counterpart to the Actions Bundling Pattern above, and
the two are deliberately kept as **separate types** rather than merged into
one — a `State` class holds only read models, an `Actions` class holds only
function references. Keeping them apart means a composable's parameter list
still reads as "what it knows" vs "what it can do" at a glance, instead of
one bundle doing both jobs.

### Why
- Same growth problem as callbacks: one state param per tab doesn't scale as
  tabs are added — Scent's own `ProfileScreen` crossed the threshold with six
  independent per-tab `UiState`s (`postsState`, `collectionState`,
  `wishlistState`, `listingsState`, `reviewsState`, `likesState`).
- Previews collapse from N `UiState` arguments to one `ProfileTabState(...)`
  literal (or one shared preview constant, when several previews need the
  same shape).
- Keeps state and actions visually distinct — `tabState: ProfileTabState,
  actions: ProfileActions` documents the split; a merged bundle would hide it.

### Rule

```
5+ state params describing independent tabs/sections → group into a data class named <Screen>State
< 5 → keep as individual params
```

### Pattern

```kotlin
data class ProfileTabState(
    val postsState: UiState<List<PostTileUiModel>>?,
    val collectionState: UiState<List<CollectionEntry>>?,
    val wishlistState: UiState<List<CollectionEntry>>,
    val listingsState: UiState<ProfileListingsUiState>?,
    val reviewsState: UiState<List<Review>>?,
    val likesState: UiState<List<PostTileUiModel>>,
)

@Composable
private fun ProfileLoaded(
    user: User,
    isOwnProfile: Boolean,
    isFollowing: Boolean,
    selectedTab: ProfileTab,
    tabState: ProfileTabState,
    actions: ProfileActions,
    modifier: Modifier = Modifier,
) { /* ... */ }
```

### ✅ DO
- ✅ Name the class `<Screen>State`
- ✅ Keep it a plain data class of read models only — no functions
- ✅ Keep `State` and `Actions` as separate types even when both bundle for
  the same screen — don't merge them into one god object
- ✅ For previews that need the same shape repeatedly, hoist one shared
  `private val previewTabState = ProfileTabState(...)` rather than repeating
  the literal per preview

### ❌ DON'T
- ❌ Don't bundle when there are fewer than 5 state params
- ❌ Don't put callbacks inside a `State` class — that's what `Actions` is for
- ❌ Don't give a field a default that masks a still-loading tab; a nullable
  `UiState<T>?` means "not yet resolved," not "assume empty"

### 6. Migration Strategy to Official Navigation

The per-tab structure maps cleanly onto official Compose Multiplatform Navigation's **nested graphs** — each `Tab` becomes a nested graph, and each per-tab route becomes a destination within it.

```kotlin
// When official navigation becomes available:

// From (per-tab sealed route):
sealed interface MarketplaceRoute {
    data class FragranceDetail(val fragranceId: String) : MarketplaceRoute
}

// To (nested graph route):
object MarketplaceRoutes {
    const val GRAPH = "marketplace"
    const val FRAGRANCE_DETAIL = "marketplace/fragrance/{fragranceId}"
    fun fragranceDetail(id: String) = "marketplace/fragrance/$id"
}

// From:
marketplaceState.navigateTo(MarketplaceRoute.FragranceDetail("123"))

// To:
navController.navigate(MarketplaceRoutes.fragranceDetail("123"))
```

Because each tab already owns an isolated back stack, the per-tab `NavigationState` instances become per-graph `NavController` back stacks with no change to the tab structure or the shared-destination duplication.

## Mandatory Patterns

### ✅ DO
- ✅ Always return `Either<AppError, T>` from repositories
- ✅ Use sealed classes for all error types
- ✅ Handle errors in ViewModels with `UiState` (multi-phase A2UI surface screens may use a sealed phase; see section 3)
- ✅ Display errors using base error screen components
- ✅ Validate inputs before making network calls
- ✅ Use meaningful error messages for users
- ✅ Log errors with stack traces for debugging
- ✅ Provide retry mechanisms for recoverable errors
- ✅ Use type-safe error handling throughout

### ❌ DON'T
- ❌ Never throw exceptions for expected failures
- ❌ Don't use nullable types for error handling
- ❌ Don't catch generic `Exception` without re-wrapping
- ❌ Don't swallow `CancellationException`: rethrow it ahead of any generic `catch`
- ❌ Don't expose raw HTTP status codes to UI
- ❌ Don't use string error messages directly
- ❌ Don't ignore errors silently
- ❌ Don't use `try-catch` for flow control
- ❌ Don't create error types outside the sealed hierarchy

## Testing Error Scenarios

```kotlin
class FragranceRepositoryTest {
    
    @Test
    fun `searchFragrances returns Left when network unavailable`() = runTest {
        // Given
        val repository = FragranceRepositoryImpl(
            apiClient = FakeApiClient(simulateNoConnection = true),
            localCache = FakeCache()
        )
        
        // When
        val result = repository.searchFragrances("test")
        
        // Then
        assertTrue(result.isLeft)
        assertTrue(result.leftOrNull() is AppError.NetworkError.NoConnection)
    }
    
    @Test
    fun `validateEmail returns Left for invalid email`() {
        // When
        val result = Validator.validateEmail("invalid-email")
        
        // Then
        assertTrue(result.isLeft)
        assertTrue(result.leftOrNull() is AppError.ValidationError.InvalidEmail)
    }
}
```

## Error Logging

```kotlin
// shared/src/commonMain/kotlin/util/Logger.kt
object ErrorLogger {
    fun log(error: AppError, context: String? = null) {
        when (error) {
            is AppError.Unknown -> {
                // Log with full stack trace
                println("UNKNOWN ERROR in $context: ${error.message}")
                error.cause?.printStackTrace()
            }
            is AppError.NetworkError.ServerError -> {
                // Log server errors with status code
                println("SERVER ERROR ${error.statusCode} in $context: ${error.message}")
            }
            else -> {
                // Log other errors
                println("ERROR in $context: ${error::class.simpleName} - ${error.message}")
            }
        }
    }
}
```

---

## Dependency Injection with Koin

### 1. Koin Setup and Module Structure

**CRITICAL**: Use Koin for dependency injection. Structure modules by feature/layer for clarity and testability.

#### Koin Configuration
```kotlin
// android/src/main/kotlin/FragranceApplication.kt
class FragranceApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        
        startKoin {
            androidLogger(Level.ERROR) // Only show errors in production
            androidContext(this@FragranceApplication)
            modules(
                networkModule,
                databaseModule,
                repositoryModule,
                useCaseModule,
                viewModelModule
            )
        }
    }
}
```

#### Network Module
```kotlin
// android/src/main/kotlin/di/NetworkModule.kt
val networkModule = module {
    
    // HTTP Client
    single {
        HttpClient(OkHttp) {
            install(ContentNegotiation) {
                json(Json {
                    prettyPrint = true
                    isLenient = true
                    ignoreUnknownKeys = true
                })
            }
            
            install(Logging) {
                logger = object : Logger {
                    override fun log(message: String) {
                        if (BuildConfig.DEBUG) {
                            println("HTTP: $message")
                        }
                    }
                }
                level = if (BuildConfig.DEBUG) LogLevel.BODY else LogLevel.NONE
            }
            
            install(HttpTimeout) {
                requestTimeoutMillis = 30_000
                connectTimeoutMillis = 30_000
                socketTimeoutMillis = 30_000
            }
            
            // Add auth token to requests
            install(Auth) {
                bearer {
                    loadTokens {
                        val token = get<TokenManager>().getToken()
                        BearerTokens(token ?: "", "")
                    }
                }
            }
        }
    }
    
    // API Client
    single<ApiClient> {
        ApiClientImpl(
            httpClient = get(),
            baseUrl = BuildConfig.API_BASE_URL
        )
    }
    
    // Token Manager
    single {
        TokenManager(context = androidContext())
    }
}
```

#### Database Module
```kotlin
// android/src/main/kotlin/di/DatabaseModule.kt
val databaseModule = module {
    
    // Room Database
    single {
        Room.databaseBuilder(
            androidContext(),
            FragranceDatabase::class.java,
            "fragrance_database"
        )
            .fallbackToDestructiveMigration() // Remove in production
            .build()
    }
    
    // DAOs
    single { get<FragranceDatabase>().userFragranceDao() }
    single { get<FragranceDatabase>().cachedFragranceDao() }
    single { get<FragranceDatabase>().postDao() }
    single { get<FragranceDatabase>().listingDao() }
    
    // DataStore
    single {
        androidContext().dataStore
    }
}

// Extension for DataStore
val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_preferences")
```

#### Repository Module
```kotlin
// android/src/main/kotlin/di/RepositoryModule.kt
val repositoryModule = module {
    
    single<AuthRepository> {
        AuthRepositoryImpl(
            apiClient = get(),
            tokenManager = get()
        )
    }
    
    single<FragranceRepository> {
        FragranceRepositoryImpl(
            apiClient = get(),
            cachedFragranceDao = get(),
            userFragranceDao = get()
        )
    }
    
    single<PostRepository> {
        PostRepositoryImpl(
            apiClient = get(),
            postDao = get()
        )
    }
    
    single<ListingRepository> {
        ListingRepositoryImpl(
            apiClient = get(),
            listingDao = get()
        )
    }
    
    single<UserRepository> {
        UserRepositoryImpl(
            apiClient = get(),
            dataStore = get()
        )
    }
}
```

#### Use Case Module (Optional but Recommended)
```kotlin
// android/src/main/kotlin/di/UseCaseModule.kt
val useCaseModule = module {
    
    // Authentication Use Cases
    factory { LoginUseCase(authRepository = get()) }
    factory { RegisterUseCase(authRepository = get()) }
    factory { LogoutUseCase(authRepository = get(), tokenManager = get()) }
    
    // Fragrance Use Cases
    factory { SearchFragrancesUseCase(fragranceRepository = get()) }
    factory { GetFragranceDetailsUseCase(fragranceRepository = get()) }
    factory { AddToCollectionUseCase(fragranceRepository = get()) }
    
    // Post Use Cases
    factory { CreatePostUseCase(postRepository = get()) }
    factory { GetFeedUseCase(postRepository = get()) }
    factory { LikePostUseCase(postRepository = get()) }
    factory { CommentOnPostUseCase(postRepository = get()) }
    
    // Marketplace Use Cases
    factory { CreateListingUseCase(listingRepository = get()) }
    factory { SearchListingsUseCase(listingRepository = get()) }
    factory { PurchaseListingUseCase(listingRepository = get()) }
}
```

#### ViewModel Module
```kotlin
// android/src/main/kotlin/di/ViewModelModule.kt
val viewModelModule = module {
    
    // Auth ViewModels
    viewModel { LoginViewModel(loginUseCase = get()) }
    viewModel { RegisterViewModel(registerUseCase = get()) }
    
    // Home ViewModels
    viewModel { HomeViewModel(getFeedUseCase = get(), fragranceRepository = get()) }
    
    // Post ViewModels
    viewModel { 
        PostCreationViewModel(
            createPostUseCase = get(),
            searchFragrancesUseCase = get()
        )
    }
    
    viewModel { parameters ->
        PostDetailViewModel(
            postId = parameters.get(),
            postRepository = get()
        )
    }
    
    // Profile ViewModels
    viewModel { parameters ->
        ProfileViewModel(
            userId = parameters.get(),
            userRepository = get(),
            postRepository = get()
        )
    }
    
    // Marketplace ViewModels
    viewModel {
        MarketplaceViewModel(
            searchListingsUseCase = get(),
            fragranceRepository = get()
        )
    }
    
    viewModel { parameters ->
        ListingDetailViewModel(
            listingId = parameters.get(),
            listingRepository = get()
        )
    }
}
```

### 2. Use Case Pattern (Recommended)

**Use Cases encapsulate single business operations and make testing easier**

```kotlin
// shared/src/commonMain/kotlin/domain/usecase/UseCase.kt
interface UseCase<in P, out R> {
    suspend operator fun invoke(params: P): Result<R>
}

// No parameters use case
interface NoParamsUseCase<out R> {
    suspend operator fun invoke(): Result<R>
}

// Example Use Case
class SearchFragrancesUseCase(
    private val fragranceRepository: FragranceRepository
) : UseCase<SearchFragrancesUseCase.Params, List<Fragrance>> {
    
    data class Params(
        val query: String,
        val cursor: String? = null,
        val limit: Int = 20
    )
    
    override suspend fun invoke(params: Params): Result<List<Fragrance>> {
        // Validate input
        if (params.query.isBlank()) {
            return AppError.ValidationError.RequiredFieldEmpty("Search query").asLeft()
        }
        
        // Call repository
        return fragranceRepository.searchFragrances(
            query = params.query,
            cursor = params.cursor,
            limit = params.limit
        )
    }
}

// Usage in ViewModel
class SearchViewModel(
    private val searchFragrancesUseCase: SearchFragrancesUseCase
) : BaseViewModel() {
    
    fun search(query: String) {
        viewModelScope.launch {
            searchFragrancesUseCase(
                SearchFragrancesUseCase.Params(query = query)
            ).handleResult(
                onSuccess = { fragrances ->
                    // Handle success
                },
                onError = { error ->
                    handleError(error)
                }
            )
        }
    }
}
```

### 3. Constructor Injection (Always Use This)

**✅ DO: Constructor Injection**
```kotlin
class HomeViewModel(
    private val getFeedUseCase: GetFeedUseCase,
    private val fragranceRepository: FragranceRepository
) : BaseViewModel() {
    // Dependencies are explicit and testable
}
```

**❌ DON'T: Service Locator Pattern**
```kotlin
class HomeViewModel : BaseViewModel() {
    private val getFeedUseCase = get<GetFeedUseCase>() // Hard to test
}
```

### 4. Testing with Dependency Injection

#### Test Module
```kotlin
// android/src/test/kotlin/di/TestModule.kt
val testModule = module {
    
    // Mock repositories
    single<FragranceRepository> { FakeFragranceRepository() }
    single<PostRepository> { FakePostRepository() }
    single<AuthRepository> { FakeAuthRepository() }
    
    // Real use cases (testing business logic)
    factory { SearchFragrancesUseCase(fragranceRepository = get()) }
    factory { CreatePostUseCase(postRepository = get()) }
}
```

#### Unit Test with Koin
```kotlin
class SearchFragrancesUseCaseTest : KoinTest {
    
    private lateinit var searchUseCase: SearchFragrancesUseCase
    private lateinit var fakeRepository: FakeFragranceRepository
    
    @Before
    fun setup() {
        startKoin {
            modules(testModule)
        }
        searchUseCase = get()
        fakeRepository = get<FragranceRepository>() as FakeFragranceRepository
    }
    
    @After
    fun tearDown() {
        stopKoin()
    }
    
    @Test
    fun `search returns fragrances when query is valid`() = runTest {
        // Given
        val expectedFragrances = listOf(
            Fragrance(id = "1", name = "Test", brand = "Brand")
        )
        fakeRepository.setFragrances(expectedFragrances)
        
        // When
        val result = searchUseCase(
            SearchFragrancesUseCase.Params(query = "Test")
        )
        
        // Then
        assertTrue(result.isRight)
        assertEquals(expectedFragrances, result.getOrNull())
    }
    
    @Test
    fun `search returns validation error when query is empty`() = runTest {
        // When
        val result = searchUseCase(
            SearchFragrancesUseCase.Params(query = "")
        )
        
        // Then
        assertTrue(result.isLeft)
        assertTrue(result.leftOrNull() is AppError.ValidationError.RequiredFieldEmpty)
    }
}
```

#### ViewModel Test without Koin
```kotlin
class HomeViewModelTest {
    
    private lateinit var viewModel: HomeViewModel
    private lateinit var fakeGetFeedUseCase: FakeGetFeedUseCase
    private lateinit var fakeFragranceRepository: FakeFragranceRepository
    
    @Before
    fun setup() {
        fakeGetFeedUseCase = FakeGetFeedUseCase()
        fakeFragranceRepository = FakeFragranceRepository()
        
        viewModel = HomeViewModel(
            getFeedUseCase = fakeGetFeedUseCase,
            fragranceRepository = fakeFragranceRepository
        )
    }
    
    @Test
    fun `loadFeed updates state to Success when use case succeeds`() = runTest {
        // Given
        val expectedPosts = listOf(
            Post(id = "1", userId = "user1", contentFormat = ContentFormat.TEXT)
        )
        fakeGetFeedUseCase.setResult(expectedPosts.asRight())
        
        // When
        viewModel.loadFeed()
        
        // Then
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertTrue(state is UiState.Success)
        assertEquals(expectedPosts, (state as UiState.Success).data.posts)
    }
    
    @Test
    fun `loadFeed updates state to Error when use case fails`() = runTest {
        // Given
        val error = AppError.NetworkError.NoConnection()
        fakeGetFeedUseCase.setResult(error.asLeft())
        
        // When
        viewModel.loadFeed()
        
        // Then
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertTrue(state is UiState.Error)
        assertEquals(error, (state as UiState.Error).error)
    }
}
```

### 5. Server Dependency Injection (Ktor)

The server (`server/`) uses `io.insert-koin:koin-ktor`, on the same `koin` version as
the clients. Sources: the Koin Ktor reference
(insert-koin.io/docs/reference/koin-ktor/ktor) and the Ktor testing guide
(ktor.io/docs/server-testing.html).

```kotlin
fun Application.module() {
    val serverConfig = loadServerConfig(environment.config).fold(
        ifLeft = { error -> throw IllegalStateException("Refusing to start: ${error.message}") },
        ifRight = { it },
    )
    initDatabase(serverConfig.database)
    configureApp(serverConfig)
}

fun Application.configureApp(serverConfig: ServerConfig) {
    install(KoinIsolated) {
        modules(preferenceModule, providerModule(stream = serverConfig.stream, image = serverConfig.image))
    }
    val streamProvider: StreamProvider = get() // org.koin.ktor.ext.get, resolved at boot
    routing {
        mediaRoutes(streamProvider, ...)
        if (serverConfig.devRoutes) devRoutes()
    }
}
```

- **Configuration is loaded and validated once, at boot.** `loadServerConfig` reads
  every setting into one `ServerConfig` and returns `Result<ServerConfig>`, so a
  missing secret stops the server at startup rather than failing open on a request.
  `ServerConfig` has no secret defaults: no `?: "secret"`, no `?: ""` (non-secret
  values such as the JWT issuer or the storage bucket may default). `SCENT_ENV` unset means
  prod, so a missing flag fails closed. Dev-only settings (`STREAM_PROVIDER=fake`,
  `IMAGE_PROVIDER=fake`, `DEV_ROUTES=true`) are rejected unless `SCENT_ENV=dev`.
  Every missing key is named in one error, and secret values are redacted in
  `toString`. `module()` is the boot edge that turns a `Left` into a startup failure.
- **`configureApp(serverConfig)` is the composition root.** It is the only place that
  resolves with `get()`. Route functions and classes take their dependencies as
  parameters, exactly like the constructor-injection rule above. Resolving inside
  a route would be service location, and would break route tests that pass fakes
  directly. Nothing below the composition root reads the environment
  (`System.getProperty`, `System.getenv`, `environment.config`); it receives typed
  config. A read that still bypasses `ServerConfig` is tolerated only with a tracked
  `TODO` at the call site. Today those are the OAuth audiences in `AuthRoutes.kt`
  (`fix/oauth-audience-config`) and the agent settings in `configureApp`
  (`chore/agent-settings-in-server-config`).
- **`KoinIsolated`, not `install(Koin)`.** Koin's docs make `install(Koin)` the
  default; it starts Koin in the global context, and `KoinIsolated` is documented
  for keeping Koin out of it. Scent chooses isolated on purpose: tests boot
  `configureApp` many times in one JVM, and a global context is shared state that
  outlives each application.
- **One module per package, bound to the interface.**
  `single<ListingCandidateSource> { NotesOverlapCandidateSource() }` in
  `preferenceModule`. A configuration-dependent choice (fake vs real) is made
  inside the module from the typed config the composition root passes in:
  `providerModule(stream: StreamConfig, image: ImageConfig)` switches on the sealed
  types, so a real provider can only be built from validated keys.
- **Resolve eagerly.** Use `get()`, not `by inject()`, in `configureApp`, so a missing
  binding fails at boot, not on the first request.
- **Dev-only routes are separate functions mounted from the composition root.**
  There are two kinds, gated differently:
  - The unauthenticated seed and reset routes under `/api/v1/dev/*` (`devRoutes()`)
    are mounted only when `serverConfig.devRoutes` is true, which requires
    `SCENT_ENV=dev` and `DEV_ROUTES=true`. A fake provider alone never mounts them.
  - Fake provider routes, `fakeStreamRoutes()` and `fakeImageRoutes(store)`, live
    beside the production `mediaRoutes(...)`, which takes no dev flags. They follow
    the provider config. An optional dependency such as `FakeImageStore` is bound
    only under `ImageConfig.Fake` and read with `getKoin().getOrNull()`; its presence
    is what mounts the routes. This is the one case where `get()` is not used,
    because the binding is optional by design.

  A guard test must pin both the absent and the mounted case for each
  (`DevRoutesGuardTest`).
- **Test wiring by booting the real composition root.** Use
  `testApplication { application { configureApp(testServerConfig(...)) } }` and
  resolve the bindings. `testServerConfig` (`ServerTestFixtures.kt`) builds a typed
  config, so a test picks providers by type rather than by setting system
  properties, and needs no database unless a mounted route queries one. Assert the implementation type per
  configuration, and assert `GlobalContext.getOrNull()` is null afterwards. See
  `KoinWiringTest`. Config validation itself is tested on `loadServerConfig`
  (`ServerConfigTest`). `startKoin`/`stopKoin` with `KoinTest` (section 4) is the
  client pattern, not the server one.
- **Future:** Ktor 3.4 adds a built-in DI plugin (`ktor-server-di`), and Koin offers
  a bridge to it. The server is on Ktor 3.3.x, so Koin stays until an ADR says
  otherwise.

---

## Unit Testing Best Practices

### 1. Test Structure (Arrange-Act-Assert)

```kotlin
@Test
fun `descriptive test name in backticks describing behavior`() = runTest {
    // Arrange (Given)
    val input = "test input"
    val expectedOutput = "expected result"
    repository.setupTestData()
    
    // Act (When)
    val result = systemUnderTest.performAction(input)
    
    // Assert (Then)
    assertEquals(expectedOutput, result)
    verify(mockDependency).wasCalledWith(input)
}
```

### 2. Test Naming Convention

**Pattern**: `[method/feature] [scenario] [expected result]`

```kotlin
// ✅ Good test names
@Test fun `login with valid credentials returns success`()
@Test fun `login with invalid credentials returns auth error`()
@Test fun `login with no network returns network error`()
@Test fun `search with empty query returns validation error`()

// ❌ Bad test names
@Test fun testLogin()
@Test fun test1()
@Test fun loginTest()
```

### 3. Fake Implementations for Testing

```kotlin
// android/src/test/kotlin/fakes/FakeFragranceRepository.kt
class FakeFragranceRepository : FragranceRepository {
    
    private var fragrances = mutableListOf<Fragrance>()
    private var shouldReturnError = false
    private var errorToReturn: AppError? = null
    
    fun setFragrances(fragrances: List<Fragrance>) {
        this.fragrances = fragrances.toMutableList()
    }
    
    fun setError(error: AppError) {
        shouldReturnError = true
        errorToReturn = error
    }
    
    override suspend fun searchFragrances(
        query: String,
        cursor: String?,
        limit: Int
    ): Result<List<Fragrance>> {
        if (shouldReturnError) {
            return (errorToReturn ?: AppError.Unknown()).asLeft()
        }
        
        val results = fragrances.filter { fragrance ->
            fragrance.name.contains(query, ignoreCase = true) ||
            fragrance.brand.contains(query, ignoreCase = true)
        }
        
        return results.asRight()
    }
    
    override suspend fun getFragranceById(id: String): Result<Fragrance> {
        if (shouldReturnError) {
            return (errorToReturn ?: AppError.Unknown()).asLeft()
        }
        
        val fragrance = fragrances.find { it.id == id }
        return fragrance?.asRight() 
            ?: AppError.ContentError.FragranceNotFound(id).asLeft()
    }
}
```

### 4. Testing ViewModels with Turbine

```kotlin
// Add Turbine dependency
// testImplementation("app.cash.turbine:turbine:1.0.0")

class HomeViewModelTest {
    
    @Test
    fun `uiState emits Loading then Success when loadFeed succeeds`() = runTest {
        // Given
        val posts = listOf(Post(id = "1"))
        fakeGetFeedUseCase.setResult(posts.asRight())
        val viewModel = HomeViewModel(fakeGetFeedUseCase, fakeFragranceRepository)
        
        // When/Then
        viewModel.uiState.test {
            assertEquals(UiState.Idle, awaitItem())
            
            viewModel.loadFeed()
            
            assertEquals(UiState.Loading, awaitItem())
            
            val successState = awaitItem()
            assertTrue(successState is UiState.Success)
            assertEquals(posts, (successState as UiState.Success).data.posts)
        }
    }
}
```

### 5. Testing Coroutines

```kotlin
// Use runTest for coroutine tests
@Test
fun `async operation completes successfully`() = runTest {
    // This automatically waits for all coroutines to complete
    val result = repository.fetchData()
    assertTrue(result.isRight)
}

// Testing with delays
@Test
fun `operation with delay works correctly`() = runTest {
    val startTime = currentTime
    
    viewModel.performDelayedAction()
    advanceTimeBy(5000) // Fast-forward time
    
    val endTime = currentTime
    assertEquals(5000, endTime - startTime)
}
```

### 6. Testing Error Scenarios

```kotlin
class PostRepositoryTest {
    
    @Test
    fun `createPost returns NetworkError when network unavailable`() = runTest {
        // Given
        fakeApiClient.simulateNoConnection()
        
        // When
        val result = repository.createPost(createPostRequest)
        
        // Then
        assertTrue(result.isLeft)
        val error = result.leftOrNull()
        assertTrue(error is AppError.NetworkError.NoConnection)
        assertEquals("No internet connection available", error?.message)
    }
    
    @Test
    fun `createPost returns ValidationError when post has no fragrances`() = runTest {
        // Given
        val invalidPost = CreatePostRequest(
            contentFormat = ContentFormat.TEXT,
            fragranceIds = emptyList() // Invalid!
        )
        
        // When
        val result = repository.createPost(invalidPost)
        
        // Then
        assertTrue(result.isLeft)
        assertTrue(result.leftOrNull() is AppError.ValidationError)
    }
}
```

### 7. Test Coverage Guidelines

**Required Test Coverage:**
- ✅ All Use Cases: 100%
- ✅ All Repositories: 90%+
- ✅ All ViewModels: 80%+
- ✅ Validation Logic: 100%
- ✅ Error Mapping: 100%

**Focus on:**
- ✅ Happy path (success scenarios)
- ✅ Error paths (network errors, validation errors)
- ✅ Edge cases (empty lists, null values)
- ✅ Boundary conditions (max/min values)

### 8. Integration Tests

```kotlin
@RunWith(AndroidJUnit4::class)
class FragranceDatabaseTest {
    
    private lateinit var database: FragranceDatabase
    private lateinit var dao: UserFragranceDao
    
    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            FragranceDatabase::class.java
        ).build()
        dao = database.userFragranceDao()
    }
    
    @After
    fun tearDown() {
        database.close()
    }
    
    @Test
    fun insertAndRetrieveFragrance() = runTest {
        // Given
        val fragrance = UserFragrance(
            id = 0,
            name = "Test Fragrance",
            brand = "Test Brand"
        )
        
        // When
        dao.insertUserFragrance(fragrance)
        val retrieved = dao.getAllUserFragrances().first()
        
        // Then
        assertEquals(1, retrieved.size)
        assertEquals("Test Fragrance", retrieved[0].name)
    }
}
```

### 9. MockK for Advanced Mocking (Optional)

Project convention: **ViewModel tests use MockK** (in `androidUnitTest` only, mocking
use cases, which are `open` for this). API and repository tests use hand-written fakes.
Pure-logic tests stay in `commonTest`.

```kotlin
// For complex scenarios where fakes aren't sufficient
class ComplexViewModelTest {
    
    private val mockRepository = mockk<FragranceRepository>()
    private lateinit var viewModel: SearchViewModel
    
    @Before
    fun setup() {
        viewModel = SearchViewModel(mockRepository)
    }
    
    @Test
    fun `search calls repository with correct parameters`() = runTest {
        // Given
        val query = "test query"
        coEvery { 
            mockRepository.searchFragrances(query, any(), any()) 
        } returns emptyList<Fragrance>().asRight()
        
        // When
        viewModel.search(query)
        
        // Then
        coVerify { mockRepository.searchFragrances(query, 0, 20) }
    }
}
```

### 10. Test Organization

```
app/src/
├── test/kotlin/                    # Unit tests
│   ├── domain/
│   │   ├── usecase/               # Use case tests
│   │   └── validation/            # Validation tests
│   ├── data/
│   │   └── repository/            # Repository tests
│   ├── ui/
│   │   └── viewmodel/             # ViewModel tests
│   └── fakes/                     # Fake implementations
│       ├── FakeFragranceRepository.kt
│       ├── FakePostRepository.kt
│       └── FakeApiClient.kt
│
└── androidTest/kotlin/             # Instrumented tests
    ├── database/                   # Database tests
    ├── ui/                        # UI tests (Compose)
    └── di/                        # DI integration tests
```

---

## Mandatory Testing Patterns

### ✅ DO
- ✅ Write tests before or alongside implementation (TDD)
- ✅ Test one behavior per test method
- ✅ Use descriptive test names with backticks
- ✅ Follow Arrange-Act-Assert pattern
- ✅ Use fake implementations instead of mocks when possible
- ✅ Test both success and error scenarios
- ✅ Use `runTest` for coroutine tests
- ✅ Make tests deterministic and repeatable
- ✅ Keep tests independent (no shared state)

### ❌ DON'T
- ❌ Don't test Android framework code
- ❌ Don't test third-party libraries
- ❌ Don't use real network calls in unit tests
- ❌ Don't share test data between tests
- ❌ Don't test implementation details
- ❌ Don't write tests that depend on execution order
- ❌ Don't ignore failing tests

---

## ViewModel State Collection

- **Collect ViewModel state with `collectAsStateWithLifecycle()`**, never `collectAsState()`. It comes from `lifecycle-runtime-compose` (JetBrains KMP artifact, so it works in `commonMain`) and stops collecting when the lifecycle drops below `STARTED`, so a backgrounded app stops recomposing for state nobody can see.
- It only stops the work upstream when the ViewModel shares that state with `stateIn(scope, SharingStarted.WhileSubscribed(5_000), initial)`. A `MutableStateFlow` holder keeps its own value whatever the UI does; that is fine, it just means lifecycle-aware collection saves recomposition there, not upstream work.
- detekt bans the `androidx.compose.runtime.collectAsState` import in `composeApp` (`ForbiddenImport` in `config/detekt/detekt-compose.yml`).

## Window Insets Ownership

The app draws edge to edge (`enableScentEdgeToEdge()` in `MainActivity`, which calls `enableEdgeToEdge()` with dark bar icons while the theme is light only), so every inset is handled in Compose, and each inset has exactly one owner. The decision and its reasoning are recorded in [ADR-0005](adr/0005-window-insets-ownership.md).

- **The root scaffold owns the system-bar and display-cutout insets.** In Scent that is `BlendedScaffold`, whose content lambda receives the measured header and bottom-nav heights as `innerPadding`. Screens never add status-bar or navigation-bar padding of their own.
- **The content root applies the scaffold's padding and then consumes it:** `Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)`. In Scent this belongs in `MainGraph`, once for every tab. The M3 `Scaffold` (and `BlendedScaffold`, which mirrors it) hands over `innerPadding` but does not mark those insets as consumed. Without `consumeWindowInsets`, a later `imePadding()` adds the navigation-bar and bottom-bar height a second time and leaves a gap above the keyboard.
- **Full-bleed screens** that draw under the chrome (Home's feed) may use `innerPadding` as `contentPadding` instead. If one ever takes text input, it consumes the padding as above first.
- **The screen owns IME padding**, at the form root or on a pinned action bar. The scaffold does not, because not every screen should resize when the keyboard opens (the video feed, for one).
- **Nested scaffolds** (in a sheet or a sub-flow) pass `contentWindowInsets = WindowInsets(0)`, so the outer scaffold's insets are not applied twice.
- **Android:** set `android:windowSoftInputMode="adjustResize"` explicitly on the activity in the manifest.
- **Multiline fields** (Bio, the Ask query) keep their bottom edge above the keyboard as the keyboard opens and as the field grows. Compose on its own keeps only the focused input in view, which leaves the underline and the helper or error text under the keyboard. `ScentTextField` handles this with a `BringIntoViewRequester` for every field with `singleLine = false`, so screens add nothing; a multiline field built outside `ScentTextField` has to do the same.
- A submit error on a form is announced through a live region (see [Live regions](#live-regions)), because the keyboard can hide it.
- **Full-bleed pushed screens with no chrome** (VideoDetail) are the one place the bar insets reach a screen without a scaffold. The root still owns them: `MainGraph` reads `WindowInsets.systemBars.asPaddingValues()` and passes it down as `contentPadding`, and the screen applies it only to the controls that must clear the bars while its background draws underneath. The screen never reads `WindowInsets` itself. `ScentHomeHost` passes `contentPadding` only to such screens; Feed keeps using `BlendedScaffold`'s `innerPadding`.
- **Status bar icons are requested, never set.** The icons are dark by default. A screen that draws a dark background under the status bar calls `SystemBarIconsEffect(SystemBarIcons.Light)`; the request is released when the screen leaves, so nothing restores by hand. Never call `WindowInsetsControllerCompat` or `setNeedsStatusBarAppearanceUpdate` from a screen. See [ADR-0008](adr/0008-per-screen-system-bar-icons.md).

Where the code stands (2026-12-12): `MainGraph` consumes `innerPadding` (PR #152). The manifest sets `adjustResize`, and Ask, Create Listing, Edit Listing, Edit Profile (on its outer column, so Save Changes stays pinned above the keyboard), Login and Register apply `imePadding()` (`fix/form-ime-insets`). Login and Register sit outside `MainGraph` with no scaffold, so there is no bar padding to consume there.

```kotlin
// Once, where the root scaffold hands over its padding
BlendedScaffold(selectedTab = tab, onTabSelected = onTabSelected) { innerPadding ->
    Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) { TabContent() }
}

// In the screen: IME padding at the form root
Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())) { /* fields, submit */ }
```

## Accessibility (Compose Semantics)

**CRITICAL**: All interactive and meaningful UI elements MUST expose correct Compose semantics so TalkBack and other accessibility services can announce and operate them correctly. Don't hand-write `Modifier.semantics { ... }` blocks inline in screen code — use the shared accessibility Modifier extensions in `ui/accessibility/AccessibilityModifiers.kt` (`accessibleLabel`, `accessibleClickable`, `accessibleCombinedClickable`, `mergedGroup`, `accessibleToggle`, `accessibleSelectable`, `clearedDescription`, `withCustomActions`, `collectionContainer`/`collectionItem`, `accessibleHeading`, `accessiblePane`, `accessibleState`, `accessibleLiveRegion`, `decorative`) so the merge-vs-clear distinction stays consistent across the codebase instead of being re-decided ad hoc on every card.

### Core rule: merge vs. clear

- `mergedGroup()` — for a natural group of **non-interactive** text children (e.g. a card's metadata row: username, caption, like count). Never pair it with a hand-written content description; let the real child text concatenate on its own, or the description will drift out of sync the next time a child's text changes.
- `clearedDescription()` / `accessibleToggle()` — for a custom component whose children are purely decorative and need one hand-written, unified announcement instead (e.g. a favorite/like toggle's icon + label, or a listing card whose price/condition/name read better rewritten than concatenated). `accessibleToggle()` also sets a `stateDescription` from the role. It looks redundant on Android, but the Compose Multiplatform iOS bridge drops toggleable state, and `stateDescription` is what reaches VoiceOver as the accessibility value, so keep it.
- A clear wipes every semantics modifier to its right on the same node, not only the children. Pass custom actions through `clearedDescription(customActions = …)` rather than a later `withCustomActions`, and when the click comes from a component's own `onClick` (such as `Card(onClick)`), pass it as `clearedDescription(onClick = …)` so the card stays actionable.
- `accessibleClickable()` / `accessibleCombinedClickable()` clear descendants too: the label is the whole announcement and stays on the clickable node. Never put an independently interactive child inside one, and place any semantics the node must keep (live region, collection item) to the left of it.
- Never attach `clickable`/`toggleable` to a child living inside a `mergedGroup()` block. Anything independently actionable either stays outside the merged group as its own focusable control, or gets exposed via `withCustomActions` on the parent.

### Live regions

`accessibleLiveRegion(mode)` makes TalkBack announce a node when its content changes, without moving focus.

- **Default to `LiveRegionMode.Polite`.** Use `Assertive` only for urgent changes the user must hear straight away. An ordinary form error is not urgent.
- **Use it for** form and submit errors, async status messages ("Listing published", "Upload failed"), and an empty or error state that changes after a retry.
- **Don't use it for** content that updates often: character counters, timers, progress percentages, or text that changes as the user types. Every change would interrupt.
- **Keep the node composed and change its text.** Don't add the node to composition only when an error appears, because the announcement is unreliable that way. Leave it in place, empty, when there is nothing to say.
- **iOS: verify on device.** VoiceOver support for these regions through Compose Multiplatform has not been tested yet, so don't claim it works on both platforms until it has.
- A form's error region sits inside the IME-padded form root (see [Window Insets Ownership](#window-insets-ownership)), so it stays on screen above the keyboard as well as being heard.

```kotlin
// The node is always there; only its text changes
Text(
    text = state.submitError.orEmpty(),
    modifier = Modifier.accessibleLiveRegion(),
)
```

### Mandatory Patterns

#### ✅ DO
- ✅ Use the shared `ui/accessibility` extensions instead of ad hoc `Modifier.semantics {}`
- ✅ Give every icon-only interactive element a content description, directly or via `accessibleLabel`/`accessibleClickable`
- ✅ Mark purely decorative `Image`/`Icon` children with `contentDescription = null`
- ✅ Give `LazyColumn`/`LazyRow`/grid containers `collectionContainer`/`collectionItem` semantics so position is trackable
- ✅ Give bottom sheets and dialogs a unique `accessiblePane` title
- ✅ Run Compose UI Check on new or changed composables before opening a PR, and Accessibility Scanner on the running screen before merging
- ✅ Add semantics assertions (e.g. `onNodeWithContentDescription`, `stateDescription` checks) for the highest-value interactive nodes — like/follow toggle, checkout submit, quantity stepper — to the existing ViewModel/repository test suite

#### ❌ DON'T
- ❌ Don't hand-aggregate child text into a `contentDescription` on a `mergedGroup()` node — it goes stale
- ❌ Don't reuse a generic `accessiblePane` title (`"Sheet"`, `"Details"`) across unrelated screens — TalkBack uses it as an identifier
- ❌ Don't ship a new icon-only button without a content description
- ❌ Don't build auto-advancing or infinite-loop carousels — treat this as a design constraint to avoid, not something to patch with accessibility semantics after the fact

Full pattern-by-pattern rationale and a screen-by-screen mapping (auth, feed, marketplace, search, profile) lives in `talkback-accessibility-guidelines.md`.

How these semantics are verified (dev loop, pre-merge device check, nightly and release) lives in `testing-a11y.md`.

## Deferred Work Annotations (`TODO` convention)

Not every gap found while building a feature belongs in that feature's PR. A
stubbed action, a use case with no call site, a screen wired to literal content —
these are real, but folding their fixes into an unrelated PR bloats the diff and
couples review of one change to the risk of another. The rule is: **keep the PR
scoped, but never let the gap go untracked.** An in-source annotation plus a
backlog ticket is how both hold at once.

### Format

```kotlin
// TODO(<type>/<kebab-slug>): <what is missing, and why it is safe to defer>.
```

- `<type>/<kebab-slug>` is the **proposed follow-up branch name** — same
  `feature/` · `fix/` · `chore/` prefixes as `CLAUDE.md`'s branch convention. It
  is a stable handle: the ticket references it, the eventual branch uses it
  verbatim, and `grep -rn "TODO(feature/home-fragrances-tab-wiring)"` finds every
  site the follow-up must touch.
- Reuse one slug across every call site of the same gap. Multiple files carrying
  `TODO(fix/community-card-like-wiring)` is the signal that the fix is
  cross-cutting — that is information for whoever picks it up, not duplication.
- The body states the **concrete gap** ("`loadNextPage()` has no call site"), not
  a vague wish ("improve pagination"). If deferring is only safe under a
  condition ("harmless while `onAuthSuccess` is an empty lambda"), say so — that
  is what tells the next reader when the clock starts.
- Cross-link related slugs in the body when they interact, so a reader landing on
  one annotation sees the whole shape.

### Obligations

- **Every new `TODO(<type>/<slug>)` needs a matching Tasks Tracker ticket** with
  that slug as its proposed Feature Branch. The annotation is a pointer; the
  ticket is the tracked work. An annotation with no ticket is the thing this
  convention exists to prevent.
- A bare `// TODO:` with no slug is allowed only for something you will resolve
  **within the same PR**. Anything crossing a PR boundary gets a slug and a
  ticket.
- When the follow-up branch merges, its PR removes the annotations it addressed.
  A stale `TODO(<slug>)` for merged work is a bug — `grep` for the slug as part
  of closing the ticket.

### ✅ DO

- ✅ Annotate a deferred gap at **every** call site, with the follow-up branch slug
- ✅ Open the backlog ticket in the same PR that adds the annotation
- ✅ State the concrete missing wiring and the condition that makes deferral safe
- ✅ Reuse one slug for one gap; cross-link interacting slugs

### ❌ DON'T

- ❌ Don't expand a feature PR to fix adjacent gaps — annotate and ticket instead
- ❌ Don't add a slugged `TODO` without creating its ticket
- ❌ Don't use a slug that won't be a valid branch name (`CLAUDE.md` naming rules)
- ❌ Don't leave a merged follow-up's annotations behind

## Summary

This error handling system provides:
1. **Type Safety**: All errors are compile-time checked
2. **Exhaustive Handling**: Sealed classes ensure all cases are handled
3. **User-Friendly**: Clear error messages and appropriate UI feedback
4. **Debuggable**: Errors include context and causes
5. **Testable**: Easy to test error scenarios
6. **Consistent**: Same pattern throughout the entire app
7. **Recoverable**: Retry mechanisms for appropriate errors

Follow these patterns religiously for a robust, production-ready error handling system.