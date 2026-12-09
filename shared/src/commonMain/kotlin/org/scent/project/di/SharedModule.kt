package org.scent.project.di

import org.koin.dsl.bind
import org.koin.dsl.module
import org.scent.project.data.local.TokenStorageFactory
import org.scent.project.data.remote.api.AskSurfaceApi
import org.scent.project.data.remote.api.AskSurfaceApiImpl
import org.scent.project.data.remote.api.AuthApi
import org.scent.project.data.remote.api.AuthApiImpl
import org.scent.project.data.remote.api.CollectionApi
import org.scent.project.data.remote.api.CollectionApiImpl
import org.scent.project.data.remote.api.FragranceApi
import org.scent.project.data.remote.api.FragranceApiImpl
import org.scent.project.data.remote.api.ListingApi
import org.scent.project.data.remote.api.ListingApiImpl
import org.scent.project.data.remote.api.MediaApi
import org.scent.project.data.remote.api.MediaApiImpl
import org.scent.project.data.remote.api.PostApi
import org.scent.project.data.remote.api.PostApiImpl
import org.scent.project.data.remote.api.ProfileApi
import org.scent.project.data.remote.api.ProfileApiImpl
import org.scent.project.data.remote.api.ReviewApi
import org.scent.project.data.remote.api.ReviewApiImpl
import org.scent.project.data.remote.api.SocialApi
import org.scent.project.data.remote.api.SocialApiImpl
import org.scent.project.data.remote.api.UserApi
import org.scent.project.data.remote.api.UserApiImpl
import org.scent.project.data.remote.createHttpClient
import org.scent.project.data.repository.AskSurfaceRepositoryImpl
import org.scent.project.data.repository.AuthRepositoryImpl
import org.scent.project.data.repository.CollectionRepositoryImpl
import org.scent.project.data.repository.FragranceRepositoryImpl
import org.scent.project.data.repository.ListingRepositoryImpl
import org.scent.project.data.repository.MediaRepositoryImpl
import org.scent.project.data.repository.PostRepositoryImpl
import org.scent.project.data.repository.ProfileRepositoryImpl
import org.scent.project.data.repository.ReviewRepositoryImpl
import org.scent.project.data.repository.SocialRepositoryImpl
import org.scent.project.data.repository.UserRepositoryImpl
import org.scent.project.domain.repository.AskSurfaceRepository
import org.scent.project.domain.repository.AuthRepository
import org.scent.project.domain.repository.CollectionRepository
import org.scent.project.domain.repository.FragranceRepository
import org.scent.project.domain.repository.ListingRepository
import org.scent.project.domain.repository.MediaRepository
import org.scent.project.domain.repository.PostRepository
import org.scent.project.domain.repository.ProfileRepository
import org.scent.project.domain.repository.ReviewRepository
import org.scent.project.domain.repository.SocialRepository
import org.scent.project.domain.repository.UserRepository
import org.scent.project.domain.usecase.CreateListingUseCase
import org.scent.project.domain.usecase.DeleteListingUseCase
import org.scent.project.domain.usecase.GetBrandSuggestionsUseCase
import org.scent.project.domain.usecase.GetCurrentUserUseCase
import org.scent.project.domain.usecase.GetFragranceDetailUseCase
import org.scent.project.domain.usecase.GetLatestVideoFeatureUseCase
import org.scent.project.domain.usecase.GetListingUseCase
import org.scent.project.domain.usecase.GetUserLikesUseCase
import org.scent.project.domain.usecase.GetUserWishlistUseCase
import org.scent.project.domain.usecase.LikePostUseCase
import org.scent.project.domain.usecase.LoginUseCase
import org.scent.project.domain.usecase.LogoutUseCase
import org.scent.project.domain.usecase.ObserveAuthStateUseCase
import org.scent.project.domain.usecase.RegisterUseCase
import org.scent.project.domain.usecase.SearchFragrancesUseCase
import org.scent.project.domain.usecase.SendAskActionUseCase
import org.scent.project.domain.usecase.SetListingActiveUseCase
import org.scent.project.domain.usecase.StartAskUseCase
import org.scent.project.domain.usecase.ToggleFollowUseCase
import org.scent.project.domain.usecase.UpdateListingUseCase
import org.scent.project.domain.usecase.UploadListingPhotoUseCase
import org.scent.project.domain.validation.Validator
import org.scent.project.domain.validation.ValidatorContract

fun sharedModule(
    baseUrl: String,
    isDebug: Boolean,
    tokenStorageFactory: TokenStorageFactory,
) = module {
    // -------------------------------------------------------------------------
    // Singles
    // -------------------------------------------------------------------------

    single { createHttpClient(isDebug) }

    single { tokenStorageFactory.create() }

    single<ValidatorContract> { Validator }

    // APIs
    single { AuthApiImpl(httpClient = get(), baseUrl = baseUrl) } bind AuthApi::class

    single { PostApiImpl(httpClient = get(), baseUrl = baseUrl) } bind PostApi::class

    single { FragranceApiImpl(httpClient = get(), baseUrl = baseUrl) } bind FragranceApi::class

    single { ListingApiImpl(httpClient = get(), baseUrl = baseUrl) } bind ListingApi::class

    single { MediaApiImpl(httpClient = get(), baseUrl = baseUrl) } bind MediaApi::class

    single { AskSurfaceApiImpl(httpClient = get(), baseUrl = baseUrl) } bind AskSurfaceApi::class

    // Repositories
    single { AskSurfaceRepositoryImpl(api = get(), tokenStorage = get()) } bind AskSurfaceRepository::class

    single {
        AuthRepositoryImpl(api = get(), tokenStorage = get(), userDao = get(), validator = get())
    } bind AuthRepository::class

    single {
        PostRepositoryImpl(api = get(), tokenStorage = get(), postDao = get())
    } bind PostRepository::class

    single { FragranceRepositoryImpl(api = get()) } bind FragranceRepository::class

    single { ListingRepositoryImpl(api = get(), tokenStorage = get(), listingDao = get()) } bind
        ListingRepository::class

    single { MediaRepositoryImpl(api = get(), tokenStorage = get()) } bind MediaRepository::class

    single { ProfileApiImpl(httpClient = get(), baseUrl = baseUrl) } bind ProfileApi::class

    single { ProfileRepositoryImpl(api = get(), tokenStorage = get()) } bind ProfileRepository::class

    single { CollectionApiImpl(httpClient = get(), baseUrl = baseUrl) } bind CollectionApi::class

    single {
        CollectionRepositoryImpl(
            api = get(),
            tokenStorage = get(),
            collectionDao = get(),
        )
    } bind CollectionRepository::class

    single { ReviewApiImpl(httpClient = get(), baseUrl = baseUrl) } bind ReviewApi::class

    single {
        ReviewRepositoryImpl(
            api = get(),
            tokenStorage = get(),
            reviewDao = get(),
        )
    } bind ReviewRepository::class

    single { UserApiImpl(httpClient = get(), baseUrl = baseUrl) } bind UserApi::class

    single {
        UserRepositoryImpl(
            api = get(),
            tokenStorage = get(),
            userDao = get(),
        )
    } bind UserRepository::class

    single { SocialApiImpl(httpClient = get(), baseUrl = baseUrl) } bind SocialApi::class

    single {
        SocialRepositoryImpl(
            api = get(),
            followDao = get(),
        )
    } bind SocialRepository::class

    // -------------------------------------------------------------------------
    // Factories — use cases
    // -------------------------------------------------------------------------

    // Auth
    factory { LoginUseCase(repository = get()) }

    factory { RegisterUseCase(repository = get()) }

    factory { GetCurrentUserUseCase(repository = get()) }

    factory { LogoutUseCase(repository = get()) }

    factory { ObserveAuthStateUseCase(repository = get()) }

    // Feed / Posts
    factory { LikePostUseCase(repository = get()) }

    factory { GetLatestVideoFeatureUseCase(postRepository = get()) }

    // Fragrances
    factory { SearchFragrancesUseCase(repository = get()) }

    factory { GetFragranceDetailUseCase(repository = get()) }

    // Listings
    factory { GetBrandSuggestionsUseCase(repository = get()) }

    factory { CreateListingUseCase(repository = get(), validator = get()) }

    factory { GetListingUseCase(repository = get()) }

    factory { UpdateListingUseCase(repository = get(), validator = get()) }

    factory { SetListingActiveUseCase(repository = get()) }

    factory { DeleteListingUseCase(repository = get()) }

    factory { UploadListingPhotoUseCase(repository = get()) }

    factory { ToggleFollowUseCase() }

    // Ask surface
    factory { StartAskUseCase(repository = get()) }

    factory { SendAskActionUseCase(repository = get()) }

    // Profile
    factory { GetUserWishlistUseCase(repository = get()) }

    factory { GetUserLikesUseCase(repository = get()) }
}
