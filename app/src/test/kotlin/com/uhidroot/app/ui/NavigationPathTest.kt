package com.uhidroot.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 页面层级映射的唯一真源。
 *
 * 旧实现用 5 个布尔 + backStack 描述同一件事，出错时表现为"返回键跳到意想不到的页面"，
 * 而这种错误只在真机上点得出来。把映射抽成纯函数后，这里可以直接断言。
 */
class NavigationPathTest {

    private fun path(screen: AppScreen, detail: String? = null) =
        navigationPath(UhidrootUiState(screen = screen, userProfileDetail = detail))

    @Test
    fun `main is the root`() {
        assertEquals(listOf(UhidrootScreen.Main), path(AppScreen.Main))
    }

    @Test
    fun `advanced hangs off main`() {
        assertEquals(listOf(UhidrootScreen.Main, UhidrootScreen.Advanced), path(AppScreen.Advanced))
    }

    @Test
    fun `about hangs off advanced`() {
        assertEquals(
            listOf(UhidrootScreen.Main, UhidrootScreen.Advanced, UhidrootScreen.About),
            path(AppScreen.About),
        )
    }

    @Test
    fun `parameters hangs off advanced`() {
        assertEquals(
            listOf(UhidrootScreen.Main, UhidrootScreen.Advanced, UhidrootScreen.Parameters),
            path(AppScreen.Parameters),
        )
    }

    @Test
    fun `load config carries the selected profile detail`() {
        assertEquals(
            listOf(
                UhidrootScreen.Main,
                UhidrootScreen.Advanced,
                UhidrootScreen.Parameters,
                UhidrootScreen.LoadConfig,
                UhidrootScreen.UserProfileDetail("a.json"),
            ),
            path(AppScreen.LoadConfig, "a.json"),
        )
        assertEquals(
            listOf(
                UhidrootScreen.Main,
                UhidrootScreen.Advanced,
                UhidrootScreen.Parameters,
                UhidrootScreen.LoadConfig,
            ),
            path(AppScreen.LoadConfig),
        )
    }

    @Test
    fun `profile editor sits under parameters`() {
        assertEquals(
            listOf(
                UhidrootScreen.Main,
                UhidrootScreen.Advanced,
                UhidrootScreen.Parameters,
                UhidrootScreen.ProfileEditor,
            ),
            path(AppScreen.ProfileEditor),
        )
    }
}
