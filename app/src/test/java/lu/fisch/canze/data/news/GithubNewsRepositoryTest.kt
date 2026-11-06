package lu.fisch.canze.data.news

import kotlinx.coroutines.runBlocking
import lu.fisch.canze.domain.news.News
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GithubNewsRepositoryTest {

    @Test
    fun plainNews() {
        val repo = GithubNewsRepository(versionCode = 103, download = { null })
        assertEquals(News("Now ZE50 enabled!", isHtml = false), repo.parse("""{"version":103,"news":"Now ZE50 enabled!"}"""))
    }

    @Test
    fun aNewerVersionAsksForAnUpgrade() {
        val repo = GithubNewsRepository(versionCode = 103, download = { null })
        assertEquals(News("Please upgrade CanZE\n\nNew!", false), repo.parse("""{"version":104,"news":"New!"}"""))
        assertEquals(News("<p>Please upgrade CanZE</p><b>New</b>", true), repo.parse("""{"version":104,"news":"<b>New</b>"}"""))
    }

    @Test
    fun offlineEmptyOrBrokenMeansNoNews() {
        val repo = GithubNewsRepository(versionCode = 103, download = { null })
        assertNull(repo.parse(null))
        assertNull(repo.parse("""{"version":103,"news":""}"""))
        assertNull(repo.parse("not json"))
    }

    @Test
    fun fetchedOncePerRun() = runBlocking {
        var downloads = 0
        val repo = GithubNewsRepository(
            versionCode = 103,
            download = {
                downloads++
                """{"version":103,"news":"Hi"}"""
            },
        )
        repo.latest()
        repo.latest()
        assertEquals(1, downloads)
    }
}
