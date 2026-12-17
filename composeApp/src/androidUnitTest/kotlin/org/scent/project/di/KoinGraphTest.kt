package org.scent.project.di

import android.content.Context
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.mockk.mockk
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.dsl.module
import org.koin.test.verify.definition
import org.koin.test.verify.injectedParameters
import org.koin.test.verify.verify
import org.scent.project.data.local.TokenStorageFactory
import org.scent.project.data.local.db.ScentDatabaseFactory
import org.scent.project.domain.model.AuthUser
import ui.home.VideoPostViewModel
import ui.listing.EditListingViewModel
import ui.profile.EditProfileViewModel
import ui.profile.ProfileCollectionViewModel
import ui.profile.ProfileFollowersViewModel
import ui.profile.ProfileFollowingViewModel
import ui.profile.ProfileListingsViewModel
import ui.profile.ProfilePostsViewModel
import ui.profile.ProfileReviewsViewModel
import ui.profile.ProfileViewModel
import ui.profile.SettingsViewModel
import ui.video.VideoViewModel
import kotlin.test.Test

/**
 * Checks that every constructor parameter in the app's Koin graph has a binding, so a missing
 * `single`/`factory` fails here instead of crashing at runtime. verify() reads constructors by
 * reflection and never runs a definition, so nothing (Room, Ktor) is built.
 */
@OptIn(KoinExperimentalAPI::class)
class KoinGraphTest {
    // Only captured by the definition lambdas, which verify() never calls.
    private val context = mockk<Context>()

    @Test
    fun `app modules resolve every constructor dependency`() {
        module {
            includes(
                sharedModule(baseUrl = "", isDebug = false, tokenStorageFactory = TokenStorageFactory(context)),
                databaseModule(ScentDatabaseFactory(context)),
                viewModelModule,
            )
        }.verify(
            // Built outside Koin's constructor injection (createHttpClient), so their own
            // constructor parameters are never resolved from the graph.
            // Function0 covers the clock lambdas viewModelModule passes inline.
            extraTypes = listOf(HttpClientEngine::class, HttpClientConfig::class, Function0::class),
            // Arguments the screens pass with parametersOf, not bindings in the graph.
            injections =
                injectedParameters(
                    definition<ProfileViewModel>(AuthUser::class),
                    definition<ProfilePostsViewModel>(Int::class),
                    definition<ProfileCollectionViewModel>(Int::class),
                    definition<ProfileListingsViewModel>(Int::class),
                    definition<ProfileReviewsViewModel>(Int::class),
                    definition<ProfileFollowersViewModel>(Int::class),
                    definition<ProfileFollowingViewModel>(Int::class),
                    definition<EditProfileViewModel>(Int::class),
                    definition<SettingsViewModel>(Int::class),
                    definition<VideoViewModel>(String::class),
                    definition<VideoPostViewModel>(String::class),
                    definition<EditListingViewModel>(Int::class),
                ),
        )
    }
}
