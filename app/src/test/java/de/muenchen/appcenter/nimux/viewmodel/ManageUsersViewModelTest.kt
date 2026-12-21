package de.muenchen.appcenter.nimux.viewmodel

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import de.muenchen.appcenter.nimux.datasources.UserSuggestionDataSource
import de.muenchen.appcenter.nimux.viewmodel.manage.users.ManageUsersViewModel
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class ManageUsersViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val viewModel = ManageUsersViewModel(mockk<UserSuggestionDataSource>())

    @Test
    fun addUserNavigationEventIsConsumedAfterHandling() {
        assertNull(viewModel.navToAddUser.value)

        viewModel.performNavAddUser()
        assertEquals(true, viewModel.navToAddUser.value)

        viewModel.onNavToAddUserHandled()
        assertEquals(false, viewModel.navToAddUser.value)
    }
}
