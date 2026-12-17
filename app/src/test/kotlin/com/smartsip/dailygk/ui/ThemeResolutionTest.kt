package com.smartsip.dailygk.ui

import com.google.common.truth.Truth.assertThat
import com.smartsip.dailygk.data.model.AppThemeMode
import com.smartsip.dailygk.ui.theme.resolveDarkTheme
import org.junit.Test

/** All six combinations of phone Light/Dark x app Light/Dark/Follow System. */
class ThemeResolutionTest {
    @Test
    fun app_choice_wins_unless_follow_system_is_selected() {
        for (systemDark in listOf(false, true)) {
            assertThat(resolveDarkTheme(AppThemeMode.LIGHT) { systemDark }).isFalse()
            assertThat(resolveDarkTheme(AppThemeMode.DARK) { systemDark }).isTrue()
            assertThat(resolveDarkTheme(AppThemeMode.SYSTEM) { systemDark }).isEqualTo(systemDark)
        }
    }
}
