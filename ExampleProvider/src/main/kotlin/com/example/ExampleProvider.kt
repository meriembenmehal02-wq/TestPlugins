package com.example

import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.*

class ExampleProvider : MainAPI() {
    override var mainUrl = "https://astvdrama.net"
    override var name = "Asia Tv Drama"
    override val hasMainPage = true
    override var lang = "ar"
    override val supportedTypes = setOf(
        TvType.AsianDrama,
        TvType.TvSeries,
        TvType.Movie
    )

    override suspend fun getMainPage(
        page: Int,
        request: MainPageRequest
    ): HomePageResponse {
        val document = app.get("$mainUrl/home/").document
        val home = document.select("article, .post, .item").mapNotNull {
            val link = it.selectFirst("a") ?: return@mapNotNull null
            val href = fixUrl(link.attr("href"))
            val img = it.selectFirst("img")
            val title = img?.attr("title")?.trim() ?: img?.attr("alt")?.trim() ?: link.text().trim()
            if (title.isEmpty()) return@mapNotNull null
            newTvSeriesSearchResponse(title, href, TvType.AsianDrama) {
                this.posterUrl = img?.attr("data-src")?.ifEmpty { null } ?: img?.attr("src")
            }
        }.distinctBy { it.url }
        return newHomePageResponse("أحدث الإضافات", home)
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val document = app.get("$mainUrl/?s=$query").document
        return document.select("article, .post, .item").mapNotNull {
            val link = it.selectFirst("a") ?: return@mapNotNull null
            val href = fixUrl(link.attr("href"))
            val img = it.selectFirst("img")
            val title = img?.attr("title")?.trim() ?: img?.attr("alt")?.trim() ?: link.text().trim()
            if (title.isEmpty()) return@mapNotNull null
            newTvSeriesSearchResponse(title, href, TvType.AsianDrama) {
                this.posterUrl = img?.attr("data-src")?.ifEmpty { null } ?: img?.attr("src")
            }
        }
    }

    override suspend fun load(url: String): LoadResponse? {
        val document = app.get(url).document
        val title = document.selectFirst("h1")?.text()?.trim() ?: return null
        val poster = document.selectFirst("meta[property='og:image']")?.attr("content")
        val description = document.selectFirst(".story, .description, p")?.text()?.trim()

        val episodes = document.select("a[href*='حلقة'], .episodes a").mapNotNull { ep ->
            val epUrl = fixUrl(ep.attr("href"))
            val epName = ep.text().trim()
            if (epName.isEmpty()) return@mapNotNull null
            newEpisode(epUrl) {
                this.name = epName
            }
        }.reversed()

        return if (episodes.isNotEmpty()) {
            newTvSeriesLoadResponse(title, url, TvType.AsianDrama, episodes) {
                this.posterUrl = poster
                this.plot = description
            }
        } else {
            newMovieLoadResponse(title, url, TvType.Movie, url) {
                this.posterUrl = poster
                this.plot = description
            }
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val document = app.get(data).document
        val frames = document.select("iframe")
        for (frame in frames) {
            val src = frame.attr("src").ifEmpty { frame.attr("data-src") }
            if (src.isNotEmpty()) {
                loadExtractor(fixUrl(src), data, subtitleCallback, callback)
            }
        }
        return true
    }
}
